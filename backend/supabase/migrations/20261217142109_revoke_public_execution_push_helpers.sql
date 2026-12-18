-- Restored from the connected production migration registry.
-- This version is already recorded as applied in production.
-- These functions are internal trigger helpers, not client RPC endpoints.

revoke all on function public.push_dispatch(jsonb)
  from public, anon, authenticated;

revoke all on function public.push_on_message()
  from public, anon, authenticated;

revoke all on function public.push_on_call()
  from public, anon, authenticated;

revoke all on function public.rls_auto_enable()
  from public, anon, authenticated;
