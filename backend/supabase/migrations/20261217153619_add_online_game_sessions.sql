-- Online game sessions for two users in a direct chat.
-- All writes are performed through authenticated RPCs; clients can only read their own games.

create table public.game_sessions (
  id uuid primary key default gen_random_uuid(),
  chat_id uuid not null references public.chats(id) on delete cascade,
  game_type text not null check (game_type in ('tic_tac_toe','chess','checkers','battleship')),
  created_by uuid not null references auth.users(id) on delete cascade,
  opponent_id uuid not null references auth.users(id) on delete cascade,
  status text not null default 'waiting' check (status in ('waiting','active','finished','cancelled')),
  current_turn_user_id uuid references auth.users(id) on delete set null,
  state jsonb not null default '{}'::jsonb check (jsonb_typeof(state) = 'object'),
  winner_id uuid references auth.users(id) on delete set null,
  is_draw boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  finished_at timestamptz,
  constraint game_sessions_distinct_players check (created_by <> opponent_id),
  constraint game_sessions_result_consistency check (not (is_draw and winner_id is not null))
);
create index game_sessions_participants_updated_idx on public.game_sessions (created_by, opponent_id, updated_at desc);
create index game_sessions_chat_created_idx on public.game_sessions (chat_id, created_at desc);

create table public.game_moves (
  id bigint generated always as identity primary key,
  session_id uuid not null references public.game_sessions(id) on delete cascade,
  move_number integer not null check (move_number > 0),
  player_id uuid not null references auth.users(id) on delete cascade,
  move jsonb not null check (jsonb_typeof(move) = 'object'),
  created_at timestamptz not null default now(),
  constraint game_moves_session_move_unique unique (session_id, move_number)
);
create index game_moves_session_order_idx on public.game_moves (session_id, move_number);

alter table public.game_sessions enable row level security;
alter table public.game_moves enable row level security;
revoke all on public.game_sessions from public, anon, authenticated;
revoke all on public.game_moves from public, anon, authenticated;
grant select on public.game_sessions to authenticated;
grant select on public.game_moves to authenticated;
grant usage, select on sequence public.game_moves_id_seq to authenticated;

create policy game_sessions_participants_select on public.game_sessions
for select to authenticated using ((select auth.uid()) in (created_by, opponent_id));
create policy game_moves_participants_select on public.game_moves
for select to authenticated using (
  exists (select 1 from public.game_sessions s
          where s.id = game_moves.session_id
            and (select auth.uid()) in (s.created_by, s.opponent_id))
);

create or replace function public.create_game_session(p_chat_id uuid, p_game_type text, p_initial_state jsonb default '{}'::jsonb)
returns uuid language plpgsql security definer set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_opponent_id uuid;
  v_session_id uuid;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  if p_game_type not in ('tic_tac_toe','chess','checkers','battleship') then raise exception 'Unsupported game type' using errcode = '22023'; end if;
  if p_initial_state is null or jsonb_typeof(p_initial_state) <> 'object' or pg_column_size(p_initial_state) > 32768 then
    raise exception 'Invalid initial game state' using errcode = '22023';
  end if;
  if not exists (
    select 1 from public.chats c join public.chat_members cm on cm.chat_id = c.id
    where c.id = p_chat_id and c.kind = 'direct' and cm.user_id = v_user_id
  ) then raise exception 'A direct chat membership is required' using errcode = '42501'; end if;
  select cm.user_id into v_opponent_id from public.chat_members cm
  where cm.chat_id = p_chat_id and cm.user_id <> v_user_id order by cm.joined_at limit 1;
  if v_opponent_id is null or (select count(*) from public.chat_members cm where cm.chat_id = p_chat_id) <> 2 then
    raise exception 'Game invitations require a two-person direct chat' using errcode = '22023';
  end if;
  insert into public.game_sessions(chat_id, game_type, created_by, opponent_id, current_turn_user_id, state)
  values (p_chat_id, p_game_type, v_user_id, v_opponent_id, v_user_id, p_initial_state)
  returning id into v_session_id;
  return v_session_id;
end;
$function$;

create or replace function public.accept_game_session(p_session_id uuid)
returns public.game_sessions language plpgsql security definer set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_session public.game_sessions;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  update public.game_sessions s set status = 'active', current_turn_user_id = s.created_by, updated_at = now()
  where s.id = p_session_id and s.opponent_id = v_user_id and s.status = 'waiting'
  returning s.* into v_session;
  if v_session.id is null then raise exception 'Game invitation is unavailable' using errcode = 'P0002'; end if;
  return v_session;
end;
$function$;

create or replace function public.submit_game_move(
  p_session_id uuid, p_move jsonb, p_new_state jsonb,
  p_next_turn_user_id uuid, p_winner_id uuid default null, p_is_draw boolean default false
)
returns public.game_sessions language plpgsql security definer set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_session public.game_sessions;
  v_move_number integer;
  v_expected_next uuid;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  if p_move is null or jsonb_typeof(p_move) <> 'object' or pg_column_size(p_move) > 4096
     or p_new_state is null or jsonb_typeof(p_new_state) <> 'object' or pg_column_size(p_new_state) > 32768 then
    raise exception 'Invalid game move or state' using errcode = '22023';
  end if;
  select s.* into v_session from public.game_sessions s where s.id = p_session_id for update;
  if v_session.id is null or v_user_id not in (v_session.created_by, v_session.opponent_id) then
    raise exception 'Game not found' using errcode = 'P0002';
  end if;
  if v_session.status <> 'active' or v_session.current_turn_user_id <> v_user_id then
    raise exception 'It is not your turn' using errcode = '42501';
  end if;
  if p_winner_id is not null and p_winner_id <> v_user_id then
    raise exception 'Winner must be the current player' using errcode = '22023';
  end if;
  v_expected_next := case when v_user_id = v_session.created_by then v_session.opponent_id else v_session.created_by end;
  if not p_is_draw and p_winner_id is null and p_next_turn_user_id is distinct from v_expected_next then
    raise exception 'Next turn must belong to the other player' using errcode = '22023';
  end if;
  if p_is_draw and p_winner_id is not null then raise exception 'A draw cannot have a winner' using errcode = '22023'; end if;
  select coalesce(max(m.move_number), 0) + 1 into v_move_number from public.game_moves m where m.session_id = p_session_id;
  insert into public.game_moves(session_id, move_number, player_id, move) values (p_session_id, v_move_number, v_user_id, p_move);
  update public.game_sessions s
  set state = p_new_state,
      status = case when p_winner_id is not null or p_is_draw then 'finished' else 'active' end,
      current_turn_user_id = case when p_winner_id is not null or p_is_draw then null else p_next_turn_user_id end,
      winner_id = p_winner_id, is_draw = p_is_draw, updated_at = now(),
      finished_at = case when p_winner_id is not null or p_is_draw then now() else null end
  where s.id = p_session_id returning s.* into v_session;
  return v_session;
end;
$function$;

create or replace function public.cancel_game_session(p_session_id uuid)
returns boolean language plpgsql security definer set search_path = ''
as $function$
declare v_user_id uuid := auth.uid();
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  update public.game_sessions s set status = 'cancelled', updated_at = now(), finished_at = now()
  where s.id = p_session_id and s.created_by = v_user_id and s.status = 'waiting';
  return found;
end;
$function$;

revoke all on function public.create_game_session(uuid,text,jsonb) from public, anon;
revoke all on function public.accept_game_session(uuid) from public, anon;
revoke all on function public.submit_game_move(uuid,jsonb,jsonb,uuid,uuid,boolean) from public, anon;
revoke all on function public.cancel_game_session(uuid) from public, anon;
grant execute on function public.create_game_session(uuid,text,jsonb) to authenticated;
grant execute on function public.accept_game_session(uuid) to authenticated;
grant execute on function public.submit_game_move(uuid,jsonb,jsonb,uuid,uuid,boolean) to authenticated;
grant execute on function public.cancel_game_session(uuid) to authenticated;

do $publication$
begin
  if exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
    begin alter publication supabase_realtime add table public.game_sessions;
    exception when duplicate_object then null; end;
    begin alter publication supabase_realtime add table public.game_moves;
    exception when duplicate_object then null; end;
  end if;
end;
$publication$;
