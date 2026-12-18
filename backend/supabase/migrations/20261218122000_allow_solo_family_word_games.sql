-- Allow the creator to start and play a family word game alone.
-- Family members may still join the active room later (up to 20 participants).

create or replace function public.create_family_word_game(p_family_id uuid, p_puzzle_id text)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_catalog app_private.family_word_game_catalog;
  v_room_id uuid;
  v_initial_state jsonb;
begin
  if v_user_id is null then
    raise exception 'Authentication required' using errcode = '28000';
  end if;

  if not exists (
    select 1
    from public.family_members fm
    where fm.family_id = p_family_id
      and fm.user_id = v_user_id
  ) then
    raise exception 'Only family members can create a shared game' using errcode = '42501';
  end if;

  select *
  into v_catalog
  from app_private.family_word_game_catalog c
  where c.puzzle_id = p_puzzle_id;

  if v_catalog.puzzle_id is null then
    raise exception 'This family puzzle is unavailable' using errcode = '22023';
  end if;

  v_initial_state := jsonb_build_object(
    'answers', '{}'::jsonb,
    'words', '[]'::jsonb,
    'members', jsonb_build_array(v_user_id::text),
    'turn_order', jsonb_build_array(v_user_id::text),
    'scores', jsonb_build_object(v_user_id::text, 0),
    'turn_index', 0,
    'turn_number', 0,
    'last_letter', coalesce(v_catalog.puzzle->>'start_letter', '')
  );

  insert into public.family_word_game_rooms (
    family_id,
    created_by,
    game_type,
    puzzle_id,
    puzzle,
    state,
    status,
    current_turn_user_id
  )
  values (
    p_family_id,
    v_user_id,
    v_catalog.game_type,
    v_catalog.puzzle_id,
    v_catalog.puzzle,
    v_initial_state,
    'active',
    case when v_catalog.game_type = 'words' then v_user_id else null end
  )
  returning id into v_room_id;

  insert into app_private.family_word_game_solutions (room_id, solution, dictionary)
  values (v_room_id, v_catalog.solution, v_catalog.dictionary);

  return v_room_id;
end;
$function$;

revoke all on function public.create_family_word_game(uuid, text) from public, anon;
grant execute on function public.create_family_word_game(uuid, text) to authenticated;

-- Rooms created by the previous version can also be played alone.
update public.family_word_game_rooms r
set status = 'active',
    current_turn_user_id = case
      when r.game_type = 'words' then r.created_by
      else r.current_turn_user_id
    end,
    updated_at = now()
where r.status = 'waiting';
