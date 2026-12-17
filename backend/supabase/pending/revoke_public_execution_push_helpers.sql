-- DRAFT ONLY — do not apply until reviewed and approved for the live project.
--
-- Supabase Security Advisor found these SECURITY DEFINER functions executable
-- by anon (and authenticated). They are internal trigger/event-trigger helpers,
-- not client RPCs. Existing triggers keep running: PostgreSQL checks EXECUTE
-- when the trigger is created, not on every row event.
--
-- Revoke direct API/RPC execution from every client role. Function owners retain
-- their implicit owner privileges, so the internal trigger chain remains usable.

revoke all on function public.push_dispatch(jsonb)
  from public, anon, authenticated;

revoke all on function public.push_on_message()
  from public, anon, authenticated;

revoke all on function public.push_on_call()
  from public, anon, authenticated;

revoke all on function public.rls_auto_enable()
  from public, anon, authenticated;
