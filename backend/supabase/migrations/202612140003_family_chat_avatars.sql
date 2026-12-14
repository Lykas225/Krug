-- NEXO Family: private family-chat avatars.
-- Safe to run more than once.

alter table public.chats
  add column if not exists avatar_path text;

create or replace function public.set_family_chat_avatar(
  p_chat_id uuid,
  p_avatar_path text
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_role text;
begin
  if v_user_id is null then
    raise exception using errcode = '28000', message = 'Authentication required';
  end if;

  if p_avatar_path is not null then
    if length(p_avatar_path) > 500
       or p_avatar_path not like p_chat_id::text || '/%'
       or p_avatar_path like '%..%'
       or not exists (
         select 1
         from storage.objects as so
         where so.bucket_id = 'chat-media'
           and so.name = p_avatar_path
       ) then
      raise exception using errcode = '22023', message = 'Invalid chat avatar path';
    end if;
  end if;

  select fm.role
    into v_role
  from public.chats as c
  join public.family_members as fm
    on fm.family_id = c.family_id
   and fm.user_id = v_user_id
  where c.id = p_chat_id
    and c.kind = 'family'
  limit 1;

  if v_role not in ('owner', 'admin') or v_role is null then
    raise exception using errcode = '42501', message = 'Only family owners and admins can change the chat avatar';
  end if;

  update public.chats
     set avatar_path = p_avatar_path
   where id = p_chat_id
     and kind = 'family';

  return found;
end;
$function$;

revoke all on function public.set_family_chat_avatar(uuid, text) from public;
revoke all on function public.set_family_chat_avatar(uuid, text) from anon;
grant execute on function public.set_family_chat_avatar(uuid, text) to authenticated;

create or replace function public.list_my_chat_avatars()
returns table (
  chat_id uuid,
  avatar_path text
)
language sql
security definer
set search_path = ''
as $function$
  select c.id, c.avatar_path
  from public.chats as c
  join public.chat_members as cm
    on cm.chat_id = c.id
   and cm.user_id = auth.uid()
  where c.kind = 'family'
    and c.avatar_path is not null;
$function$;

revoke all on function public.list_my_chat_avatars() from public;
revoke all on function public.list_my_chat_avatars() from anon;
grant execute on function public.list_my_chat_avatars() to authenticated;
