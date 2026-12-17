-- Add server-side king safety, checkmate and stalemate validation.
create or replace function app_private.chess_square_attacked(
  p_board jsonb, p_square integer, p_by_side text
)
returns boolean
language plpgsql
immutable
security invoker
set search_path = ''
as $function$
declare
  v_from integer;
  v_piece text;
  v_kind text;
  v_fr integer;
  v_fc integer;
  v_tr integer := p_square / 8;
  v_tc integer := p_square % 8;
  v_dr integer;
  v_dc integer;
  v_step_r integer;
  v_step_c integer;
  v_r integer;
  v_c integer;
  v_clear boolean;
begin
  if p_square not between 0 and 63 or p_by_side not in ('w','b')
     or jsonb_typeof(p_board) <> 'array' or jsonb_array_length(p_board) <> 64 then
    return false;
  end if;
  for v_from in 0..63 loop
    v_piece := p_board ->> v_from;
    if v_piece is null or left(v_piece,1) <> p_by_side then continue; end if;
    v_kind := substring(v_piece from 2 for 1);
    v_fr := v_from / 8;
    v_fc := v_from % 8;
    v_dr := v_tr - v_fr;
    v_dc := v_tc - v_fc;
    if v_kind = 'P' then
      if v_dr = (case when p_by_side = 'w' then -1 else 1 end) and abs(v_dc) = 1 then
        return true;
      end if;
    elsif v_kind = 'N' then
      if (abs(v_dr) = 2 and abs(v_dc) = 1) or (abs(v_dr) = 1 and abs(v_dc) = 2) then
        return true;
      end if;
    elsif v_kind = 'K' then
      if greatest(abs(v_dr),abs(v_dc)) = 1 then return true; end if;
    elsif (v_kind = 'R' and ((v_dr = 0 and v_dc <> 0) or (v_dc = 0 and v_dr <> 0)))
       or (v_kind = 'B' and abs(v_dr) = abs(v_dc) and v_dr <> 0)
       or (v_kind = 'Q' and (((v_dr = 0 and v_dc <> 0) or (v_dc = 0 and v_dr <> 0))
                              or (abs(v_dr) = abs(v_dc) and v_dr <> 0))) then
      v_step_r := case when v_dr > 0 then 1 when v_dr < 0 then -1 else 0 end;
      v_step_c := case when v_dc > 0 then 1 when v_dc < 0 then -1 else 0 end;
      v_r := v_fr + v_step_r;
      v_c := v_fc + v_step_c;
      v_clear := true;
      while v_r <> v_tr or v_c <> v_tc loop
        if p_board ->> (v_r * 8 + v_c) is not null then
          v_clear := false;
          exit;
        end if;
        v_r := v_r + v_step_r;
        v_c := v_c + v_step_c;
      end loop;
      if v_clear then return true; end if;
    end if;
  end loop;
  return false;
end;
$function$;

create or replace function app_private.chess_in_check(p_board jsonb, p_side text)
returns boolean
language plpgsql
immutable
security invoker
set search_path = ''
as $function$
declare
  v_king_square integer;
  v_enemy text := case when p_side = 'w' then 'b' else 'w' end;
begin
  if p_side not in ('w','b') or jsonb_typeof(p_board) <> 'array' or jsonb_array_length(p_board) <> 64 then
    return true;
  end if;
  select (entry.ordinality - 1)::integer into v_king_square
  from jsonb_array_elements_text(p_board) with ordinality as entry(value, ordinality)
  where entry.value = p_side || 'K'
  limit 1;
  if v_king_square is null then return true; end if;
  return app_private.chess_square_attacked(p_board, v_king_square, v_enemy);
end;
$function$;

create or replace function app_private.chess_has_legal_move(p_board jsonb, p_side text)
returns boolean
language plpgsql
immutable
security invoker
set search_path = ''
as $function$
declare
  v_from integer;
  v_to integer;
  v_piece text;
  v_after_piece text;
  v_candidate jsonb;
  v_enemy text := case when p_side = 'w' then 'b' else 'w' end;
begin
  if p_side not in ('w','b') or jsonb_typeof(p_board) <> 'array' or jsonb_array_length(p_board) <> 64 then
    return false;
  end if;
  for v_from in 0..63 loop
    v_piece := p_board ->> v_from;
    if v_piece is null or left(v_piece,1) <> p_side then continue; end if;
    for v_to in 0..63 loop
      if p_board ->> v_to = v_enemy || 'K' then continue; end if;
      if not app_private.is_valid_chess_move(p_board,v_from,v_to,p_side) then continue; end if;
      v_after_piece := case
        when substring(v_piece from 2 for 1) = 'P' and v_to / 8 in (0,7) then p_side || 'Q'
        else v_piece
      end;
      v_candidate := jsonb_set(
        jsonb_set(p_board, array[v_from::text], 'null'::jsonb, false),
        array[v_to::text], to_jsonb(v_after_piece), false
      );
      if not app_private.chess_in_check(v_candidate,p_side) then return true; end if;
    end loop;
  end loop;
  return false;
end;
$function$;

revoke all on function app_private.chess_square_attacked(jsonb,integer,text) from public, anon, authenticated;
revoke all on function app_private.chess_in_check(jsonb,text) from public, anon, authenticated;
revoke all on function app_private.chess_has_legal_move(jsonb,text) from public, anon, authenticated;

create or replace function app_private.submit_game_move(
  p_session_id uuid, p_move jsonb, p_new_state jsonb,
  p_next_turn_user_id uuid, p_winner_id uuid default null, p_is_draw boolean default false
)
returns public.game_sessions
language plpgsql
security definer
set search_path = ''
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
  v_opponent_side text;
  v_in_check boolean;
  i integer;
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

  v_expected_next := case when v_user_id = v_session.created_by then v_session.opponent_id else v_session.created_by end;
  if v_session.game_type = 'tic_tac_toe' then
    if p_move ->> 'cell' is null or (p_move ->> 'cell') !~ '^[0-8]$'
       or p_new_state ->> 'turn' is null then
      raise exception 'Invalid tic-tac-toe move' using errcode = '22023';
    end if;
    v_mark := case when v_user_id = v_session.created_by then 'X' else 'O' end;
    v_next_mark := case when v_mark = 'X' then 'O' else 'X' end;
    if v_session.state ->> 'turn' is distinct from v_mark then
      raise exception 'Game state turn is inconsistent' using errcode = '22023';
    end if;
    if p_move ->> 'mark' is distinct from v_mark then
      raise exception 'Invalid tic-tac-toe mark' using errcode = '22023';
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
         or v_old_value not in ('', 'X', 'O') or v_new_value not in ('', 'X', 'O') then
        raise exception 'Invalid tic-tac-toe cell value' using errcode = '22023';
      end if;
      if i = v_cell then
        if v_old_value <> '' or v_new_value <> v_mark then
          raise exception 'Cell is already occupied or move does not match' using errcode = '22023';
        end if;
      elsif v_new_value is distinct from v_old_value then
        raise exception 'A move may change only one cell' using errcode = '22023';
      end if;
    end loop;
    v_has_winner := exists (
      select 1 from (values
        (array[0,1,2]), (array[3,4,5]), (array[6,7,8]),
        (array[0,3,6]), (array[1,4,7]), (array[2,5,8]),
        (array[0,4,8]), (array[2,4,6])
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
    v_opponent_side := case when v_side = 'w' then 'b' else 'w' end;
    if v_session.state ->> 'turn' is distinct from (case when v_side = 'w' then 'white' else 'black' end) then
      raise exception 'Chess turn is inconsistent' using errcode = '22023';
    end if;
    v_old_board := v_session.state -> 'board';
    v_new_board := p_new_state -> 'board';
    if jsonb_typeof(v_old_board) <> 'array' or jsonb_array_length(v_old_board) <> 64
       or jsonb_typeof(v_new_board) <> 'array' or jsonb_array_length(v_new_board) <> 64
       or p_new_state ->> 'turn' is distinct from (case when v_side = 'w' then 'black' else 'white' end) then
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
       or v_captured_piece = v_opponent_side || 'K'
       or not app_private.is_valid_chess_move(v_old_board, v_from, v_to, v_side) then
      raise exception 'Illegal chess move' using errcode = '22023';
    end if;
    if (select count(*) from jsonb_array_elements_text(v_old_board) as p(value) where p.value = 'wK') <> 1
       or (select count(*) from jsonb_array_elements_text(v_old_board) as p(value) where p.value = 'bK') <> 1 then
      raise exception 'Invalid chess position' using errcode = '22023';
    end if;
    v_expected_piece := case
      when substring(v_piece from 2 for 1) = 'P' and v_to / 8 in (0, 7) then v_side || 'Q'
      else v_piece
    end;
    for i in 0..63 loop
      v_old_value := v_old_board ->> i;
      v_new_value := v_new_board ->> i;
      if v_new_value is not null and v_new_value not in
        ('wK','wQ','wR','wB','wN','wP','bK','bQ','bR','bB','bN','bP') then
        raise exception 'Invalid chess piece value' using errcode = '22023';
      end if;
      if i = v_from then
        if v_new_value is not null then raise exception 'Chess source square must be empty' using errcode = '22023'; end if;
      elsif i = v_to then
        if v_new_value is distinct from v_expected_piece then
          raise exception 'Chess destination square does not match the move' using errcode = '22023';
        end if;
      elsif v_new_value is distinct from v_old_value then
        raise exception 'A chess move may only change its source and destination' using errcode = '22023';
      end if;
    end loop;

    -- The server, not the client, decides whether the move leaves a king in check
    -- and whether the resulting position is checkmate or stalemate.
    if app_private.chess_in_check(v_new_board, v_side) then
      raise exception 'A king cannot remain in check after its move' using errcode = '22023';
    end if;
    v_in_check := app_private.chess_in_check(v_new_board, v_opponent_side);
    v_has_winner := v_in_check
      and not app_private.chess_has_legal_move(v_new_board, v_opponent_side);
    v_is_draw := not v_in_check
      and not app_private.chess_has_legal_move(v_new_board, v_opponent_side);

    -- Ignore client-supplied result fields for chess; calculate them from the board.
    p_winner_id := case when v_has_winner then v_user_id else null end;
    p_is_draw := v_is_draw;
    p_next_turn_user_id := case
      when v_has_winner or v_is_draw then null
      else v_expected_next
    end;
  else
    raise exception 'Online move validation is not enabled for this game yet' using errcode = '22023';
  end if;

  select coalesce(max(m.move_number), 0) + 1 into v_move_number
  from public.game_moves m where m.session_id = p_session_id;
  insert into public.game_moves(session_id, move_number, player_id, move)
  values (p_session_id, v_move_number, v_user_id, p_move);
  update public.game_sessions s
  set state = p_new_state,
      status = case when v_has_winner or v_is_draw then 'finished' else 'active' end,
      current_turn_user_id = case when v_has_winner or v_is_draw then null else p_next_turn_user_id end,
      winner_id = p_winner_id, is_draw = p_is_draw, updated_at = now(),
      finished_at = case when v_has_winner or v_is_draw then now() else null end
  where s.id = p_session_id returning s.* into v_session;
  return v_session;
end;
$function$;

revoke all on function app_private.submit_game_move(uuid,jsonb,jsonb,uuid,uuid,boolean) from public, anon;
grant execute on function app_private.submit_game_move(uuid,jsonb,jsonb,uuid,uuid,boolean) to authenticated;
