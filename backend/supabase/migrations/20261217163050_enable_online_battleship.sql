-- Enable online Battleship with server-generated private fleets.
-- Public game state contains shots only; each player can retrieve only their own fleet.

create table app_private.battleship_fleets (
  session_id uuid not null references public.game_sessions(id) on delete cascade,
  player_id uuid not null references auth.users(id) on delete cascade,
  ships jsonb not null check (jsonb_typeof(ships) = 'array'),
  primary key (session_id, player_id)
);
alter table app_private.battleship_fleets enable row level security;
revoke all on app_private.battleship_fleets from public, anon, authenticated;

create or replace function app_private.generate_battleship_fleet()
returns jsonb
language plpgsql volatile security invoker set search_path = ''
as $function$
declare
  v_sizes integer[] := array[4,3,3,2,2,2,1,1,1,1];
  v_fleet jsonb := '[]'::jsonb;
  v_occupied integer[] := array[]::integer[];
  v_ship integer[];
  v_size integer;
  v_ship_index integer;
  v_attempt integer;
  v_offset integer;
  v_row integer;
  v_col integer;
  v_cell integer;
  v_neighbor_row integer;
  v_neighbor_col integer;
  v_dr integer;
  v_dc integer;
  v_horizontal boolean;
  v_valid boolean;
  v_placed boolean;
begin
  for v_ship_index in 1..array_length(v_sizes,1) loop
    v_size := v_sizes[v_ship_index];
    v_placed := false;
    for v_attempt in 1..3000 loop
      v_horizontal := random() < 0.5;
      v_row := floor(random() * 10)::integer;
      v_col := floor(random() * 10)::integer;
      if (v_horizontal and v_col + v_size > 10)
         or (not v_horizontal and v_row + v_size > 10) then continue; end if;

      v_ship := array[]::integer[];
      v_valid := true;
      for v_offset in 0..v_size-1 loop
        if v_horizontal then
          v_cell := v_row * 10 + v_col + v_offset;
        else
          v_cell := (v_row + v_offset) * 10 + v_col;
        end if;
        v_ship := array_append(v_ship,v_cell);
        for v_dr in -1..1 loop
          for v_dc in -1..1 loop
            v_neighbor_row := v_cell / 10 + v_dr;
            v_neighbor_col := v_cell % 10 + v_dc;
            if v_neighbor_row between 0 and 9 and v_neighbor_col between 0 and 9
               and array_position(v_occupied,v_neighbor_row * 10 + v_neighbor_col) is not null then
              v_valid := false;
            end if;
          end loop;
        end loop;
      end loop;

      if v_valid then
        v_occupied := v_occupied || v_ship;
        v_fleet := v_fleet || jsonb_build_array(to_jsonb(v_ship));
        v_placed := true;
        exit;
      end if;
    end loop;
    if not v_placed then
      return jsonb_build_array(
        jsonb_build_array(0,1,2,3),
        jsonb_build_array(20,21,22),
        jsonb_build_array(26,27,28),
        jsonb_build_array(40,41),
        jsonb_build_array(44,45),
        jsonb_build_array(48,49),
        jsonb_build_array(60),
        jsonb_build_array(62),
        jsonb_build_array(64),
        jsonb_build_array(66)
      );
    end if;
  end loop;
  return v_fleet;
end;
$function$;
revoke all on function app_private.generate_battleship_fleet() from public, anon, authenticated;

create or replace function app_private.create_game_session(
  p_chat_id uuid, p_game_type text, p_initial_state jsonb default '{}'::jsonb
)
returns uuid language plpgsql security definer set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_opponent_id uuid;
  v_session_id uuid;
  v_initial_state jsonb;
  v_board jsonb;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  if p_game_type is null or p_game_type not in ('tic_tac_toe','chess','checkers','battleship') then
    raise exception 'Online mode is not enabled for this game yet' using errcode = '22023';
  end if;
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
  if not public.are_friends(v_user_id,v_opponent_id) then
    raise exception 'You can only invite an accepted friend' using errcode = '42501';
  end if;

  if p_game_type = 'tic_tac_toe' then
    select jsonb_agg(to_jsonb(''::text) order by g.i)
      into v_board from pg_catalog.generate_series(0,8) as g(i);
    v_initial_state := jsonb_build_object('board',v_board,'turn','X');
  elsif p_game_type = 'chess' then
    select jsonb_agg(case (g.i / 8)
      when 0 then to_jsonb((array['bR','bN','bB','bQ','bK','bB','bN','bR'])[(g.i % 8)+1])
      when 1 then to_jsonb('bP'::text)
      when 6 then to_jsonb('wP'::text)
      when 7 then to_jsonb((array['wR','wN','wB','wQ','wK','wB','wN','wR'])[(g.i % 8)+1])
      else 'null'::jsonb end order by g.i)
      into v_board from pg_catalog.generate_series(0,63) as g(i);
    v_initial_state := jsonb_build_object('board',v_board,'turn','white');
  elsif p_game_type = 'checkers' then
    select jsonb_agg(case
      when (g.i / 8) between 0 and 2 and ((g.i / 8) + (g.i % 8)) % 2 = 1 then to_jsonb('b'::text)
      when (g.i / 8) between 5 and 7 and ((g.i / 8) + (g.i % 8)) % 2 = 1 then to_jsonb('r'::text)
      else 'null'::jsonb end order by g.i)
      into v_board from pg_catalog.generate_series(0,63) as g(i);
    v_initial_state := jsonb_build_object('board',v_board,'turn','r','chain_from',null);
  else
    v_initial_state := jsonb_build_object('shots','[]'::jsonb);
  end if;

  insert into public.game_sessions(chat_id,game_type,created_by,opponent_id,current_turn_user_id,state)
  values (p_chat_id,p_game_type,v_user_id,v_opponent_id,v_user_id,v_initial_state)
  returning id into v_session_id;

  if p_game_type = 'battleship' then
    insert into app_private.battleship_fleets(session_id,player_id,ships)
    values
      (v_session_id,v_user_id,app_private.generate_battleship_fleet()),
      (v_session_id,v_opponent_id,app_private.generate_battleship_fleet());
  end if;
  return v_session_id;
end;
$function$;
revoke all on function app_private.create_game_session(uuid,text,jsonb) from public, anon;
grant execute on function app_private.create_game_session(uuid,text,jsonb) to authenticated;

create or replace function app_private.get_my_battleship_fleet(p_session_id uuid)
returns jsonb
language plpgsql security definer set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_ships jsonb;
  v_cells jsonb;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  if not exists (
    select 1 from public.game_sessions s
    where s.id = p_session_id and s.game_type = 'battleship'
      and v_user_id in (s.created_by,s.opponent_id)
  ) then raise exception 'Game not found' using errcode = 'P0002'; end if;
  select f.ships into v_ships
  from app_private.battleship_fleets f
  where f.session_id = p_session_id and f.player_id = v_user_id;
  if v_ships is null then raise exception 'Fleet not found' using errcode = 'P0002'; end if;
  select coalesce(jsonb_agg(cell.value::integer order by ship.ship_order,cell.cell_order),'[]'::jsonb)
    into v_cells
  from jsonb_array_elements(v_ships) with ordinality as ship(value,ship_order)
  cross join lateral jsonb_array_elements_text(ship.value) with ordinality as cell(value,cell_order);
  return v_cells;
end;
$function$;

revoke all on function app_private.get_my_battleship_fleet(uuid) from public,anon;
grant execute on function app_private.get_my_battleship_fleet(uuid) to authenticated;

create or replace function public.get_my_battleship_fleet(p_session_id uuid)
returns jsonb language sql security invoker set search_path = ''
as $function$
  select app_private.get_my_battleship_fleet(p_session_id);
$function$;
revoke all on function public.get_my_battleship_fleet(uuid) from public,anon;
grant execute on function public.get_my_battleship_fleet(uuid) to authenticated;

create or replace function app_private.submit_battleship_shot(
  p_session_id uuid, p_cell integer
)
returns public.game_sessions
language plpgsql security definer set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_session public.game_sessions;
  v_opponent_id uuid;
  v_ships jsonb;
  v_hit boolean;
  v_winner boolean;
  v_move_number integer;
  v_next_state jsonb;
  v_hit_count integer;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  if p_cell is null or p_cell not between 0 and 99 then
    raise exception 'Shot is outside the board' using errcode = '22023';
  end if;
  select s.* into v_session from public.game_sessions s where s.id = p_session_id for update;
  if v_session.id is null or v_session.game_type <> 'battleship'
     or v_user_id not in (v_session.created_by,v_session.opponent_id) then
    raise exception 'Game not found' using errcode = 'P0002';
  end if;
  if v_session.status <> 'active' or v_session.current_turn_user_id <> v_user_id then
    raise exception 'It is not your turn' using errcode = '42501';
  end if;
  if exists (
    select 1 from public.game_moves m
    where m.session_id = p_session_id and m.player_id = v_user_id
      and m.move ->> 'cell' = p_cell::text
  ) then raise exception 'This cell was already targeted' using errcode = '22023'; end if;

  v_opponent_id := case when v_user_id = v_session.created_by then v_session.opponent_id else v_session.created_by end;
  select f.ships into v_ships from app_private.battleship_fleets f
  where f.session_id = p_session_id and f.player_id = v_opponent_id;
  if v_ships is null then raise exception 'Opponent fleet is unavailable' using errcode = 'P0002'; end if;

  select exists (
    select 1
    from jsonb_array_elements(v_ships) as ship(value)
    cross join lateral jsonb_array_elements_text(ship.value) as cell(value)
    where cell.value::integer = p_cell
  ) into v_hit;

  select coalesce(max(m.move_number),0)+1 into v_move_number
  from public.game_moves m where m.session_id = p_session_id;
  insert into public.game_moves(session_id,move_number,player_id,move)
  values (p_session_id,v_move_number,v_user_id,jsonb_build_object('cell',p_cell,'hit',v_hit));

  select count(distinct (m.move ->> 'cell')::integer) into v_hit_count
  from public.game_moves m
  where m.session_id = p_session_id and m.player_id = v_user_id and m.move ->> 'hit' = 'true';
  v_winner := v_hit and v_hit_count = 20;
  v_next_state := jsonb_set(
    coalesce(v_session.state,'{}'::jsonb),
    '{shots}',
    coalesce(v_session.state -> 'shots','[]'::jsonb) ||
      jsonb_build_array(jsonb_build_object('by',v_user_id,'cell',p_cell,'hit',v_hit)),
    true
  );

  update public.game_sessions s set
    state = v_next_state,
    status = case when v_winner then 'finished' else 'active' end,
    current_turn_user_id = case when v_winner then null when v_hit then v_user_id else v_opponent_id end,
    winner_id = case when v_winner then v_user_id else null end,
    is_draw = false,
    updated_at = now(),
    finished_at = case when v_winner then now() else null end
  where s.id = p_session_id returning s.* into v_session;
  return v_session;
end;
$function$;

revoke all on function app_private.submit_battleship_shot(uuid,integer) from public,anon;
grant execute on function app_private.submit_battleship_shot(uuid,integer) to authenticated;

create or replace function public.submit_battleship_shot(p_session_id uuid,p_cell integer)
returns public.game_sessions
language sql security invoker set search_path = ''
as $function$
  select app_private.submit_battleship_shot(p_session_id,p_cell);
$function$;
revoke all on function public.submit_battleship_shot(uuid,integer) from public,anon;
grant execute on function public.submit_battleship_shot(uuid,integer) to authenticated;
