-- Rename the main family chat securely. Safe to run more than once.
create or replace function public.rename_family_chat(
  p_chat_id uuid,
  p_new_title text
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_title text := pg_catalog.btrim(coalesce(p_new_title, ''));
  v_family_id uuid;
  v_role text;
begin
  if v_user_id is null then
    raise exception using errcode = '28000', message = 'Authentication required';
  end if;
  if v_title = '' or pg_catalog.char_length(v_title) > 60 then
    raise exception using errcode = '22023', message = 'Chat title must contain 1 to 60 characters';
  end if;
  select c.family_id, fm.role into v_family_id, v_role
  from public.chats as c
  join public.family_members as fm on fm.family_id = c.family_id
  where c.id = p_chat_id and c.kind = 'family' and fm.user_id = v_user_id
  limit 1;
  if v_family_id is null or v_role not in ('owner', 'admin') then
    raise exception using errcode = '42501', message = 'Only family owner or admin can rename the family chat';
  end if;
  update public.chats set title = v_title
  where id = p_chat_id and family_id = v_family_id and kind = 'family';
  return found;
end;
$function$;
revoke all on function public.rename_family_chat(uuid, text) from public, anon;
grant execute on function public.rename_family_chat(uuid, text) to authenticated;
comment on function public.rename_family_chat(uuid, text) is
  'Allows only the owner or an admin of the family to rename its main family chat.';
