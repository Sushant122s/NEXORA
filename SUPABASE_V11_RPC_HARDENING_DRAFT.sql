-- ============================================================================
-- NEXORA V11 — OWNER-REVIEWABLE SUPABASE SECURITY HARDENING DRAFT (BUG-F04)
-- DO NOT EXECUTE AUTOMATICALLY. Review in Supabase SQL Editor before running.
-- ============================================================================
-- Addresses Security Advisor warnings:
--   1. Revoke EXECUTE from PUBLIC and anon on SECURITY DEFINER functions.
--   2. Pin explicit search_path = public on SECURITY DEFINER functions.
--   3. Enable HaveIBeenPwned (leaked password protection) in Auth Dashboard.
-- ============================================================================

DO $$
DECLARE
    fn RECORD;
BEGIN
    FOR fn IN
        SELECT p.oid::regprocedure AS sig
        FROM pg_proc p
        JOIN pg_namespace n ON n.oid = p.pronamespace
        WHERE n.nspname = 'public'
          AND p.prosecdef = true
    LOOP
        EXECUTE format('REVOKE EXECUTE ON FUNCTION %s FROM PUBLIC, anon;', fn.sig);
        EXECUTE format('ALTER FUNCTION %s SET search_path = public;', fn.sig);
        RAISE NOTICE 'Hardened SECURITY DEFINER function: %', fn.sig;
    END LOOP;
END $$;

-- Re-grant ONLY authenticated execution where your app RPCs require it.
-- Review each grant against your client auth flow before applying:
DO $$
DECLARE
    fn_name text;
    fn_oid oid;
BEGIN
    FOREACH fn_name IN ARRAY ARRAY[
        'is_admin',
        'is_nexora_admin',
        'is_nexora_staff',
        'has_nexora_role',
        'admin_list_customers',
        'admin_update_customer',
        'owner_delete_customer'
    ]
    LOOP
        FOR fn_oid IN
            SELECT p.oid
            FROM pg_proc p
            JOIN pg_namespace n ON n.oid = p.pronamespace
            WHERE n.nspname = 'public' AND p.proname = fn_name
        LOOP
            EXECUTE format('GRANT EXECUTE ON FUNCTION %s TO authenticated;', fn_oid::regprocedure);
        END LOOP;
    END LOOP;
END $$;

-- Manual Dashboard Step (cannot be done via SQL):
-- Supabase Dashboard → Authentication → Password Security → Enable "Leaked password protection (HIBP)".
