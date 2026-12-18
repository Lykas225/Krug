-- Keep invite authorization unchanged and return a Russian error message.
-- Accepted friends and members of the chat's shared family remain allowed.

-- Allow online-game invitations between members of the same family,
-- even when they have not separately accepted a friend request.
-- Existing direct-chat membership and two-participant checks remain mandatory.

create or replace function app_private.create_game_session(
  p_chat_id uuid,
  p_game_type text,
  p_initial_state jsonb default '{}'::jsonb
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_opponent_id uuid;
  v_session_id uuid;
  v_initial_state jsonb;
  v_board jsonb;
begin
  if v_user_id is null then
    raise exception 'Authentication required' using errcode = '28000';
  end if;

  if p_game_type is null or p_game_type not in ('tic_tac_toe','chess','checkers','battleship') then
    raise exception 'Online mode is not enabled for this game yet' using errcode = '22023';
  end if;

  if p_initial_state is null
     or jsonb_typeof(p_initial_state) <> 'object'
     or pg_column_size(p_initial_state) > 32768 then
    raise exception 'Invalid initial game state' using errcode = '22023';
  end if;

  if not exists (
    select 1
    from public.chats c
    join public.chat_members cm on cm.chat_id = c.id
    where c.id = p_chat_id
      and c.kind = 'direct'
      and cm.user_id = v_user_id
  ) then
    raise exception 'A direct chat membership is required' using errcode = '42501';
  end if;

  select cm.user_id
    into v_opponent_id
  from public.chat_members cm
  where cm.chat_id = p_chat_id
    and cm.user_id <> v_user_id
  order by cm.joined_at
  limit 1;

  if v_opponent_id is null
     or (select count(*) from public.chat_members cm where cm.chat_id = p_chat_id) <> 2 then
    raise exception 'Game invitations require a two-person direct chat' using errcode = '22023';
  end if;

  -- Friends may play as before. Family members may also play when both
  -- accounts belong to the family that owns this direct chat.
  if not coalesce(public.are_friends(v_user_id, v_opponent_id), false)
     and not exists (
       select 1
       from public.chats c
       join public.family_members inviter
         on inviter.family_id = c.family_id
        and inviter.user_id = v_user_id
       join public.family_members opponent
         on opponent.family_id = c.family_id
        and opponent.user_id = v_opponent_id
       where c.id = p_chat_id
         and c.family_id is not null
     ) then
    raise exception 'Приглашать в игру можно только друга или участника вашей семьи' using errcode = '42501';
  end if;

  if p_game_type = 'tic_tac_toe' then
    select jsonb_agg(to_jsonb(''::text) order by g.i)
      into v_board
    from pg_catalog.generate_series(0,8) as g(i);
    v_initial_state := jsonb_build_object('board',v_board,'turn','X');
  elsif p_game_type = 'chess' then
    select jsonb_agg(case (g.i / 8)
      when 0 then to_jsonb((array['bR','bN','bB','bQ','bK','bB','bN','bR'])[(g.i % 8)+1])
      when 1 then to_jsonb('bP'::text)
      when 6 then to_jsonb('wP'::text)
      when 7 then to_jsonb((array['wR','wN','wB','wQ','wK','wB','wN','wR'])[(g.i % 8)+1])
      else 'null'::jsonb end order by g.i)
      into v_board
    from pg_catalog.generate_series(0,63) as g(i);
    v_initial_state := jsonb_build_object('board',v_board,'turn','white');
  elsif p_game_type = 'checkers' then
    select jsonb_agg(case
      when (g.i / 8) between 0 and 2 and ((g.i / 8) + (g.i % 8)) % 2 = 1 then to_jsonb('b'::text)
      when (g.i / 8) between 5 and 7 and ((g.i / 8) + (g.i % 8)) % 2 = 1 then to_jsonb('r'::text)
      else 'null'::jsonb end order by g.i)
      into v_board
    from pg_catalog.generate_series(0,63) as g(i);
    v_initial_state := jsonb_build_object('board',v_board,'turn','r','chain_from',null);
  else
    v_initial_state := jsonb_build_object('shots','[]'::jsonb);
  end if;

  insert into public.game_sessions(
    chat_id,game_type,created_by,opponent_id,current_turn_user_id,state
  )
  values (
    p_chat_id,p_game_type,v_user_id,v_opponent_id,v_user_id,v_initial_state
  )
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
