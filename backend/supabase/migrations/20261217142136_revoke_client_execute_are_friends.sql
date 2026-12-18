-- Restored from the connected production migration registry.
-- This version is already recorded as applied in production.

revoke all on function public.are_friends(uuid, uuid) from public, anon, authenticated;
