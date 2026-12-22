-- ============================================================================
-- NEXORA v9.0.0 - SUPABASE SECURITY & RLS HARDENING MIGRATION
-- ============================================================================
-- Enforce Row-Level Security (RLS), unique case-insensitive usernames,
-- OTP rate limiting & expiry, and SECURITY DEFINER admin role verification.
-- ============================================================================

-- 1. Enable RLS on all user/admin tables
ALTER TABLE IF EXISTS public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.payments ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.support_tickets ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.audit_logs ENABLE ROW LEVEL SECURITY;

-- 2. Unique case-insensitive username constraint
CREATE UNIQUE INDEX IF NOT EXISTS profiles_username_lower_uidx
    ON public.profiles (LOWER(username));

-- 3. Strict SECURITY DEFINER admin role check using auth.uid()
CREATE OR REPLACE FUNCTION public.is_admin()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.profiles p
        WHERE p.id = auth.uid()
          AND p.role IN ('admin', 'owner')
          AND p.status = 'active'
    );
$$;

-- 4. Profiles RLS Policies (users read/update own profile; admins manage via RPC)
DROP POLICY IF EXISTS profiles_select_own ON public.profiles;
CREATE POLICY profiles_select_own ON public.profiles
    FOR SELECT USING (id = auth.uid() OR public.is_admin());

DROP POLICY IF EXISTS profiles_update_own ON public.profiles;
CREATE POLICY profiles_update_own ON public.profiles
    FOR UPDATE USING (id = auth.uid())
    WITH CHECK (
        id = auth.uid()
        AND role = (SELECT role FROM public.profiles WHERE id = auth.uid())
        AND plan = (SELECT plan FROM public.profiles WHERE id = auth.uid())
        AND status = (SELECT status FROM public.profiles WHERE id = auth.uid())
    );

-- 5. Payments & Support Tickets RLS
DROP POLICY IF EXISTS payments_select_own ON public.payments;
CREATE POLICY payments_select_own ON public.payments
    FOR SELECT USING (user_id = auth.uid() OR public.is_admin());

DROP POLICY IF EXISTS tickets_select_own ON public.support_tickets;
CREATE POLICY tickets_select_own ON public.support_tickets
    FOR SELECT USING (user_id = auth.uid() OR public.is_admin());

DROP POLICY IF EXISTS tickets_insert_own ON public.support_tickets;
CREATE POLICY tickets_insert_own ON public.support_tickets
    FOR INSERT WITH CHECK (user_id = auth.uid());

-- 6. Audit Logs RLS (admin-only read)
DROP POLICY IF EXISTS audit_logs_admin_read ON public.audit_logs;
CREATE POLICY audit_logs_admin_read ON public.audit_logs
    FOR SELECT USING (public.is_admin());

-- 7. OTP Expiry & Rate-Limiting Table + Guard Function
CREATE TABLE IF NOT EXISTS public.otp_attempts (
    identifier text PRIMARY KEY,
    attempt_count integer NOT NULL DEFAULT 0,
    window_started_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL DEFAULT (now() + interval '10 minutes')
);

ALTER TABLE public.otp_attempts ENABLE ROW LEVEL SECURITY;

CREATE OR REPLACE FUNCTION public.check_and_increment_otp_attempt(p_identifier text)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_rec public.otp_attempts%ROWTYPE;
BEGIN
    SELECT * INTO v_rec FROM public.otp_attempts WHERE identifier = LOWER(TRIM(p_identifier));
    IF NOT FOUND OR v_rec.expires_at < now() THEN
        INSERT INTO public.otp_attempts(identifier, attempt_count, window_started_at, expires_at)
        VALUES (LOWER(TRIM(p_identifier)), 1, now(), now() + interval '10 minutes')
        ON CONFLICT (identifier) DO UPDATE
            SET attempt_count = 1, window_started_at = now(), expires_at = now() + interval '10 minutes';
        RETURN true;
    END IF;

    IF v_rec.attempt_count >= 5 THEN
        RETURN false;
    END IF;

    UPDATE public.otp_attempts
       SET attempt_count = v_rec.attempt_count + 1
     WHERE identifier = LOWER(TRIM(p_identifier));
    RETURN true;
END;
$$;

-- 8. Entitlements, Licenses & Usage Credits RLS
ALTER TABLE IF EXISTS public.licenses ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.user_entitlements ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.usage_credits ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS licenses_select_own ON public.licenses;
CREATE POLICY licenses_select_own ON public.licenses
    FOR SELECT USING (user_id = auth.uid() OR public.is_admin());

DROP POLICY IF EXISTS entitlements_select_own ON public.user_entitlements;
CREATE POLICY entitlements_select_own ON public.user_entitlements
    FOR SELECT USING (user_id = auth.uid() OR public.is_admin());

DROP POLICY IF EXISTS credits_select_own ON public.usage_credits;
CREATE POLICY credits_select_own ON public.usage_credits
    FOR SELECT USING (user_id = auth.uid() OR public.is_admin());

-- 9. Server-Side Admin RPCs matching Android AdminRepository & SessionManager
CREATE OR REPLACE FUNCTION public.is_nexora_admin()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT public.is_admin();
$$;

CREATE OR REPLACE FUNCTION public.admin_list_customers()
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF NOT public.is_admin() THEN
        RAISE EXCEPTION 'Unauthorized: admin role required' USING ERRCODE = '42501';
    END IF;
    RETURN COALESCE(
        (SELECT jsonb_agg(to_jsonb(p.*) ORDER BY p.created_at DESC)
           FROM public.profiles p),
        '[]'::jsonb
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.admin_update_customer(
    p_target uuid,
    p_status text,
    p_plan text,
    p_days integer DEFAULT 30,
    p_max_dev integer DEFAULT 1,
    p_note text DEFAULT ''
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF NOT public.is_admin() THEN
        RAISE EXCEPTION 'Unauthorized: admin role required' USING ERRCODE = '42501';
    END IF;
    UPDATE public.profiles
       SET status = COALESCE(p_status, status),
           plan = COALESCE(p_plan, plan)
     WHERE id = p_target;
    INSERT INTO public.audit_logs (actor_id, action, target_id, details)
    VALUES (auth.uid(), 'admin_update_customer', p_target, jsonb_build_object('status', p_status, 'plan', p_plan, 'days', p_days, 'max_devices', p_max_dev, 'note', p_note));
    RETURN jsonb_build_object('ok', true, 'target', p_target);
END;
$$;

CREATE OR REPLACE FUNCTION public.owner_delete_customer(p_target uuid)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_is_owner boolean;
BEGIN
    SELECT EXISTS (
        SELECT 1 FROM public.profiles
         WHERE id = auth.uid() AND role = 'owner' AND status = 'active'
    ) INTO v_is_owner;
    IF NOT v_is_owner THEN
        RAISE EXCEPTION 'Unauthorized: owner role required' USING ERRCODE = '42501';
    END IF;
    DELETE FROM public.licenses WHERE user_id = p_target;
    DELETE FROM public.user_entitlements WHERE user_id = p_target;
    DELETE FROM public.usage_credits WHERE user_id = p_target;
    DELETE FROM public.profiles WHERE id = p_target;
    INSERT INTO public.audit_logs (actor_id, action, target_id, details)
    VALUES (auth.uid(), 'owner_delete_customer', p_target, '{}'::jsonb);
    RETURN jsonb_build_object('ok', true, 'deleted', p_target);
END;
$$;

REVOKE ALL ON FUNCTION public.admin_list_customers() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.admin_list_customers() TO authenticated;
REVOKE ALL ON FUNCTION public.admin_update_customer(uuid, text, text, integer, integer, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.admin_update_customer(uuid, text, text, integer, integer, text) TO authenticated;
REVOKE ALL ON FUNCTION public.owner_delete_customer(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.owner_delete_customer(uuid) TO authenticated;

-- ============================================================================
-- ROLLBACK REFERENCE (run only if reverting v9 hardening):
-- DROP FUNCTION IF EXISTS public.owner_delete_customer(uuid);
-- DROP FUNCTION IF EXISTS public.admin_update_customer(uuid, text, text, integer, integer, text);
-- DROP FUNCTION IF EXISTS public.admin_list_customers();
-- DROP FUNCTION IF EXISTS public.is_nexora_admin();
-- DROP POLICY IF EXISTS credits_select_own ON public.usage_credits;
-- DROP POLICY IF EXISTS entitlements_select_own ON public.user_entitlements;
-- DROP POLICY IF EXISTS licenses_select_own ON public.licenses;
-- ============================================================================
