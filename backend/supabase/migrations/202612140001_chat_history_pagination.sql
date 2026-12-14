-- Cursor pagination for chat history. Safe to run once; replaces the previous two-argument RPC.
drop function if exists public.list_chat_messages(uuid, integer);
create or replace function public.list_chat_messages(
  p_chat_id uuid, p_limit integer default 100,
  p_before_created_at timestamptz default null, p_before_id uuid default null
)
returns table (id uuid, chat_id uuid, sender_id uuid, sender_name text, ciphertext text, message_type text, created_at timestamptz)
language plpgsql security definer set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_lim integer := greatest(1, least(coalesce(p_limit, 100), 200));
begin
  if v_user_id is null then raise exception using errcode = '28000', message = 'Authentication required'; end if;
  if not public.is_chat_member(p_chat_id) then raise exception using errcode = '42501', message = 'Not a member of this chat'; end if;
  if (p_before_created_at is null) <> (p_before_id is null) then
    raise exception using errcode = '22023', message = 'Both pagination cursor fields are required';
  end if;
  return query
  select page.id, page.chat_id, page.sender_id, page.sender_name, page.ciphertext, page.message_type, page.created_at
  from (
    select m.id, m.chat_id, m.sender_id, coalesce(fm.display_name, 'Участник') as sender_name,
      m.ciphertext, m.message_type, m.created_at
    from public.messages as m
    join public.chats as c on c.id = m.chat_id
    left join public.family_members as fm on fm.family_id = c.family_id and fm.user_id = m.sender_id
    where m.chat_id = p_chat_id and m.deleted_at is null
      and (p_before_created_at is null or (m.created_at, m.id) < (p_before_created_at, p_before_id))
    order by m.created_at desc, m.id desc limit v_lim
  ) as page
  order by page.created_at asc, page.id asc;
end;
$function$;
revoke all on function public.list_chat_messages(uuid, integer, timestamptz, uuid) from public, anon;
grant execute on function public.list_chat_messages(uuid, integer, timestamptz, uuid) to authenticated;
