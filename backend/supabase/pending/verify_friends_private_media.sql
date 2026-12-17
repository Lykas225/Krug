-- READ-ONLY VERIFICATION — run after applying the friends/private-media
-- migration and the internal push-helper ACL hardening script.
-- This script performs catalog/privilege assertions only; it changes no data
-- and creates no database objects.

do $verify$
declare
  fn regprocedure;
  fn_name text;
begin
  -- New tables must exist, keep RLS enabled, and remain inaccessible via direct
  -- Data API table grants. Access is provided only through guarded RPC functions.
  if to_regclass('public.friend_requests') is null then
    raise exception 'Missing public.friend_requests';
  end if;
  if to_regclass('public.gallery_photo_shares') is null then
    raise exception 'Missing public.gallery_photo_shares';
  end if;
  if not (select relrowsecurity from pg_class where oid = 'public.friend_requests'::regclass) then
    raise exception 'RLS is not enabled on friend_requests';
  end if;
  if not (select relrowsecurity from pg_class where oid = 'public.gallery_photo_shares'::regclass) then
    raise exception 'RLS is not enabled on gallery_photo_shares';
  end if;
  if has_table_privilege('anon', 'public.friend_requests', 'SELECT')
     or has_table_privilege('authenticated', 'public.friend_requests', 'SELECT')
     or has_table_privilege('anon', 'public.gallery_photo_shares', 'SELECT')
     or has_table_privilege('authenticated', 'public.gallery_photo_shares', 'SELECT') then
    raise exception 'Private relationship/share tables expose direct SELECT privileges';
  end if;

  -- Existing chats keep the family scope by default; the cross-family helper
  -- may explicitly assign chat scope to new friend conversations.
  if not exists (
    select 1 from information_schema.columns
    where table_schema = 'public' and table_name = 'chats'
      and column_name = 'encryption_scope'
  ) then
    raise exception 'Missing chats.encryption_scope';
  end if;
  if not exists (
    select 1 from information_schema.columns
    where table_schema = 'public' and table_name = 'chats'
      and column_name = 'encryption_scope'
      and column_default like '%family%'
  ) then
    raise exception 'Existing/new chat key scope does not default to family';
  end if;

  -- Client-facing RPCs must be available to signed-in users but not anonymous.
  foreach fn_name in array array[
    'public.request_friend_by_email(text)',
    'public.respond_friend_request(uuid,boolean)',
    'public.remove_friend(uuid)',
    'public.list_my_friend_requests()',
    'public.list_my_friends()',
    'public.get_or_create_direct_chat(uuid)',
    'public.list_my_chats_with_preview_v2()',
    'public.list_chat_messages_v2(uuid,integer,timestamp with time zone,uuid)',
    'public.list_my_active_calls()',
    'public.share_gallery_photo_with_friend(uuid,uuid)',
    'public.revoke_gallery_photo_share(uuid,uuid)',
    'public.list_gallery_photo_shares(uuid)'
  ]
  loop
    fn := to_regprocedure(fn_name);
    if fn is null then
      raise exception 'Missing RPC function: %', fn_name;
    end if;
    if has_function_privilege('anon', fn, 'EXECUTE') then
      raise exception 'Anonymous EXECUTE is enabled for %', fn_name;
    end if;
    if not has_function_privilege('authenticated', fn, 'EXECUTE') then
      raise exception 'Authenticated EXECUTE is missing for %', fn_name;
    end if;
  end loop;

  -- are_friends is an internal authorization helper, not a public RPC.
  fn := to_regprocedure('public.are_friends(uuid,uuid)');
  if fn is null then raise exception 'Missing are_friends helper'; end if;
  if has_function_privilege('anon', fn, 'EXECUTE')
     or has_function_privilege('authenticated', fn, 'EXECUTE') then
    raise exception 'are_friends must not be directly callable by client roles';
  end if;

  -- The Storage policy may call the private helper, but the schema itself must
  -- not be exposed to anonymous users.
  fn := to_regprocedure('app_private.can_read_shared_gallery_object(text)');
  if fn is null then raise exception 'Missing private gallery access helper'; end if;
  if has_schema_privilege('anon', 'app_private', 'USAGE') then
    raise exception 'app_private schema is exposed to anon';
  end if;
  if has_function_privilege('anon', fn, 'EXECUTE')
     or not has_function_privilege('authenticated', fn, 'EXECUTE') then
    raise exception 'Private gallery helper EXECUTE grants are incorrect';
  end if;

  if not exists (
    select 1 from pg_policies
    where schemaname = 'storage'
      and tablename = 'objects'
      and policyname = 'friends can read explicitly shared gallery photos'
      and cmd = 'SELECT'
  ) then
    raise exception 'Missing exact-photo Storage SELECT policy';
  end if;
  if not exists (
    select 1 from pg_policies
    where schemaname = 'public'
      and tablename = 'gallery_photos'
      and policyname = 'friends can view photos shared with them'
      and cmd = 'SELECT'
  ) then
    raise exception 'Missing shared-photo metadata SELECT policy';
  end if;

  -- Removing a friend must also stop active calls before chat membership is revoked.
  if position(
    'update public.call_sessions' in pg_get_functiondef('public.remove_friend(uuid)'::regprocedure)
  ) = 0 then
    raise exception 'remove_friend does not close active call sessions';
  end if;

  -- Internal trigger/event-trigger functions must no longer be client RPCs.
  foreach fn_name in array array[
    'public.push_dispatch(jsonb)',
    'public.push_on_message()',
    'public.push_on_call()',
    'public.rls_auto_enable()'
  ]
  loop
    fn := to_regprocedure(fn_name);
    if fn is null then raise exception 'Missing internal function: %', fn_name; end if;
    if has_function_privilege('anon', fn, 'EXECUTE')
       or has_function_privilege('authenticated', fn, 'EXECUTE') then
      raise exception 'Internal helper remains executable by a client role: %', fn_name;
    end if;
  end loop;
end
$verify$;

select 'friends/private-media privilege checks passed' as verification_result;
