-- DRAFT ONLY — not applied to the connected Supabase project.
-- Create a formal migration with `supabase migration new friends_private_media`
-- after reviewing this script in a local/free development environment.
--
-- Adds:
--   * exact-email friend requests and accepted friend relationships
--   * cross-family 1:1 chats, with a per-chat encryption scope for new chats
--   * friend-aware chat/message labels and active-call discovery
--   * per-photo sharing from the private family-gallery bucket
--
-- Applying this schema draft does not delete or rewrite existing rows.
-- Runtime friend removal revokes share grants, ends active cross-family calls,
-- and removes both memberships from that cross-family direct chat.

create table if not exists public.friend_requests (
  id uuid primary key default gen_random_uuid(),
  requester_id uuid not null references auth.users(id) on delete cascade,
  addressee_id uuid not null references auth.users(id) on delete cascade,
  status text not null default 'pending'
    check (status in ('pending', 'accepted', 'rejected', 'removed')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint friend_requests_not_self check (requester_id <> addressee_id),
  constraint friend_requests_pair_unique unique (requester_id, addressee_id)
);

create index if not exists friend_requests_addressee_status_idx
  on public.friend_requests(addressee_id, status, created_at desc);
create index if not exists friend_requests_requester_status_idx
  on public.friend_requests(requester_id, status, created_at desc);

alter table public.friend_requests enable row level security;
revoke all on table public.friend_requests from anon, authenticated;

create or replace function public.are_friends(target_a uuid, target_b uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
  select exists (
    select 1
    from public.friend_requests as fr
    where fr.status = 'accepted'
      and (
        (fr.requester_id = target_a and fr.addressee_id = target_b)
        or
        (fr.requester_id = target_b and fr.addressee_id = target_a)
      )
  );
$function$;

create or replace function public.request_friend_by_email(p_email text)
returns void
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_me uuid := auth.uid();
  v_target uuid;
begin
  if v_me is null then
    raise exception using errcode = '28000', message = 'Authentication required';
  end if;

  if pg_catalog.length(pg_catalog.btrim(coalesce(p_email, ''))) not between 3 and 254 then
    raise exception using errcode = '22023', message = 'Enter a valid email address';
  end if;

  -- Exact email lookup only. The RPC intentionally returns the same result
  -- when no account matches, so it cannot be used as an email directory.
  select u.id into v_target
  from auth.users as u
  where pg_catalog.lower(u.email) = pg_catalog.lower(pg_catalog.btrim(p_email))
    and u.id <> v_me
  limit 1;

  if v_target is null then
    return;
  end if;

  -- Serialize reciprocal requests for the same unordered user pair.
  perform pg_catalog.pg_advisory_xact_lock(
    pg_catalog.hashtextextended(
      least(v_me::text, v_target::text)
      || ':' ||
      greatest(v_me::text, v_target::text),
      0
    )
  );

  if public.are_friends(v_me, v_target) then
    return;
  end if;

  -- A pending request in the opposite direction means both users have asked
  -- to connect, so accept that request rather than creating a duplicate pair.
  update public.friend_requests
     set status = 'accepted', updated_at = pg_catalog.now()
   where requester_id = v_target
     and addressee_id = v_me
     and status = 'pending';

  if found then
    return;
  end if;

  insert into public.friend_requests(requester_id, addressee_id, status)
  values (v_me, v_target, 'pending')
  on conflict (requester_id, addressee_id) do update
    set status = 'pending', created_at = pg_catalog.now(), updated_at = pg_catalog.now()
    where public.friend_requests.status in ('rejected', 'removed');
end;
$function$;

create or replace function public.respond_friend_request(
  p_request_id uuid,
  p_accept boolean
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
begin
  if auth.uid() is null then
    raise exception using errcode = '28000', message = 'Authentication required';
  end if;

  update public.friend_requests
     set status = case when p_accept then 'accepted' else 'rejected' end,
         updated_at = pg_catalog.now()
   where id = p_request_id
     and addressee_id = auth.uid()
     and status = 'pending';

  return found;
end;
$function$;

create or replace function public.remove_friend(p_friend_user_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_removed boolean := false;
begin
  if auth.uid() is null then
    raise exception using errcode = '28000', message = 'Authentication required';
  end if;
  if p_friend_user_id is null or p_friend_user_id = auth.uid() then
    raise exception using errcode = '22023', message = 'Invalid friend';
  end if;

  update public.friend_requests
     set status = 'removed', updated_at = pg_catalog.now()
   where status in ('accepted', 'pending')
     and (
       (requester_id = auth.uid() and addressee_id = p_friend_user_id)
       or
       (requester_id = p_friend_user_id and addressee_id = auth.uid())
     );
  v_removed := found;

  -- Revoke photo grants in both directions immediately.
  update public.gallery_photo_shares
     set revoked_at = pg_catalog.now()
   where revoked_at is null
     and (
       (shared_by_user_id = auth.uid() and shared_with_user_id = p_friend_user_id)
       or
       (shared_by_user_id = p_friend_user_id and shared_with_user_id = auth.uid())
     );

  -- End any active calls before removing both participants from the chat.
  -- Otherwise the call session would remain active but become unreachable.
  update public.call_sessions as cs
     set status = 'ended',
         ended_at = pg_catalog.now()
   where cs.status = 'active'
     and cs.chat_id in (
       select c.id
       from public.chats as c
       join public.chat_members as cm1
         on cm1.chat_id = c.id and cm1.user_id = auth.uid()
       join public.chat_members as cm2
         on cm2.chat_id = c.id and cm2.user_id = p_friend_user_id
       where c.kind = 'direct'
         and c.encryption_scope = 'chat'
     );

  -- Close cross-family direct chats created by the friend feature.
  -- Existing same-family direct chats and the shared family chat remain untouched.
  delete from public.chat_members as cm
  using public.chats as c
  where cm.chat_id = c.id
    and c.kind = 'direct'
    and c.encryption_scope = 'chat'
    and cm.user_id in (auth.uid(), p_friend_user_id)
    and exists (
      select 1 from public.chat_members as other_member
      where other_member.chat_id = c.id
        and other_member.user_id in (auth.uid(), p_friend_user_id)
        and other_member.user_id <> cm.user_id
    );

  return v_removed;
end;
$function$;

create or replace function public.list_my_friend_requests()
returns table (
  id uuid,
  peer_user_id uuid,
  peer_name text,
  direction text,
  created_at timestamptz
)
language sql
stable
security definer
set search_path = ''
as $function$
  select
    fr.id,
    case when fr.requester_id = auth.uid() then fr.addressee_id else fr.requester_id end,
    coalesce(
      (
        select fm.display_name
        from public.family_members as fm
        where fm.user_id = case when fr.requester_id = auth.uid() then fr.addressee_id else fr.requester_id end
        order by fm.joined_at asc
        limit 1
      ),
      nullif(pg_catalog.split_part(u.email, '@', 1), ''),
      'Пользователь'
    ),
    case when fr.requester_id = auth.uid() then 'outgoing' else 'incoming' end,
    fr.created_at
  from public.friend_requests as fr
  join auth.users as u
    on u.id = case when fr.requester_id = auth.uid() then fr.addressee_id else fr.requester_id end
  where auth.uid() in (fr.requester_id, fr.addressee_id)
    and fr.status = 'pending'
  order by fr.created_at desc;
$function$;

create or replace function public.list_my_friends()
returns table (
  friend_user_id uuid,
  display_name text
)
language sql
stable
security definer
set search_path = ''
as $function$
  with friend_ids as (
    select fr.addressee_id as user_id
    from public.friend_requests as fr
    where fr.requester_id = auth.uid() and fr.status = 'accepted'
    union
    select fr.requester_id as user_id
    from public.friend_requests as fr
    where fr.addressee_id = auth.uid() and fr.status = 'accepted'
  )
  select
    f.user_id,
    coalesce(
      (
        select fm.display_name
        from public.family_members as fm
        where fm.user_id = f.user_id
        order by fm.joined_at asc
        limit 1
      ),
      nullif(pg_catalog.split_part(u.email, '@', 1), ''),
      'Друг'
    )
  from friend_ids as f
  join auth.users as u on u.id = f.user_id
  order by 2;
$function$;

revoke all on function public.are_friends(uuid, uuid) from public, anon, authenticated;
revoke all on function public.request_friend_by_email(text) from public, anon;
revoke all on function public.respond_friend_request(uuid, boolean) from public, anon;
revoke all on function public.remove_friend(uuid) from public, anon;
revoke all on function public.list_my_friend_requests() from public, anon;
revoke all on function public.list_my_friends() from public, anon;
-- are_friends is an internal authorization helper; it is not exposed as a client RPC.
grant execute on function public.request_friend_by_email(text) to authenticated;
grant execute on function public.respond_friend_request(uuid, boolean) to authenticated;
grant execute on function public.remove_friend(uuid) to authenticated;
grant execute on function public.list_my_friend_requests() to authenticated;
grant execute on function public.list_my_friends() to authenticated;

-- New direct chats use the chat UUID as an encryption scope. Existing chats
-- stay on the family key, so all already stored messages remain readable.
alter table public.chats
  add column if not exists encryption_scope text not null default 'family'
  check (encryption_scope in ('family', 'chat'));

create or replace function public.get_or_create_direct_chat(p_other_user_id uuid)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_family_id uuid;
  v_other_family_id uuid;
  v_chat_id uuid;
  v_title text;
begin
  if v_user_id is null then
    raise exception using errcode = '28000', message = 'Authentication required';
  end if;
  if p_other_user_id is null or p_other_user_id = v_user_id then
    raise exception using errcode = '22023', message = 'Invalid recipient';
  end if;

  select fm.family_id into v_family_id
  from public.family_members as fm
  where fm.user_id = v_user_id
  order by fm.joined_at asc
  limit 1;

  select fm.family_id into v_other_family_id
  from public.family_members as fm
  where fm.user_id = p_other_user_id
  order by fm.joined_at asc
  limit 1;

  if v_family_id is null or v_other_family_id is null then
    raise exception using errcode = '42501', message = 'Both users must have a family account';
  end if;

  if v_family_id <> v_other_family_id
     and not public.are_friends(v_user_id, p_other_user_id) then
    raise exception using errcode = '42501', message = 'Users must be family members or accepted friends';
  end if;

  perform pg_catalog.pg_advisory_xact_lock(
    pg_catalog.hashtextextended(
      least(v_user_id::text, p_other_user_id::text)
      || ':' ||
      greatest(v_user_id::text, p_other_user_id::text),
      0
    )
  );

  select c.id into v_chat_id
  from public.chats as c
  join public.chat_members as cm1
    on cm1.chat_id = c.id and cm1.user_id = v_user_id
  join public.chat_members as cm2
    on cm2.chat_id = c.id and cm2.user_id = p_other_user_id
  where c.kind = 'direct'
  order by c.created_at asc
  limit 1;

  if v_chat_id is not null then
    return v_chat_id;
  end if;

  select coalesce(
    (
      select fm.display_name
      from public.family_members as fm
      where fm.user_id = p_other_user_id
      order by fm.joined_at asc
      limit 1
    ),
    nullif(pg_catalog.split_part(u.email, '@', 1), ''),
    'Личный чат'
  ) into v_title
  from auth.users as u
  where u.id = p_other_user_id;

  insert into public.chats(family_id, title, kind, encryption_scope)
  values (
    v_family_id,
    coalesce(v_title, 'Личный чат'),
    'direct',
    case when v_family_id <> v_other_family_id then 'chat' else 'family' end
  )
  returning id into v_chat_id;

  insert into public.chat_members(chat_id, user_id)
  values (v_chat_id, v_user_id), (v_chat_id, p_other_user_id)
  on conflict do nothing;

  return v_chat_id;
end;
$function$;

revoke all on function public.get_or_create_direct_chat(uuid) from public, anon;
grant execute on function public.get_or_create_direct_chat(uuid) to authenticated;

create or replace function public.list_my_chats_with_preview_v2()
returns table (
  id uuid,
  title text,
  kind text,
  last_message text,
  last_message_at timestamptz,
  last_sender_id uuid,
  encryption_scope text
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
    case when c.kind = 'direct' then coalesce(
      (
        select coalesce(
          (
            select fm.display_name
            from public.family_members as fm
            where fm.user_id = cm_other.user_id
            order by fm.joined_at asc
            limit 1
          ),
          nullif(pg_catalog.split_part(u.email, '@', 1), '')
        )
        from public.chat_members as cm_other
        left join auth.users as u on u.id = cm_other.user_id
        where cm_other.chat_id = c.id and cm_other.user_id <> v_user_id
        limit 1
      ),
      c.title
    ) else c.title end as title,
    c.kind,
    coalesce((
      select case m.message_type
        when 'photo' then '📷 Фото'
        when 'voice' then '🎤 Голосовое сообщение'
        when 'file' then '📎 Файл'
        else m.ciphertext
      end
      from public.messages as m
      where m.chat_id = c.id and m.deleted_at is null
      order by m.created_at desc, m.id desc
      limit 1
    ), '') as last_message,
    coalesce((
      select m.created_at
      from public.messages as m
      where m.chat_id = c.id and m.deleted_at is null
      order by m.created_at desc, m.id desc
      limit 1
    ), c.created_at) as last_message_at,
    (
      select m.sender_id
      from public.messages as m
      where m.chat_id = c.id and m.deleted_at is null
      order by m.created_at desc, m.id desc
      limit 1
    ) as last_sender_id,
    c.encryption_scope
  from public.chats as c
  join public.chat_members as cm on cm.chat_id = c.id and cm.user_id = v_user_id
  order by (c.kind = 'family') desc, last_message_at desc;
end;
$function$;

create or replace function public.list_chat_messages_v2(
  p_chat_id uuid,
  p_limit integer default 100,
  p_before_created_at timestamptz default null,
  p_before_id uuid default null
)
returns table (
  id uuid,
  chat_id uuid,
  sender_id uuid,
  sender_name text,
  ciphertext text,
  message_type text,
  created_at timestamptz
)
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_lim integer := greatest(1, least(coalesce(p_limit, 100), 200));
begin
  if v_user_id is null then
    raise exception using errcode = '28000', message = 'Authentication required';
  end if;
  if not public.is_chat_member(p_chat_id) then
    raise exception using errcode = '42501', message = 'Not a member of this chat';
  end if;
  if (p_before_created_at is null) <> (p_before_id is null) then
    raise exception using errcode = '22023', message = 'Both pagination cursor fields are required';
  end if;

  return query
  select page.id, page.chat_id, page.sender_id, page.sender_name,
         page.ciphertext, page.message_type, page.created_at
  from (
    select m.id, m.chat_id, m.sender_id,
      coalesce(sender.display_name, nullif(pg_catalog.split_part(u.email, '@', 1), ''), 'Участник') as sender_name,
      m.ciphertext, m.message_type, m.created_at
    from public.messages as m
    left join lateral (
      select fm.display_name
      from public.family_members as fm
      where fm.user_id = m.sender_id
      order by fm.joined_at asc
      limit 1
    ) as sender on true
    left join auth.users as u on u.id = m.sender_id
    where m.chat_id = p_chat_id and m.deleted_at is null
      and (p_before_created_at is null or (m.created_at, m.id) < (p_before_created_at, p_before_id))
    order by m.created_at desc, m.id desc
    limit v_lim
  ) as page
  order by page.created_at asc, page.id asc;
end;
$function$;

create or replace function public.list_my_active_calls()
returns table (
  id uuid,
  chat_id uuid,
  starter_name text,
  call_type text,
  room_code text,
  started_by uuid,
  created_at timestamptz
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
begin
  if auth.uid() is null then
    raise exception using errcode = '28000', message = 'Authentication required';
  end if;

  return query
  select cs.id, cs.chat_id, cs.starter_name, cs.call_type,
         cs.room_code, cs.started_by, cs.created_at
  from public.call_sessions as cs
  join public.chat_members as cm on cm.chat_id = cs.chat_id and cm.user_id = auth.uid()
  where cs.status = 'active'
  order by cs.created_at desc
  limit 20;
end;
$function$;

revoke all on function public.list_my_chats_with_preview_v2() from public, anon;
revoke all on function public.list_chat_messages_v2(uuid, integer, timestamptz, uuid) from public, anon;
revoke all on function public.list_my_active_calls() from public, anon;
grant execute on function public.list_my_chats_with_preview_v2() to authenticated;
grant execute on function public.list_chat_messages_v2(uuid, integer, timestamptz, uuid) to authenticated;
grant execute on function public.list_my_active_calls() to authenticated;

-- Per-photo explicit grants. The family-gallery bucket remains private.
create table if not exists public.gallery_photo_shares (
  photo_id uuid not null references public.gallery_photos(id) on delete cascade,
  shared_with_user_id uuid not null references auth.users(id) on delete cascade,
  shared_by_user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  revoked_at timestamptz,
  primary key (photo_id, shared_with_user_id),
  check (shared_with_user_id <> shared_by_user_id)
);

create index if not exists gallery_photo_shares_recipient_idx
  on public.gallery_photo_shares(shared_with_user_id, photo_id)
  where revoked_at is null;

alter table public.gallery_photo_shares enable row level security;
revoke all on table public.gallery_photo_shares from anon, authenticated;

-- Keep this helper outside Supabase's exposed API schemas (normally public
-- and graphql_public). Do not add app_private to the project's exposed schemas.
-- RLS policies can call it, but PostgREST must not publish it as an RPC.
create schema if not exists app_private;
revoke all on schema app_private from public, anon, authenticated;
grant usage on schema app_private to authenticated;

create or replace function app_private.can_read_shared_gallery_object(target_path text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
  select exists (
    select 1
    from public.gallery_photo_shares as s
    join public.gallery_photos as p on p.id = s.photo_id
    where p.storage_path = target_path
      and s.shared_with_user_id = auth.uid()
      and s.revoked_at is null
      and public.are_friends(s.shared_by_user_id, s.shared_with_user_id)
  );
$function$;

create or replace function public.share_gallery_photo_with_friend(
  p_photo_id uuid,
  p_friend_user_id uuid
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_shared_by uuid := auth.uid();
begin
  if v_shared_by is null then
    raise exception using errcode = '28000', message = 'Authentication required';
  end if;
  if p_friend_user_id is null or p_friend_user_id = v_shared_by then
    raise exception using errcode = '22023', message = 'Invalid friend';
  end if;
  if not exists (
    select 1 from public.gallery_photos as p
    where p.id = p_photo_id and public.is_family_member(p.family_id)
  ) then
    raise exception using errcode = '42501', message = 'Photo is not available in your family gallery';
  end if;
  if not public.are_friends(v_shared_by, p_friend_user_id) then
    raise exception using errcode = '42501', message = 'Only accepted friends can receive a photo';
  end if;

  insert into public.gallery_photo_shares(photo_id, shared_with_user_id, shared_by_user_id, revoked_at)
  values (p_photo_id, p_friend_user_id, v_shared_by, null)
  on conflict (photo_id, shared_with_user_id) do update
    set shared_by_user_id = excluded.shared_by_user_id,
        created_at = pg_catalog.now(),
        revoked_at = null;

  return true;
end;
$function$;

create or replace function public.revoke_gallery_photo_share(
  p_photo_id uuid,
  p_friend_user_id uuid
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
begin
  if auth.uid() is null then
    raise exception using errcode = '28000', message = 'Authentication required';
  end if;
  if not exists (
    select 1 from public.gallery_photos as p
    where p.id = p_photo_id and public.is_family_member(p.family_id)
  ) then
    raise exception using errcode = '42501', message = 'Photo is not available in your family gallery';
  end if;

  update public.gallery_photo_shares
     set revoked_at = pg_catalog.now()
   where photo_id = p_photo_id
     and shared_with_user_id = p_friend_user_id
     and revoked_at is null;

  return found;
end;
$function$;

create or replace function public.list_gallery_photo_shares(p_photo_id uuid)
returns table (
  shared_with_user_id uuid,
  display_name text,
  revoked_at timestamptz
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
begin
  if auth.uid() is null then
    raise exception using errcode = '28000', message = 'Authentication required';
  end if;
  if not exists (
    select 1 from public.gallery_photos as p
    where p.id = p_photo_id and public.is_family_member(p.family_id)
  ) then
    raise exception using errcode = '42501', message = 'Photo is not available in your family gallery';
  end if;

  return query
  select s.shared_with_user_id,
    coalesce(
      (
        select fm.display_name from public.family_members as fm
        where fm.user_id = s.shared_with_user_id
        order by fm.joined_at asc limit 1
      ),
      nullif(pg_catalog.split_part(u.email, '@', 1), ''),
      'Друг'
    ),
    s.revoked_at
  from public.gallery_photo_shares as s
  join auth.users as u on u.id = s.shared_with_user_id
  where s.photo_id = p_photo_id
  order by s.created_at desc;
end;
$function$;

drop policy if exists "friends can read explicitly shared gallery photos" on storage.objects;
create policy "friends can read explicitly shared gallery photos"
on storage.objects for select
to authenticated
using (
  bucket_id = 'family-gallery'
  and app_private.can_read_shared_gallery_object(name)
);

drop policy if exists "friends can view photos shared with them" on public.gallery_photos;
create policy "friends can view photos shared with them"
on public.gallery_photos for select
to authenticated
using (app_private.can_read_shared_gallery_object(storage_path));

drop policy if exists "family members can read photo share state" on public.gallery_photo_shares;
create policy "family members can read photo share state"
on public.gallery_photo_shares for select
to authenticated
using (
  exists (
    select 1 from public.gallery_photos as p
    where p.id = gallery_photo_shares.photo_id
      and public.is_family_member(p.family_id)
  )
);

revoke all on function app_private.can_read_shared_gallery_object(text) from public, anon, authenticated;
revoke all on function public.share_gallery_photo_with_friend(uuid, uuid) from public, anon;
revoke all on function public.revoke_gallery_photo_share(uuid, uuid) from public, anon;
revoke all on function public.list_gallery_photo_shares(uuid) from public, anon;
grant execute on function app_private.can_read_shared_gallery_object(text) to authenticated;
grant execute on function public.share_gallery_photo_with_friend(uuid, uuid) to authenticated;
grant execute on function public.revoke_gallery_photo_share(uuid, uuid) to authenticated;
grant execute on function public.list_gallery_photo_shares(uuid) to authenticated;
