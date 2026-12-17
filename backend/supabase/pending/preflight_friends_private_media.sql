-- READ-ONLY PREFLIGHT — safe to execute against the current project before
-- applying friends_private_media.sql. This block only inspects catalog metadata.

do $preflight$
declare
  missing_columns text;
  required_relation text;
  required_function text;
begin
  foreach required_relation in array array[
    'public.families',
    'public.family_members',
    'public.chats',
    'public.chat_members',
    'public.messages',
    'public.call_sessions',
    'public.gallery_photos'
  ]
  loop
    if to_regclass(required_relation) is null then
      raise exception 'Required relation is missing: %', required_relation;
    end if;
  end loop;

  select string_agg(required.column_name, ', ' order by required.column_name)
    into missing_columns
  from (values
    ('families','id'),
    ('family_members','family_id'),
    ('family_members','user_id'),
    ('family_members','display_name'),
    ('family_members','joined_at'),
    ('chats','id'),
    ('chats','family_id'),
    ('chats','title'),
    ('chats','kind'),
    ('chats','created_at'),
    ('chat_members','chat_id'),
    ('chat_members','user_id'),
    ('messages','id'),
    ('messages','chat_id'),
    ('messages','sender_id'),
    ('messages','ciphertext'),
    ('messages','message_type'),
    ('messages','created_at'),
    ('messages','deleted_at'),
    ('call_sessions','id'),
    ('call_sessions','chat_id'),
    ('call_sessions','family_id'),
    ('call_sessions','started_by'),
    ('call_sessions','status'),
    ('call_sessions','ended_at'),
    ('call_sessions','starter_name'),
    ('call_sessions','call_type'),
    ('call_sessions','room_code'),
    ('call_sessions','created_at'),
    ('gallery_photos','id'),
    ('gallery_photos','family_id'),
    ('gallery_photos','storage_path'),
    ('gallery_photos','album_name'),
    ('gallery_photos','caption'),
    ('gallery_photos','created_at')
  ) as required(table_name,column_name)
  where not exists (
    select 1 from information_schema.columns c
    where c.table_schema = 'public'
      and c.table_name = required.table_name
      and c.column_name = required.column_name
  );

  if missing_columns is not null then
    raise exception 'Required columns are missing: %', missing_columns;
  end if;

  foreach required_function in array array[
    'public.is_chat_member(uuid)',
    'public.is_family_member(uuid)',
    'public.get_or_create_direct_chat(uuid)',
    'public.list_chat_messages(uuid,integer,timestamp with time zone,uuid)'
  ]
  loop
    if to_regprocedure(required_function) is null then
      raise exception 'Required function is missing: %', required_function;
    end if;
  end loop;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.chat_members'::regclass
      and contype = 'p'
      and pg_get_constraintdef(oid) like 'PRIMARY KEY (chat_id, user_id)%'
  ) then
    raise exception 'chat_members primary key (chat_id,user_id) is missing';
  end if;

  if not exists (
    select 1 from storage.buckets
    where id = 'family-gallery' and public = false
  ) then
    raise exception 'family-gallery bucket is missing or is not private';
  end if;

  if not exists (
    select 1 from pg_policies
    where schemaname = 'storage'
      and tablename = 'objects'
      and policyname = 'family members can read gallery photos'
      and cmd = 'SELECT'
  ) then
    raise exception 'Existing family gallery Storage policy is missing';
  end if;

  if not exists (
    select 1 from pg_policies
    where schemaname = 'public'
      and tablename = 'gallery_photos'
      and policyname = 'family members manage gallery'
      and cmd = 'ALL'
  ) then
    raise exception 'Existing family gallery metadata policy is missing';
  end if;
end
$preflight$;

select 'friends/private-media preflight passed' as preflight_result;
