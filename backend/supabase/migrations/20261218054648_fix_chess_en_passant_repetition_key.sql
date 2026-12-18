-- Count an en-passant right in repetition keys only when a legal
-- en-passant capture is actually available to the side to move.
create or replace function app_private.chess_has_legal_en_passant(
  p_board jsonb,
  p_turn text,
  p_en_passant_target integer
)
returns boolean
language plpgsql
immutable
security invoker
set search_path = ''
as $function$
declare
  v_side text;
  v_enemy text;
  v_capture_square integer;
  v_source_row integer;
  v_from integer;
  v_candidate jsonb;
begin
  if p_board is null
     or jsonb_typeof(p_board) is distinct from 'array'
     or jsonb_array_length(p_board) <> 64
     or p_turn is null
     or p_turn not in ('white', 'black')
     or p_en_passant_target is null
     or p_en_passant_target not between 0 and 63 then
    return false;
  end if;

  v_side := case when p_turn = 'white' then 'w' else 'b' end;
  v_enemy := case when v_side = 'w' then 'b' else 'w' end;

  -- White can capture on rank six; black can capture on rank three.
  if (v_side = 'w' and p_en_passant_target / 8 <> 2)
     or (v_side = 'b' and p_en_passant_target / 8 <> 5)
     or p_board ->> p_en_passant_target is not null then
    return false;
  end if;

  v_capture_square := p_en_passant_target + case when v_side = 'w' then 8 else -8 end;
  if v_capture_square not between 0 and 63
     or p_board ->> v_capture_square is distinct from (v_enemy || 'P') then
    return false;
  end if;

  v_source_row := p_en_passant_target / 8 + case when v_side = 'w' then 1 else -1 end;
  for v_from in 0..63 loop
    if p_board ->> v_from is distinct from (v_side || 'P')
       or v_from / 8 <> v_source_row
       or abs((v_from % 8) - (p_en_passant_target % 8)) <> 1 then
      continue;
    end if;

    -- Simulate the special capture and retain the right only if the
    -- moving side's king remains safe (including discovered-check cases).
    v_candidate := jsonb_set(
      jsonb_set(
        jsonb_set(p_board, array[v_from::text], 'null'::jsonb, false),
        array[p_en_passant_target::text], to_jsonb(v_side || 'P'), false
      ),
      array[v_capture_square::text], 'null'::jsonb, false
    );
    if not app_private.chess_in_check(v_candidate, v_side) then
      return true;
    end if;
  end loop;

  return false;
end;
$function$;

create or replace function app_private.chess_position_key(
  p_board jsonb,
  p_turn text,
  p_castling text,
  p_en_passant_target integer
)
returns text
language plpgsql
immutable
security invoker
set search_path = ''
as $function$
declare
  v_board_key text;
  v_effective_en_passant_target integer;
begin
  if jsonb_typeof(p_board) <> 'array' or jsonb_array_length(p_board) <> 64 then
    raise exception 'Invalid chess board for position key' using errcode = '22023';
  end if;

  select string_agg(coalesce(square.value, '-'), ',' order by square.ordinality)
    into v_board_key
  from jsonb_array_elements_text(p_board) with ordinality as square(value, ordinality);

  v_effective_en_passant_target := case
    when app_private.chess_has_legal_en_passant(p_board, p_turn, p_en_passant_target)
      then p_en_passant_target
    else null
  end;

  return pg_catalog.md5(
    coalesce(v_board_key, '') || '|' || coalesce(p_turn, '') || '|' ||
    coalesce(p_castling, '') || '|' ||
    coalesce(v_effective_en_passant_target::text, '-')
  );
end;
$function$;

revoke all on function app_private.chess_has_legal_en_passant(jsonb, text, integer)
  from public, anon, authenticated;
