-- Personal chat bubble colors sync across a user's devices.
-- Each user's choice remains private; it is not shared with other chat members.
create table if not exists public.user_chat_preferences (
  user_id uuid not null references auth.users(id) on delete cascade,
  chat_id uuid not null references public.chats(id) on delete cascade,
  bubble_color_hex text,
  updated_at timestamptz not null default now(),
  primary key (user_id, chat_id),
  constraint user_chat_preferences_bubble_color_hex_check
    check (bubble_color_hex is null or bubble_color_hex ~ '^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$')
);

alter table public.user_chat_preferences enable row level security;

drop policy if exists "users read own chat preferences" on public.user_chat_preferences;
create policy "users read own chat preferences"
on public.user_chat_preferences for select
using (user_id = auth.uid() and public.is_chat_member(chat_id));

drop policy if exists "users insert own chat preferences" on public.user_chat_preferences;
create policy "users insert own chat preferences"
on public.user_chat_preferences for insert
with check (user_id = auth.uid() and public.is_chat_member(chat_id));

drop policy if exists "users update own chat preferences" on public.user_chat_preferences;
create policy "users update own chat preferences"
on public.user_chat_preferences for update
using (user_id = auth.uid() and public.is_chat_member(chat_id))
with check (user_id = auth.uid() and public.is_chat_member(chat_id));

drop policy if exists "users delete own chat preferences" on public.user_chat_preferences;
create policy "users delete own chat preferences"
on public.user_chat_preferences for delete
using (user_id = auth.uid() and public.is_chat_member(chat_id));

grant select, insert, update, delete on public.user_chat_preferences to authenticated;
