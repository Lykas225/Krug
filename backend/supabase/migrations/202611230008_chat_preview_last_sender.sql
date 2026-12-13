-- NEXO Family v1.0.4: в список чатов добавляем автора последнего сообщения,
-- чтобы приложение не показывало уведомление о собственных сообщениях.
-- Выполните в Supabase SQL Editor.
drop function if exists public.list_my_chats_with_preview();

create or replace function public.list_my_chats_with_preview()
returns table (
  id uuid,
  title text,
  kind text,
  last_message text,
  last_message_at timestamptz,
  last_sender_id uuid
)
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
begin
  if v_user_id is null then
    raise exception using errcode = '28000', message = 'Authentication required';
  end if;

  return query
  select
    c.id,
    case
      when c.kind = 'direct' then coalesce(
        (
          select fm.display_name
          from public.chat_members as cm_other
          join public.family_members as fm
            on fm.family_id = c.family_id and fm.user_id = cm_other.user_id
          where cm_other.chat_id = c.id
            and cm_other.user_id <> v_user_id
          limit 1
        ),
        c.title
      )
      else c.title
    end as title,
    c.kind,
    coalesce(
      (
        select
          case m.message_type
            when 'photo' then '📷 Фото'
            when 'voice' then '🎤 Голосовое сообщение'
            when 'file' then '📎 Файл'
            else m.ciphertext
          end
        from public.messages as m
        where m.chat_id = c.id and m.deleted_at is null
        order by m.created_at desc
        limit 1
      ),
      ''
    ) as last_message,
    coalesce(
      (
        select m.created_at
        from public.messages as m
        where m.chat_id = c.id and m.deleted_at is null
        order by m.created_at desc
        limit 1
      ),
      c.created_at
    ) as last_message_at,
    (
      select m.sender_id
      from public.messages as m
      where m.chat_id = c.id and m.deleted_at is null
      order by m.created_at desc
      limit 1
    ) as last_sender_id
  from public.chats as c
  join public.chat_members as cm on cm.chat_id = c.id and cm.user_id = v_user_id
  order by (c.kind = 'family') desc, last_message_at desc;
end;
$function$;

revoke all on function public.list_my_chats_with_preview() from public, anon;
grant execute on function public.list_my_chats_with_preview() to authenticated;
