-- Enable online checkers using the same 8x8 short-king rules as Krug's local game.
-- Captures are mandatory. A capture chain must continue with the same piece.

create or replace function app_private.is_valid_checkers_move(
  p_board jsonb, p_from integer, p_to integer, p_side text
)
returns boolean
language plpgsql immutable security invoker set search_path = ''
as $function$
declare
  v_piece text;
  v_target text;
  v_middle text;
  v_kind text;
  v_dr integer;
  v_dc integer;
  v_direction integer;
begin
  if p_side not in ('r','b') or p_from not between 0 and 63
     or p_to not between 0 and 63 or p_from = p_to
     or jsonb_typeof(p_board) <> 'array' or jsonb_array_length(p_board) <> 64 then
    return false;
  end if;
  v_piece := p_board ->> p_from;
  v_target := p_board ->> p_to;
  if v_piece is null or v_piece not in ('r','R','b','B')
     or lower(v_piece) <> p_side or v_target is not null then
    return false;
  end if;
  v_kind := case when v_piece = upper(v_piece) then 'king' else 'man' end;
  v_dr := (p_to / 8) - (p_from / 8);
  v_dc := (p_to % 8) - (p_from % 8);
  if v_kind = 'man' then
    v_direction := case when p_side = 'r' then -1 else 1 end;
    if v_dc not in (-1,1) or v_dr not in (v_direction, 2*v_direction) then
      return false;
    end if;
  else
    if abs(v_dr) <> abs(v_dc) or abs(v_dr) not in (1,2) then
      return false;
    end if;
  end if;
  if abs(v_dr) = 1 then
    return true;
  end if;
  v_middle := p_board ->> (((p_from / 8 + p_to / 8) / 2) * 8 + ((p_from % 8 + p_to % 8) / 2));
  return v_middle is not null and v_middle in ('r','R','b','B') and lower(v_middle) <> p_side;
end;
$function$;

create or replace function app_private.checkers_piece_has_capture(
  p_board jsonb, p_from integer, p_side text
)
returns boolean
language plpgsql immutable security invoker set search_path = ''
as $function$
declare
  v_to integer;
begin
  for v_to in 0..63 loop
    if app_private.is_valid_checkers_move(p_board, p_from, v_to, p_side)
       and abs((v_to / 8) - (p_from / 8)) = 2 then
      return true;
    end if;
  end loop;
  return false;
end;
$function$;

create or replace function app_private.checkers_side_has_capture(
  p_board jsonb, p_side text
)
returns boolean
language plpgsql immutable security invoker set search_path = ''
as $function$
declare
  v_from integer;
  v_piece text;
begin
  for v_from in 0..63 loop
    v_piece := p_board ->> v_from;
    if v_piece is not null and lower(v_piece) = p_side
       and app_private.checkers_piece_has_capture(p_board, v_from, p_side) then
      return true;
    end if;
  end loop;
  return false;
end;
$function$;

create or replace function app_private.checkers_side_has_move(
  p_board jsonb, p_side text
)
returns boolean
language plpgsql immutable security invoker set search_path = ''
as $function$
declare
  v_from integer;
  v_to integer;
  v_piece text;
  v_has_capture boolean;
begin
  v_has_capture := app_private.checkers_side_has_capture(p_board, p_side);
  for v_from in 0..63 loop
    v_piece := p_board ->> v_from;
    if v_piece is null or lower(v_piece) <> p_side then continue; end if;
    for v_to in 0..63 loop
      if app_private.is_valid_checkers_move(p_board, v_from, v_to, p_side) then
        if abs((v_to / 8) - (v_from / 8)) = 2 or not v_has_capture then
          return true;
        end if;
      end if;
    end loop;
  end loop;
  return false;
end;
$function$;

revoke all on function app_private.is_valid_checkers_move(jsonb,integer,integer,text) from public, anon, authenticated;
revoke all on function app_private.checkers_piece_has_capture(jsonb,integer,text) from public, anon, authenticated;
revoke all on function app_private.checkers_side_has_capture(jsonb,text) from public, anon, authenticated;
revoke all on function app_private.checkers_side_has_move(jsonb,text) from public, anon, authenticated;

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
  if p_game_type is null or p_game_type not in ('tic_tac_toe','chess','checkers') then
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
  if not public.are_friends(v_user_id, v_opponent_id) then
    raise exception 'You can only invite an accepted friend' using errcode = '42501';
  end if;

  if p_game_type = 'tic_tac_toe' then
    select jsonb_agg(to_jsonb(''::text) order by g.i)
      into v_board from pg_catalog.generate_series(0,8) as g(i);
    v_initial_state := jsonb_build_object('board',v_board,'turn','X');
  elsif p_game_type = 'chess' then
    select jsonb_agg(case (g.i/8)
      when 0 then to_jsonb((array['bR','bN','bB','bQ','bK','bB','bN','bR'])[(g.i%8)+1])
      when 1 then to_jsonb('bP'::text)
      when 6 then to_jsonb('wP'::text)
      when 7 then to_jsonb((array['wR','wN','wB','wQ','wK','wB','wN','wR'])[(g.i%8)+1])
      else 'null'::jsonb end order by g.i)
      into v_board from pg_catalog.generate_series(0,63) as g(i);
    v_initial_state := jsonb_build_object('board',v_board,'turn','white');
  else
    select jsonb_agg(case
      when (g.i/8) between 0 and 2 and (g.i/8 + g.i%8)%2=1 then to_jsonb('b'::text)
      when (g.i/8) between 5 and 7 and (g.i/8 + g.i%8)%2=1 then to_jsonb('r'::text)
      else 'null'::jsonb end order by g.i)
      into v_board from pg_catalog.generate_series(0,63) as g(i);
    v_initial_state := jsonb_build_object('board',v_board,'turn','r','chain_from',null);
  end if;

  insert into public.game_sessions(chat_id,game_type,created_by,opponent_id,current_turn_user_id,state)
  values (p_chat_id,p_game_type,v_user_id,v_opponent_id,v_user_id,v_initial_state)
  returning id into v_session_id;
  return v_session_id;
end;
$function$;

create or replace function app_private.submit_game_move(
  p_session_id uuid, p_move jsonb, p_new_state jsonb,
  p_next_turn_user_id uuid, p_winner_id uuid default null, p_is_draw boolean default false
)
returns public.game_sessions
language plpgsql security definer set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_session public.game_sessions;
  v_move_number integer;
  v_expected_next uuid;
  v_mark text;
  v_next_mark text;
  v_cell integer;
  v_old_board jsonb;
  v_new_board jsonb;
  v_old_value text;
  v_new_value text;
  v_has_winner boolean := false;
  v_is_draw boolean := false;
  v_side text;
  v_from integer;
  v_to integer;
  v_piece text;
  v_expected_piece text;
  v_captured_piece text;
  v_capture_index integer;
  v_chain_from integer;
  v_chain_continues boolean := false;
  v_opponent_side text;
  v_mandatory_capture boolean;
  i integer;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  if p_move is null or jsonb_typeof(p_move) <> 'object' or pg_column_size(p_move) > 4096
     or p_new_state is null or jsonb_typeof(p_new_state) <> 'object' or pg_column_size(p_new_state) > 32768 then
    raise exception 'Invalid game move or state' using errcode = '22023';
  end if;
  select s.* into v_session from public.game_sessions s where s.id = p_session_id for update;
  if v_session.id is null or v_user_id not in (v_session.created_by,v_session.opponent_id) then
    raise exception 'Game not found' using errcode = 'P0002';
  end if;
  if v_session.status <> 'active' or v_session.current_turn_user_id <> v_user_id then
    raise exception 'It is not your turn' using errcode = '42501';
  end if;
  v_expected_next := case when v_user_id = v_session.created_by then v_session.opponent_id else v_session.created_by end;

  if v_session.game_type = 'tic_tac_toe' then
    if p_move ->> 'cell' is null or (p_move ->> 'cell') !~ '^[0-8]$'
       or p_new_state ->> 'turn' is null then
      raise exception 'Invalid tic-tac-toe move' using errcode = '22023';
    end if;
    v_mark := case when v_user_id = v_session.created_by then 'X' else 'O' end;
    v_next_mark := case when v_mark = 'X' then 'O' else 'X' end;
    if v_session.state ->> 'turn' is distinct from v_mark or p_move ->> 'mark' is distinct from v_mark then
      raise exception 'Tic-tac-toe turn or mark is inconsistent' using errcode = '22023';
    end if;
    v_cell := (p_move ->> 'cell')::integer;
    v_old_board := v_session.state -> 'board';
    v_new_board := p_new_state -> 'board';
    if jsonb_typeof(v_old_board) <> 'array' or jsonb_array_length(v_old_board) <> 9
       or jsonb_typeof(v_new_board) <> 'array' or jsonb_array_length(v_new_board) <> 9
       or p_new_state ->> 'turn' is distinct from v_next_mark then
      raise exception 'Invalid tic-tac-toe board state' using errcode = '22023';
    end if;
    if v_mark = 'X' then
      if (select count(*) from jsonb_array_elements_text(v_old_board) as cell(value) where cell.value = 'X')
         <> (select count(*) from jsonb_array_elements_text(v_old_board) as cell(value) where cell.value = 'O') then
        raise exception 'Unexpected X/O turn order' using errcode = '22023';
      end if;
    else
      if (select count(*) from jsonb_array_elements_text(v_old_board) as cell(value) where cell.value = 'X')
         <> (select count(*) from jsonb_array_elements_text(v_old_board) as cell(value) where cell.value = 'O') + 1 then
        raise exception 'Unexpected X/O turn order' using errcode = '22023';
      end if;
    end if;
    for i in 0..8 loop
      v_old_value := v_old_board ->> i;
      v_new_value := v_new_board ->> i;
      if v_old_value is null or v_new_value is null
         or v_old_value not in ('','X','O') or v_new_value not in ('','X','O') then
        raise exception 'Invalid tic-tac-toe cell value' using errcode = '22023';
      end if;
      if i = v_cell then
        if v_old_value <> '' or v_new_value <> v_mark then
          raise exception 'Cell is occupied or move does not match' using errcode = '22023';
        end if;
      elsif v_new_value is distinct from v_old_value then
        raise exception 'A move may change only one cell' using errcode = '22023';
      end if;
    end loop;
    v_has_winner := exists (
      select 1 from (values
        (array[0,1,2]),(array[3,4,5]),(array[6,7,8]),
        (array[0,3,6]),(array[1,4,7]),(array[2,5,8]),(array[0,4,8]),(array[2,4,6])
      ) as lines(cells)
      where v_new_board ->> cells[1] = v_mark
        and v_new_board ->> cells[2] = v_mark
        and v_new_board ->> cells[3] = v_mark
    );
    v_is_draw := not v_has_winner and not exists (
      select 1 from jsonb_array_elements_text(v_new_board) as cell(value) where cell.value = ''
    );
    if p_winner_id is distinct from (case when v_has_winner then v_user_id else null end)
       or p_is_draw is distinct from v_is_draw then
      raise exception 'Game result does not match the board' using errcode = '22023';
    end if;
    if (v_has_winner or v_is_draw) and p_next_turn_user_id is not null then
      raise exception 'A finished game cannot have a next turn' using errcode = '22023';
    end if;
    if not v_has_winner and not v_is_draw and p_next_turn_user_id is distinct from v_expected_next then
      raise exception 'Next turn must belong to the other player' using errcode = '22023';
    end if;

  elsif v_session.game_type = 'chess' then
    v_side := case when v_user_id = v_session.created_by then 'w' else 'b' end;
    if v_session.state ->> 'turn' is distinct from (case when v_side = 'w' then 'white' else 'black' end) then
      raise exception 'Chess turn is inconsistent' using errcode = '22023';
    end if;
    v_old_board := v_session.state -> 'board';
    v_new_board := p_new_state -> 'board';
    if jsonb_typeof(v_old_board) <> 'array' or jsonb_array_length(v_old_board) <> 64
       or jsonb_typeof(v_new_board) <> 'array' or jsonb_array_length(v_new_board) <> 64 then
      raise exception 'Invalid chess board state' using errcode = '22023';
    end if;
    if p_move ->> 'from' is null or p_move ->> 'from' !~ '^(0|[1-9]|[1-5][0-9]|6[0-3])$'
       or p_move ->> 'to' is null or p_move ->> 'to' !~ '^(0|[1-9]|[1-5][0-9]|6[0-3])$' then
      raise exception 'Invalid chess move coordinates' using errcode = '22023';
    end if;
    v_from := (p_move ->> 'from')::integer;
    v_to := (p_move ->> 'to')::integer;
    v_piece := v_old_board ->> v_from;
    v_captured_piece := v_old_board ->> v_to;
    if v_piece is null or p_move ->> 'piece' is distinct from v_piece
       or not app_private.is_valid_chess_move(v_old_board,v_from,v_to,v_side) then
      raise exception 'Illegal chess move' using errcode = '22023';
    end if;
    if (select count(*) from jsonb_array_elements_text(v_old_board) as p(value) where p.value = 'wK') <> 1
       or (select count(*) from jsonb_array_elements_text(v_old_board) as p(value) where p.value = 'bK') <> 1 then
      raise exception 'Invalid chess position' using errcode = '22023';
    end if;
    v_expected_piece := case when substring(v_piece from 2 for 1) = 'P' and v_to / 8 in (0,7)
      then v_side || 'Q' else v_piece end;
    for i in 0..63 loop
      v_old_value := v_old_board ->> i;
      v_new_value := v_new_board ->> i;
      if v_new_value is not null and v_new_value not in ('wK','wQ','wR','wB','wN','wP','bK','bQ','bR','bB','bN','bP') then
        raise exception 'Invalid chess piece value' using errcode = '22023';
      end if;
      if i = v_from then
        if v_new_value is not null then raise exception 'Chess source square must be empty' using errcode = '22023'; end if;
      elsif i = v_to then
        if v_new_value is distinct from v_expected_piece then raise exception 'Chess destination square does not match' using errcode = '22023'; end if;
      elsif v_new_value is distinct from v_old_value then
        raise exception 'A chess move may only change its source and destination' using errcode = '22023';
      end if;
    end loop;
    v_has_winner := v_captured_piece = case when v_side = 'w' then 'bK' else 'wK' end;
    if p_winner_id is distinct from (case when v_has_winner then v_user_id else null end) or p_is_draw then
      raise exception 'Chess result does not match the move' using errcode = '22023';
    end if;
    if (v_has_winner and p_next_turn_user_id is not null)
       or (not v_has_winner and p_next_turn_user_id is distinct from v_expected_next) then
      raise exception 'Invalid next player for chess move' using errcode = '22023';
    end if;

  elsif v_session.game_type = 'checkers' then
    v_side := case when v_user_id = v_session.created_by then 'r' else 'b' end;
    v_opponent_side := case when v_side = 'r' then 'b' else 'r' end;
    if v_session.state ->> 'turn' is distinct from v_side then
      raise exception 'Checkers turn is inconsistent' using errcode = '22023';
    end if;
    v_old_board := v_session.state -> 'board';
    v_new_board := p_new_state -> 'board';
    if jsonb_typeof(v_old_board) <> 'array' or jsonb_array_length(v_old_board) <> 64
       or jsonb_typeof(v_new_board) <> 'array' or jsonb_array_length(v_new_board) <> 64 then
      raise exception 'Invalid checkers board state' using errcode = '22023';
    end if;
    if p_move ->> 'from' is null or p_move ->> 'from' !~ '^(0|[1-9]|[1-5][0-9]|6[0-3])$'
       or p_move ->> 'to' is null or p_move ->> 'to' !~ '^(0|[1-9]|[1-5][0-9]|6[0-3])$' then
      raise exception 'Invalid checkers move coordinates' using errcode = '22023';
    end if;
    v_from := (p_move ->> 'from')::integer;
    v_to := (p_move ->> 'to')::integer;
    v_piece := v_old_board ->> v_from;
    v_capture_index := case when abs((v_to / 8) - (v_from / 8)) = 2
      then (((v_from / 8 + v_to / 8) / 2) * 8) + ((v_from % 8 + v_to % 8) / 2)
      else null end;
    v_captured_piece := case when v_capture_index is null then null else v_old_board ->> v_capture_index end;
    if v_piece is null or p_move ->> 'piece' is distinct from v_piece
       or not app_private.is_valid_checkers_move(v_old_board,v_from,v_to,v_side) then
      raise exception 'Illegal checkers move' using errcode = '22023';
    end if;
    if v_session.state ->> 'chain_from' is not null then
      if (v_session.state ->> 'chain_from') !~ '^(0|[1-9]|[1-5][0-9]|6[0-3])
         or (v_session.state ->> 'chain_from')::integer <> v_from then
        raise exception 'Continue the capture with the same checker' using errcode = '22023';
      end if;
    elsif app_private.checkers_side_has_capture(v_old_board,v_side)
          and v_capture_index is null then
      raise exception 'A capture is mandatory' using errcode = '22023';
    end if;
    v_expected_piece := case
      when v_piece = 'r' and v_to / 8 = 0 then 'R'
      when v_piece = 'b' and v_to / 8 = 7 then 'B'
      else v_piece end;
    for i in 0..63 loop
      v_old_value := v_old_board ->> i;
      v_new_value := v_new_board ->> i;
      if v_new_value is not null and v_new_value not in ('r','R','b','B') then
        raise exception 'Invalid checkers piece value' using errcode = '22023';
      end if;
      if i = v_from then
        if v_new_value is not null then raise exception 'Checkers source square must be empty' using errcode = '22023'; end if;
      elsif i = v_to then
        if v_new_value is distinct from v_expected_piece then raise exception 'Checkers destination square does not match' using errcode = '22023'; end if;
      elsif v_capture_index is not null and i = v_capture_index then
        if v_new_value is not null then raise exception 'Captured checker must be removed' using errcode = '22023'; end if;
      elsif v_new_value is distinct from v_old_value then
        raise exception 'A checkers move may only change its source, destination and captured square' using errcode = '22023';
      end if;
    end loop;
    v_chain_continues := v_capture_index is not null
      and app_private.checkers_piece_has_capture(v_new_board,v_to,v_side);
    if v_chain_continues then
      if p_new_state ->> 'turn' is distinct from v_side
         or p_new_state ->> 'chain_from' is distinct from v_to::text
         or p_next_turn_user_id is distinct from v_user_id then
        raise exception 'Continue the capture before passing the turn' using errcode = '22023';
      end if;
    else
      if p_new_state ->> 'turn' is distinct from v_opponent_side
         or p_new_state ? 'chain_from' and p_new_state -> 'chain_from' <> 'null'::jsonb then
        raise exception 'Invalid next turn after checkers move' using errcode = '22023';
      end if;
      v_has_winner := not app_private.checkers_side_has_move(v_new_board,v_opponent_side);
      if (v_has_winner and p_next_turn_user_id is not null)
         or (not v_has_winner and p_next_turn_user_id is distinct from v_expected_next) then
        raise exception 'Invalid next player after checkers move' using errcode = '22023';
      end if;
    end if;
    if p_winner_id is distinct from (case when v_has_winner then v_user_id else null end) or p_is_draw then
      raise exception 'Checkers result does not match the board' using errcode = '22023';
    end if;
    if v_has_winner and p_next_turn_user_id is not null then
      raise exception 'A finished checkers game cannot have a next turn' using errcode = '22023';
    end if;
  else
    raise exception 'Online move validation is not enabled for this game yet' using errcode = '22023';
  end if;

  select coalesce(max(m.move_number),0)+1 into v_move_number
  from public.game_moves m where m.session_id = p_session_id;
  insert into public.game_moves(session_id,move_number,player_id,move)
  values (p_session_id,v_move_number,v_user_id,p_move);
  update public.game_sessions s set
    state = p_new_state,
    status = case when v_has_winner or v_is_draw then 'finished' else 'active' end,
    current_turn_user_id = case
      when v_has_winner or v_is_draw then null
      when v_session.game_type = 'checkers' and v_chain_continues then v_user_id
      else p_next_turn_user_id end,
    winner_id = p_winner_id,
    is_draw = p_is_draw,
    updated_at = now(),
    finished_at = case when v_has_winner or v_is_draw then now() else null end
  where s.id = p_session_id returning s.* into v_session;
  return v_session;
end;
$function$;

revoke all on function app_private.create_game_session(uuid,text,jsonb) from public, anon;
grant execute on function app_private.create_game_session(uuid,text,jsonb) to authenticated;
revoke all on function app_private.submit_game_move(uuid,jsonb,jsonb,uuid,uuid,boolean) from public, anon;
grant execute on function app_private.submit_game_move(uuid,jsonb,jsonb,uuid,uuid,boolean) to authenticated;

         or (v_session.state ->> 'chain_from')::integer <> v_from then
        raise exception 'Continue the capture with the same checker' using errcode = '22023';
      end if;
    elsif app_private.checkers_side_has_capture(v_old_board,v_side)
          and v_capture_index is null then
      raise exception 'A capture is mandatory' using errcode = '22023';
    end if;
    v_expected_piece := case
      when v_piece = 'r' and v_to / 8 = 0 then 'R'
      when v_piece = 'b' and v_to / 8 = 7 then 'B'
      else v_piece end;
    for i in 0..63 loop
      v_old_value := v_old_board ->> i;
      v_new_value := v_new_board ->> i;
      if v_new_value is not null and v_new_value not in ('r','R','b','B') then
        raise exception 'Invalid checkers piece value' using errcode = '22023';
      end if;
      if i = v_from then
        if v_new_value is not null then raise exception 'Checkers source square must be empty' using errcode = '22023'; end if;
      elsif i = v_to then
        if v_new_value is distinct from v_expected_piece then raise exception 'Checkers destination square does not match' using errcode = '22023'; end if;
      elsif v_capture_index is not null and i = v_capture_index then
        if v_new_value is not null then raise exception 'Captured checker must be removed' using errcode = '22023'; end if;
      elsif v_new_value is distinct from v_old_value then
        raise exception 'A checkers move may only change its source, destination and captured square' using errcode = '22023';
      end if;
    end loop;
    v_chain_continues := v_capture_index is not null
      and app_private.checkers_piece_has_capture(v_new_board,v_to,v_side);
    if v_chain_continues then
      if p_new_state ->> 'turn' is distinct from v_side
         or p_new_state ->> 'chain_from' is distinct from v_to::text
         or p_next_turn_user_id is distinct from v_user_id then
        raise exception 'Continue the capture before passing the turn' using errcode = '22023';
      end if;
    else
      if p_new_state ->> 'turn' is distinct from v_opponent_side
         or p_new_state ? 'chain_from' and p_new_state -> 'chain_from' <> 'null'::jsonb
         or p_next_turn_user_id is distinct from v_expected_next then
        raise exception 'Invalid next turn after checkers move' using errcode = '22023';
      end if;
      v_has_winner := not app_private.checkers_side_has_move(v_new_board,v_opponent_side);
    end if;
    if p_winner_id is distinct from (case when v_has_winner then v_user_id else null end) or p_is_draw then
      raise exception 'Checkers result does not match the board' using errcode = '22023';
    end if;
    if v_has_winner and p_next_turn_user_id is not null then
      raise exception 'A finished checkers game cannot have a next turn' using errcode = '22023';
    end if;
  else
    raise exception 'Online move validation is not enabled for this game yet' using errcode = '22023';
  end if;

  select coalesce(max(m.move_number),0)+1 into v_move_number
  from public.game_moves m where m.session_id = p_session_id;
  insert into public.game_moves(session_id,move_number,player_id,move)
  values (p_session_id,v_move_number,v_user_id,p_move);
  update public.game_sessions s set
    state = p_new_state,
    status = case when v_has_winner or v_is_draw then 'finished' else 'active' end,
    current_turn_user_id = case
      when v_has_winner or v_is_draw then null
      when v_session.game_type = 'checkers' and v_chain_continues then v_user_id
      else p_next_turn_user_id end,
    winner_id = p_winner_id,
    is_draw = p_is_draw,
    updated_at = now(),
    finished_at = case when v_has_winner or v_is_draw then now() else null end
  where s.id = p_session_id returning s.* into v_session;
  return v_session;
end;
$function$;

revoke all on function app_private.create_game_session(uuid,text,jsonb) from public, anon;
grant execute on function app_private.create_game_session(uuid,text,jsonb) to authenticated;
revoke all on function app_private.submit_game_move(uuid,jsonb,jsonb,uuid,uuid,boolean) from public, anon;
grant execute on function app_private.submit_game_move(uuid,jsonb,jsonb,uuid,uuid,boolean) to authenticated;
