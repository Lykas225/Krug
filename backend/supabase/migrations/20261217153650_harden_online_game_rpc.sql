-- Keep privileged game mutations in the non-exposed app_private schema.
-- Public RPC wrappers run as invoker and delegate to functions that validate auth.uid().

revoke all on sequence public.game_moves_id_seq from authenticated;

alter function public.create_game_session(uuid,text,jsonb) set schema app_private;
alter function public.accept_game_session(uuid) set schema app_private;
alter function public.submit_game_move(uuid,jsonb,jsonb,uuid,uuid,boolean) set schema app_private;
alter function public.cancel_game_session(uuid) set schema app_private;

create or replace function app_private.submit_game_move(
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

revoke all on function app_private.create_game_session(uuid,text,jsonb) from public, anon;
revoke all on function app_private.accept_game_session(uuid) from public, anon;
revoke all on function app_private.submit_game_move(uuid,jsonb,jsonb,uuid,uuid,boolean) from public, anon;
revoke all on function app_private.cancel_game_session(uuid) from public, anon;
grant execute on function app_private.create_game_session(uuid,text,jsonb) to authenticated;
grant execute on function app_private.accept_game_session(uuid) to authenticated;
grant execute on function app_private.submit_game_move(uuid,jsonb,jsonb,uuid,uuid,boolean) to authenticated;
grant execute on function app_private.cancel_game_session(uuid) to authenticated;

create or replace function public.create_game_session(p_chat_id uuid, p_game_type text, p_initial_state jsonb default '{}'::jsonb)
returns uuid language sql security invoker set search_path = ''
as $function$ select app_private.create_game_session(p_chat_id,p_game_type,p_initial_state); $function$;
create or replace function public.accept_game_session(p_session_id uuid)
returns public.game_sessions language sql security invoker set search_path = ''
as $function$ select app_private.accept_game_session(p_session_id); $function$;
create or replace function public.submit_game_move(
  p_session_id uuid, p_move jsonb, p_new_state jsonb,
  p_next_turn_user_id uuid, p_winner_id uuid default null, p_is_draw boolean default false
)
returns public.game_sessions language sql security invoker set search_path = ''
as $function$ select app_private.submit_game_move(p_session_id,p_move,p_new_state,p_next_turn_user_id,p_winner_id,p_is_draw); $function$;
create or replace function public.cancel_game_session(p_session_id uuid)
returns boolean language sql security invoker set search_path = ''
as $function$ select app_private.cancel_game_session(p_session_id); $function$;

revoke all on function public.create_game_session(uuid,text,jsonb) from public, anon;
revoke all on function public.accept_game_session(uuid) from public, anon;
revoke all on function public.submit_game_move(uuid,jsonb,jsonb,uuid,uuid,boolean) from public, anon;
revoke all on function public.cancel_game_session(uuid) from public, anon;
grant execute on function public.create_game_session(uuid,text,jsonb) to authenticated;
grant execute on function public.accept_game_session(uuid) to authenticated;
grant execute on function public.submit_game_move(uuid,jsonb,jsonb,uuid,uuid,boolean) to authenticated;
grant execute on function public.cancel_game_session(uuid) to authenticated;
