create schema if not exists app_private;

-- Shared family crossword, scanword, and word-chain rooms.
-- Public puzzle clues and shared progress are visible to family members only.
-- Solutions and the word dictionary remain in the private schema.

create table if not exists app_private.family_word_game_catalog (
  puzzle_id text primary key,
  game_type text not null check (game_type in ('crossword', 'scanword', 'words')),
  puzzle jsonb not null check (jsonb_typeof(puzzle) = 'object'),
  solution jsonb not null check (jsonb_typeof(solution) = 'object'),
  dictionary text[] not null default array[]::text[]
);

insert into app_private.family_word_game_catalog (puzzle_id, game_type, puzzle, solution, dictionary)
values
(
  'family_crossword_01', 'crossword',
  jsonb_build_object('title','Кроссворд: дома и рядом','rows',5,'cols',5,'entries',jsonb_build_array(
    jsonb_build_object('id','h1','number',1,'direction','across','row',1,'col',0,'length',3,'clue','Домашний питомец, который мурлычет'),
    jsonb_build_object('id','v1','number',2,'direction','down','row',1,'col',2,'length',3,'clue','Наречие: именно таким образом'),
    jsonb_build_object('id','h2','number',3,'direction','across','row',3,'col',0,'length',3,'clue','Овощ, который часто кладут в суп'),
    jsonb_build_object('id','v2','number',4,'direction','down','row',1,'col',0,'length',4,'clue','Газированный напиток с пузырьками'),
    jsonb_build_object('id','h3','number',5,'direction','across','row',4,'col',0,'length',3,'clue','Яркий попугай')
  )),
  jsonb_build_object('answers',jsonb_build_object('h1','КОТ','v1','ТАК','h2','ЛУК','v2','КОЛА','h3','АРА')),
  array[]::text[]
),
(
  'family_crossword_02', 'crossword',
  jsonb_build_object('title','Кроссворд: слова вокруг нас','rows',5,'cols',5,'entries',jsonb_build_array(
    jsonb_build_object('id','h1','number',1,'direction','across','row',1,'col',0,'length',3,'clue','Овощ с острым вкусом'),
    jsonb_build_object('id','v1','number',2,'direction','down','row',1,'col',2,'length',3,'clue','Крупное морское животное с плавниками'),
    jsonb_build_object('id','h2','number',3,'direction','across','row',3,'col',0,'length',3,'clue','Повседневная жизнь и уклад'),
    jsonb_build_object('id','v2','number',4,'direction','down','row',1,'col',0,'length',3,'clue','Передняя часть головы'),
    jsonb_build_object('id','h3','number',5,'direction','across','row',2,'col',0,'length',5,'clue','Чувство, когда человека обидели')
  )),
  jsonb_build_object('answers',jsonb_build_object('h1','ЛУК','v1','КИТ','h2','БЫТ','v2','ЛОБ','h3','ОБИДА')),
  array[]::text[]
),
(
  'family_scanword_01', 'scanword',
  jsonb_build_object('title','Сканворд: простые слова','rows',5,'cols',5,'entries',jsonb_build_array(
    jsonb_build_object('id','h1','number',1,'direction','across','row',1,'col',0,'length',3,'clue','Место, где живёт семья'),
    jsonb_build_object('id','v1','number',2,'direction','down','row',1,'col',2,'length',3,'clue','Планета Земля или отсутствие войны'),
    jsonb_build_object('id','h2','number',3,'direction','across','row',3,'col',0,'length',3,'clue','Молочный продукт с дырочками'),
    jsonb_build_object('id','v2','number',4,'direction','down','row',1,'col',1,'length',3,'clue','Полосатые насекомые, которые жалят')
  )),
  jsonb_build_object('answers',jsonb_build_object('h1','ДОМ','v1','МИР','h2','СЫР','v2','ОСЫ')),
  array[]::text[]
),
(
  'family_scanword_02', 'scanword',
  jsonb_build_object('title','Сканворд: знакомые вещи','rows',5,'cols',5,'entries',jsonb_build_array(
    jsonb_build_object('id','h1','number',1,'direction','across','row',1,'col',0,'length',3,'clue','Часть лица, которой говорят'),
    jsonb_build_object('id','v1','number',2,'direction','down','row',1,'col',2,'length',3,'clue','Слово, означающее «именно таким образом»'),
    jsonb_build_object('id','h2','number',3,'direction','across','row',3,'col',0,'length',3,'clue','Овощ, который добавляют в суп'),
    jsonb_build_object('id','v2','number',4,'direction','down','row',1,'col',0,'length',4,'clue','Значение, роль в спектакле или жизни')
  )),
  jsonb_build_object('answers',jsonb_build_object('h1','РОТ','v1','ТАК','h2','ЛУК','v2','РОЛЬ')),
  array[]::text[]
),
(
  'family_words_chain_01', 'words',
  jsonb_build_object('title','Слова: семейная цепочка','start_letter','К','max_turns',12,
    'description','По очереди называйте слова. Каждое новое слово начинается на последнюю подходящую букву предыдущего.'),
  '{}'::jsonb,
  array['КОТ','ТОК','КИТ','ТОРТ','ТРАВА','АРБУЗ','ЗИМА','АПТЕКА','АВТОР','РЫБА',
    'АНАНАС','СОК','КОШКА','АКУЛА','АВТОБУС','САМОЛЕТ','САМОЛЁТ','ТЕЛЕФОН','НОСОРОГ',
    'ГОРОД','ДОМ','МОРЕ','ЕЖ','ЁЖ','ЖУК','КРАБ','БАНАН','СОЛНЦЕ','ЕЛЬ','ЛУНА',
    'СЛОН','НОГА','ЗАЯЦ','ЦИРК','РАК','КАРТА','АИСТ','ТУЧА','АПЕЛЬСИН',
    'НОС','СЫР','РОЗА','РУКА','АЛМАЗ']
)
on conflict (puzzle_id) do update
set game_type = excluded.game_type,
    puzzle = excluded.puzzle,
    solution = excluded.solution,
    dictionary = excluded.dictionary;

create table public.family_word_game_rooms (
  id uuid primary key default gen_random_uuid(),
  family_id uuid not null references public.families(id) on delete cascade,
  created_by uuid not null references auth.users(id) on delete cascade,
  game_type text not null check (game_type in ('crossword','scanword','words')),
  puzzle_id text not null,
  puzzle jsonb not null check (jsonb_typeof(puzzle) = 'object'),
  state jsonb not null default '{}'::jsonb check (jsonb_typeof(state) = 'object'),
  status text not null default 'waiting' check (status in ('waiting','active','finished','cancelled')),
  current_turn_user_id uuid references auth.users(id) on delete set null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  finished_at timestamptz
);

create index if not exists family_word_game_rooms_family_updated_idx
  on public.family_word_game_rooms (family_id, status, updated_at desc);

create table app_private.family_word_game_solutions (
  room_id uuid primary key references public.family_word_game_rooms(id) on delete cascade,
  solution jsonb not null check (jsonb_typeof(solution) = 'object'),
  dictionary text[] not null default array[]::text[]
);

alter table public.family_word_game_rooms enable row level security;
revoke all on public.family_word_game_rooms from public, anon, authenticated;
grant select on public.family_word_game_rooms to authenticated;
create policy family_word_game_rooms_family_select
on public.family_word_game_rooms
for select to authenticated
using (public.is_family_member(family_id));

revoke all on table app_private.family_word_game_catalog from public, anon, authenticated;
revoke all on table app_private.family_word_game_solutions from public, anon, authenticated;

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
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  if not exists (
    select 1 from public.family_members fm
    where fm.family_id = p_family_id and fm.user_id = v_user_id
  ) then raise exception 'Only family members can create a shared game' using errcode = '42501'; end if;

  select * into v_catalog from app_private.family_word_game_catalog c where c.puzzle_id = p_puzzle_id;
  if v_catalog.puzzle_id is null then raise exception 'This family puzzle is unavailable' using errcode = '22023'; end if;

  v_initial_state := jsonb_build_object(
    'answers','{}'::jsonb,
    'words','[]'::jsonb,
    'members',jsonb_build_array(v_user_id::text),
    'turn_order',jsonb_build_array(v_user_id::text),
    'scores',jsonb_build_object(v_user_id::text,0),
    'turn_index',0,
    'turn_number',0,
    'last_letter',coalesce(v_catalog.puzzle->>'start_letter','')
  );

  insert into public.family_word_game_rooms(family_id,created_by,game_type,puzzle_id,puzzle,state,status)
  values (p_family_id,v_user_id,v_catalog.game_type,v_catalog.puzzle_id,v_catalog.puzzle,v_initial_state,'waiting')
  returning id into v_room_id;

  insert into app_private.family_word_game_solutions(room_id,solution,dictionary)
  values (v_room_id,v_catalog.solution,v_catalog.dictionary);
  return v_room_id;
end;
$function$;

create or replace function public.join_family_word_game(p_room_id uuid)
returns public.family_word_game_rooms
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_room public.family_word_game_rooms;
  v_members jsonb;
  v_state jsonb;
  v_status text;
  v_turn_user_id uuid;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  select * into v_room from public.family_word_game_rooms r where r.id = p_room_id for update;
  if v_room.id is null then raise exception 'Game room not found' using errcode = 'P0002'; end if;
  if v_room.status in ('finished','cancelled') then raise exception 'This game has already ended' using errcode = '22023'; end if;
  if not exists (
    select 1 from public.family_members fm
    where fm.family_id = v_room.family_id and fm.user_id = v_user_id
  ) then raise exception 'Only members of this family can join' using errcode = '42501'; end if;

  v_state := v_room.state;
  v_members := coalesce(v_state->'members','[]'::jsonb);
  if not (v_members ? v_user_id::text) then
    if jsonb_array_length(v_members) >= 20 then raise exception 'The family game is full' using errcode = '22023'; end if;
    v_members := v_members || jsonb_build_array(v_user_id::text);
    v_state := jsonb_set(v_state,'{members}',v_members,true);
    v_state := jsonb_set(v_state,'{turn_order}',coalesce(v_state->'turn_order','[]'::jsonb) || jsonb_build_array(v_user_id::text),true);
    v_state := jsonb_set(v_state,array['scores',v_user_id::text],'0'::jsonb,true);
  end if;

  v_status := case when v_room.status = 'waiting' and jsonb_array_length(v_members) >= 2 then 'active' else v_room.status end;
  v_turn_user_id := v_room.current_turn_user_id;
  if v_room.game_type = 'words' and v_status = 'active' and v_turn_user_id is null then v_turn_user_id := v_room.created_by; end if;

  update public.family_word_game_rooms r
  set state = v_state,status = v_status,current_turn_user_id = v_turn_user_id,updated_at = now()
  where r.id = p_room_id
  returning r.* into v_room;
  return v_room;
end;
$function$;

create or replace function public.submit_family_word_game_answer(p_room_id uuid,p_entry_id text,p_answer text)
returns public.family_word_game_rooms
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_room public.family_word_game_rooms;
  v_solution jsonb;
  v_expected text;
  v_answer text;
  v_answers jsonb;
  v_state jsonb;
  v_score integer;
  v_finished boolean;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  select * into v_room from public.family_word_game_rooms r where r.id = p_room_id for update;
  if v_room.id is null or v_room.game_type not in ('crossword','scanword') then raise exception 'Puzzle not found' using errcode = 'P0002'; end if;
  if v_room.status <> 'active' then raise exception 'Wait for another family member to join' using errcode = '22023'; end if;
  if not (coalesce(v_room.state->'members','[]'::jsonb) ? v_user_id::text)
     or not exists (select 1 from public.family_members fm where fm.family_id = v_room.family_id and fm.user_id = v_user_id) then
    raise exception 'Join the family game first' using errcode = '42501';
  end if;

  select s.solution into v_solution from app_private.family_word_game_solutions s where s.room_id = p_room_id;
  v_expected := v_solution->'answers'->>p_entry_id;
  if v_expected is null then raise exception 'This clue does not exist' using errcode = '22023'; end if;
  v_answer := upper(regexp_replace(coalesce(trim(p_answer),''),'[^А-ЯЁ]','','g'));
  if v_answer <> v_expected then raise exception 'Неверный ответ. Попробуйте ещё раз.' using errcode = '22023'; end if;

  v_answers := coalesce(v_room.state->'answers','{}'::jsonb);
  if v_answers ? p_entry_id then raise exception 'This clue has already been solved' using errcode = '22023'; end if;
  v_answers := jsonb_set(v_answers,array[p_entry_id],to_jsonb(v_answer),true);
  v_state := jsonb_set(v_room.state,'{answers}',v_answers,true);
  v_score := coalesce((v_state->'scores'->>v_user_id::text)::integer,0) + char_length(v_answer);
  v_state := jsonb_set(v_state,array['scores',v_user_id::text],to_jsonb(v_score),true);
  v_finished := jsonb_object_length(v_solution->'answers') = jsonb_object_length(v_answers);

  update public.family_word_game_rooms r
  set state = v_state,
      status = case when v_finished then 'finished' else 'active' end,
      finished_at = case when v_finished then now() else null end,
      updated_at = now()
  where r.id = p_room_id
  returning r.* into v_room;
  return v_room;
end;
$function$;

create or replace function public.submit_family_word_chain_word(p_room_id uuid,p_word text)
returns public.family_word_game_rooms
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_room public.family_word_game_rooms;
  v_dictionary text[];
  v_word text;
  v_clean_word text;
  v_last_letter text;
  v_next_letter text;
  v_words jsonb;
  v_state jsonb;
  v_turn_order jsonb;
  v_turn_index integer;
  v_next_index integer;
  v_next_user_id uuid;
  v_turn_number integer;
  v_max_turns integer;
  v_score integer;
  v_finished boolean;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  select * into v_room from public.family_word_game_rooms r where r.id = p_room_id for update;
  if v_room.id is null or v_room.game_type <> 'words' then raise exception 'Word game not found' using errcode = 'P0002'; end if;
  if v_room.status <> 'active' then raise exception 'Wait for another family member to join' using errcode = '22023'; end if;
  if not (coalesce(v_room.state->'members','[]'::jsonb) ? v_user_id::text)
     or not exists (select 1 from public.family_members fm where fm.family_id = v_room.family_id and fm.user_id = v_user_id) then
    raise exception 'Join the family game first' using errcode = '42501';
  end if;
  if v_room.current_turn_user_id is distinct from v_user_id then raise exception 'Сейчас ход другого участника' using errcode = '42501'; end if;

  select s.dictionary into v_dictionary from app_private.family_word_game_solutions s where s.room_id = p_room_id;
  v_word := upper(regexp_replace(coalesce(trim(p_word),''),'[^А-ЯЁ]','','g'));
  if char_length(v_word) < 2 or not exists (select 1 from unnest(v_dictionary) d where upper(d) = v_word) then
    raise exception 'Такого слова нет в словаре игры' using errcode = '22023';
  end if;

  v_last_letter := upper(coalesce(v_room.state->>'last_letter','К'));
  if left(v_word,1) <> v_last_letter then raise exception 'Слово должно начинаться на букву %',v_last_letter using errcode = '22023'; end if;
  v_words := coalesce(v_room.state->'words','[]'::jsonb);
  if exists (select 1 from jsonb_array_elements(v_words) as w(item) where upper(w.item->>'word') = v_word) then
    raise exception 'Это слово уже использовали' using errcode = '22023';
  end if;

  v_clean_word := regexp_replace(v_word,'[ЬЪЫ]+$','','g');
  if v_clean_word = '' then raise exception 'Нельзя продолжить цепочку с этого слова' using errcode = '22023'; end if;
  v_next_letter := right(v_clean_word,1);
  v_state := jsonb_set(v_room.state,'{words}',v_words || jsonb_build_array(jsonb_build_object('word',v_word,'user_id',v_user_id::text)),true);
  v_state := jsonb_set(v_state,'{last_letter}',to_jsonb(v_next_letter),true);
  v_turn_number := coalesce((v_state->>'turn_number')::integer,0) + 1;
  v_state := jsonb_set(v_state,'{turn_number}',to_jsonb(v_turn_number),true);
  v_score := coalesce((v_state->'scores'->>v_user_id::text)::integer,0) + char_length(v_word);
  v_state := jsonb_set(v_state,array['scores',v_user_id::text],to_jsonb(v_score),true);

  v_turn_order := coalesce(v_state->'turn_order',v_state->'members');
  v_turn_index := coalesce((v_state->>'turn_index')::integer,0);
  v_next_index := (v_turn_index + 1) % jsonb_array_length(v_turn_order);
  v_next_user_id := (v_turn_order->>v_next_index)::uuid;
  v_state := jsonb_set(v_state,'{turn_index}',to_jsonb(v_next_index),true);
  v_max_turns := coalesce((v_room.puzzle->>'max_turns')::integer,12);
  v_finished := v_turn_number >= v_max_turns;

  update public.family_word_game_rooms r
  set state = v_state,
      status = case when v_finished then 'finished' else 'active' end,
      current_turn_user_id = case when v_finished then null else v_next_user_id end,
      finished_at = case when v_finished then now() else null end,
      updated_at = now()
  where r.id = p_room_id
  returning r.* into v_room;
  return v_room;
end;
$function$;

revoke all on function public.create_family_word_game(uuid,text) from public,anon;
revoke all on function public.join_family_word_game(uuid) from public,anon;
revoke all on function public.submit_family_word_game_answer(uuid,text,text) from public,anon;
revoke all on function public.submit_family_word_chain_word(uuid,text) from public,anon;
grant execute on function public.create_family_word_game(uuid,text) to authenticated;
grant execute on function public.join_family_word_game(uuid) to authenticated;
grant execute on function public.submit_family_word_game_answer(uuid,text,text) to authenticated;
grant execute on function public.submit_family_word_chain_word(uuid,text) to authenticated;
