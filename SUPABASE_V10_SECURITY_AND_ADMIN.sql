-- ============================================================================
-- NEXORA v10.0.14+ - SUPABASE SECURITY, RBAC & ADMIN RPC ALIGNMENT MIGRATION
-- ============================================================================
-- NOTE: DO NOT execute blindly on production without first verifying the live
-- Supabase schema and taking a database backup.
--
-- Additive hardening migration designed to run AFTER SUPABASE_V9_SECURITY_HARDENING.sql.
-- Fixes (TASK-0002 / RPT-0002 BUG-001 & BUG-006):
--   1. Reconciles RPC signatures & return JSON to match AdminRepository.java 1:1.
--   2. Adds RBAC roles: owner, super_admin, admin, support, customer.
--   3. Revokes PUBLIC/anon EXECUTE on all SECURITY DEFINER functions.
--   4. Validates all admin RPC inputs and enforces pagination + field projection.
--   5. Adds tamper-resistant immutability trigger on public.audit_logs.
--   6. Adds RLS-protected tables for user_devices, feature_flags, remote_config, app_versions.
-- ============================================================================

-- 1. Role Hierarchy Helpers (least-privilege SECURITY DEFINER)
CREATE OR REPLACE FUNCTION public.has_nexora_role(p_roles text[])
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
          AND p.role = ANY(p_roles)
          AND p.status = 'active'
    );
$$;

CREATE OR REPLACE FUNCTION public.is_admin()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT public.has_nexora_role(ARRAY['owner', 'super_admin', 'admin']);
$$;

CREATE OR REPLACE FUNCTION public.is_nexora_admin()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT public.is_admin();
$$;

CREATE OR REPLACE FUNCTION public.is_nexora_staff()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT public.has_nexora_role(ARRAY['owner', 'super_admin', 'admin', 'support']);
$$;

-- 2. Tamper-Resistant Audit Logs (append-only)
CREATE OR REPLACE FUNCTION public.prevent_audit_log_mutation()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION 'audit_logs is immutable: % not permitted', TG_OP USING ERRCODE = '42501';
END;
$$;

DO $$
BEGIN
    IF to_regclass('public.audit_logs') IS NOT NULL THEN
        DROP TRIGGER IF EXISTS trg_audit_logs_immutable ON public.audit_logs;
        CREATE TRIGGER trg_audit_logs_immutable
            BEFORE UPDATE OR DELETE ON public.audit_logs
            FOR EACH ROW
            EXECUTE FUNCTION public.prevent_audit_log_mutation();
    END IF;
END;
$$;

-- 3. Restrict SECURITY DEFINER function execution grants
REVOKE ALL ON FUNCTION public.has_nexora_role(text[]) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.has_nexora_role(text[]) TO authenticated;

REVOKE ALL ON FUNCTION public.is_admin() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.is_admin() TO authenticated;

REVOKE ALL ON FUNCTION public.is_nexora_admin() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.is_nexora_admin() TO authenticated;

REVOKE ALL ON FUNCTION public.is_nexora_staff() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.is_nexora_staff() TO authenticated;

DO $$
BEGIN
    IF to_regprocedure('public.check_and_increment_otp_attempt(text)') IS NOT NULL THEN
        REVOKE ALL ON FUNCTION public.check_and_increment_otp_attempt(text) FROM PUBLIC, anon, authenticated;
        GRANT EXECUTE ON FUNCTION public.check_and_increment_otp_attempt(text) TO service_role;
    END IF;
END;
$$;

-- 4. Drop mismatched legacy RPC overloads cleanly before installing canonical contracts
DROP FUNCTION IF EXISTS public.admin_list_customers();
DROP FUNCTION IF EXISTS public.admin_update_customer(uuid, text, text, integer, integer, text);
DROP FUNCTION IF EXISTS public.owner_delete_customer(uuid);

-- 5. Admin RPC: Paginated & Projected Customer Listing (matches AdminRepository.fetchCustomers)
CREATE OR REPLACE FUNCTION public.admin_list_customers(
    p_search text DEFAULT '',
    p_status text DEFAULT 'all',
    p_limit integer DEFAULT 25,
    p_offset integer DEFAULT 0
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_search text := LOWER(TRIM(COALESCE(p_search, '')));
    v_status text := LOWER(TRIM(COALESCE(p_status, 'all')));
    v_limit integer := GREATEST(1, LEAST(COALESCE(p_limit, 25), 100));
    v_offset integer := GREATEST(0, COALESCE(p_offset, 0));
    v_total integer := 0;
    v_items jsonb := '[]'::jsonb;
BEGIN
    IF NOT public.is_nexora_staff() THEN
        RAISE EXCEPTION 'Unauthorized: staff role required' USING ERRCODE = '42501';
    END IF;

    IF v_status NOT IN ('all', 'pending', 'active', 'suspended', 'banned') THEN
        RAISE EXCEPTION 'Invalid status filter: %', v_status USING ERRCODE = '22023';
    END IF;

    SELECT COUNT(*)::integer INTO v_total
    FROM public.profiles p
    WHERE (v_status = 'all' OR LOWER(p.status) = v_status)
      AND (
          v_search = ''
          OR LOWER(COALESCE(p.email, '')) LIKE '%' || v_search || '%'
          OR LOWER(COALESCE(p.username, '')) LIKE '%' || v_search || '%'
          OR LOWER(COALESCE(p.display_name, '')) LIKE '%' || v_search || '%'
      );

    SELECT COALESCE(jsonb_agg(row_obj), '[]'::jsonb) INTO v_items
    FROM (
        SELECT jsonb_build_object(
            'id', p.id,
            'display_name', COALESCE(p.display_name, ''),
            'username', COALESCE(p.username, ''),
            'email', COALESCE(p.email, ''),
            'status', COALESCE(p.status, 'pending'),
            'plan', COALESCE(p.plan, 'free'),
            'role', COALESCE(p.role, 'customer'),
            'expires_at', l.expires_at,
            'max_devices', COALESCE(l.max_devices, 1),
            'credits', COALESCE(c.balance, 0),
            'device_count', COALESCE((SELECT COUNT(*)::integer FROM public.user_devices d WHERE d.user_id = p.id AND d.revoked_at IS NULL), 0),
            'admin_note', COALESCE(l.admin_note, '')
        ) AS row_obj
        FROM public.profiles p
        LEFT JOIN public.licenses l ON l.user_id = p.id
        LEFT JOIN public.usage_credits c ON c.user_id = p.id
        WHERE (v_status = 'all' OR LOWER(p.status) = v_status)
          AND (
              v_search = ''
              OR LOWER(COALESCE(p.email, '')) LIKE '%' || v_search || '%'
              OR LOWER(COALESCE(p.username, '')) LIKE '%' || v_search || '%'
              OR LOWER(COALESCE(p.display_name, '')) LIKE '%' || v_search || '%'
          )
        ORDER BY p.created_at DESC NULLS LAST
        LIMIT v_limit
        OFFSET v_offset
    ) sub;

    RETURN jsonb_build_object('total', v_total, 'customers', v_items);
END;
$$;

-- 6. Admin RPC: Validated Customer Update (matches AdminRepository.updateCustomer)
CREATE OR REPLACE FUNCTION public.admin_update_customer(
    p_target_user_id uuid,
    p_status text,
    p_plan text,
    p_max_devices integer DEFAULT 1,
    p_expires_at timestamptz DEFAULT NULL,
    p_credits integer DEFAULT NULL,
    p_cloud_gen boolean DEFAULT false,
    p_note text DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_status text := LOWER(TRIM(COALESCE(p_status, '')));
    v_plan text := LOWER(TRIM(COALESCE(p_plan, '')));
    v_max_dev integer := GREATEST(1, LEAST(COALESCE(p_max_devices, 1), 20));
    v_target_role text;
BEGIN
    IF NOT public.is_admin() THEN
        RAISE EXCEPTION 'Unauthorized: admin role required' USING ERRCODE = '42501';
    END IF;

    IF v_status NOT IN ('pending', 'active', 'suspended', 'banned') THEN
        RAISE EXCEPTION 'Invalid status: %', v_status USING ERRCODE = '22023';
    END IF;

    IF v_plan NOT IN ('free', 'pro', 'studio', 'enterprise', 'offline_free_studio') THEN
        RAISE EXCEPTION 'Invalid plan: %', v_plan USING ERRCODE = '22023';
    END IF;

    SELECT role INTO v_target_role FROM public.profiles WHERE id = p_target_user_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target user not found' USING ERRCODE = 'P0002';
    END IF;

    IF v_target_role = 'owner' AND NOT public.has_nexora_role(ARRAY['owner']) THEN
        RAISE EXCEPTION 'Unauthorized: cannot modify owner account' USING ERRCODE = '42501';
    END IF;

    UPDATE public.profiles
       SET status = v_status,
           plan = v_plan
     WHERE id = p_target_user_id;

    INSERT INTO public.licenses (user_id, status, plan, max_devices, expires_at, admin_note)
    VALUES (p_target_user_id, v_status, v_plan, v_max_dev, p_expires_at, LEFT(COALESCE(p_note, ''), 500))
    ON CONFLICT (user_id) DO UPDATE
        SET status = EXCLUDED.status,
            plan = EXCLUDED.plan,
            max_devices = EXCLUDED.max_devices,
            expires_at = EXCLUDED.expires_at,
            admin_note = COALESCE(NULLIF(EXCLUDED.admin_note, ''), public.licenses.admin_note);

    INSERT INTO public.user_entitlements (user_id, cloud_generation)
    VALUES (p_target_user_id, COALESCE(p_cloud_gen, false))
    ON CONFLICT (user_id) DO UPDATE
        SET cloud_generation = EXCLUDED.cloud_generation;

    IF p_credits IS NOT NULL THEN
        IF p_credits < 0 OR p_credits > 10000000 THEN
            RAISE EXCEPTION 'Invalid credit balance: %', p_credits USING ERRCODE = '22023';
        END IF;
        INSERT INTO public.usage_credits (user_id, balance)
        VALUES (p_target_user_id, p_credits)
        ON CONFLICT (user_id) DO UPDATE
            SET balance = EXCLUDED.balance;
    END IF;

    INSERT INTO public.audit_logs (actor_id, action, target_id, details)
    VALUES (
        auth.uid(),
        'admin_update_customer',
        p_target_user_id,
        jsonb_build_object(
            'status', v_status,
            'plan', v_plan,
            'max_devices', v_max_dev,
            'expires_at', p_expires_at,
            'credits', p_credits,
            'cloud_gen', COALESCE(p_cloud_gen, false),
            'note', LEFT(COALESCE(p_note, ''), 500)
        )
    );

    RETURN jsonb_build_object('ok', true, 'target', p_target_user_id);
END;
$$;

-- 7. Owner RPC: Safe Permanent Customer Deletion (matches AdminRepository.deleteCustomerPermanently)
CREATE OR REPLACE FUNCTION public.owner_delete_customer(p_user_id uuid)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_target_role text;
BEGIN
    IF NOT public.has_nexora_role(ARRAY['owner']) THEN
        RAISE EXCEPTION 'Unauthorized: owner role required' USING ERRCODE = '42501';
    END IF;

    IF p_user_id = auth.uid() THEN
        RAISE EXCEPTION 'Refused: owner cannot delete own account via admin RPC' USING ERRCODE = '22023';
    END IF;

    SELECT role INTO v_target_role FROM public.profiles WHERE id = p_user_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target user not found' USING ERRCODE = 'P0002';
    END IF;

    IF v_target_role = 'owner' THEN
        RAISE EXCEPTION 'Refused: cannot delete another owner account' USING ERRCODE = '42501';
    END IF;

    DELETE FROM public.user_devices WHERE user_id = p_user_id;
    DELETE FROM public.licenses WHERE user_id = p_user_id;
    DELETE FROM public.user_entitlements WHERE user_id = p_user_id;
    DELETE FROM public.usage_credits WHERE user_id = p_user_id;
    DELETE FROM public.profiles WHERE id = p_user_id;

    INSERT INTO public.audit_logs (actor_id, action, target_id, details)
    VALUES (auth.uid(), 'owner_delete_customer', p_user_id, jsonb_build_object('deleted_role', v_target_role));

    RETURN jsonb_build_object('ok', true, 'deleted', p_user_id);
END;
$$;

REVOKE ALL ON FUNCTION public.admin_list_customers(text, text, integer, integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.admin_list_customers(text, text, integer, integer) TO authenticated;

REVOKE ALL ON FUNCTION public.admin_update_customer(uuid, text, text, integer, timestamptz, integer, boolean, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.admin_update_customer(uuid, text, text, integer, timestamptz, integer, boolean, text) TO authenticated;

REVOKE ALL ON FUNCTION public.owner_delete_customer(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.owner_delete_customer(uuid) TO authenticated;

-- 8. Additive Admin & Platform Tables (Strict RLS)
CREATE TABLE IF NOT EXISTS public.user_devices (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    device_uuid text NOT NULL,
    device_name text NOT NULL DEFAULT 'Android',
    last_seen_at timestamptz NOT NULL DEFAULT now(),
    revoked_at timestamptz,
    UNIQUE (user_id, device_uuid)
);
ALTER TABLE public.user_devices ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS user_devices_select_own ON public.user_devices;
CREATE POLICY user_devices_select_own ON public.user_devices
    FOR SELECT USING (user_id = auth.uid() OR public.is_nexora_staff());

CREATE TABLE IF NOT EXISTS public.feature_flags (
    flag_key text PRIMARY KEY,
    enabled boolean NOT NULL DEFAULT false,
    rollout_pct integer NOT NULL DEFAULT 0 CHECK (rollout_pct BETWEEN 0 AND 100),
    min_version_code integer NOT NULL DEFAULT 0,
    description text NOT NULL DEFAULT '',
    updated_at timestamptz NOT NULL DEFAULT now(),
    updated_by uuid
);
ALTER TABLE public.feature_flags ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS feature_flags_read_auth ON public.feature_flags;
CREATE POLICY feature_flags_read_auth ON public.feature_flags
    FOR SELECT TO authenticated USING (true);

CREATE TABLE IF NOT EXISTS public.remote_config (
    config_key text PRIMARY KEY,
    config_value jsonb NOT NULL DEFAULT '{}'::jsonb,
    updated_at timestamptz NOT NULL DEFAULT now(),
    updated_by uuid
);
ALTER TABLE public.remote_config ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS remote_config_read_auth ON public.remote_config;
CREATE POLICY remote_config_read_auth ON public.remote_config
    FOR SELECT TO authenticated USING (true);

CREATE TABLE IF NOT EXISTS public.app_versions (
    version_code integer PRIMARY KEY,
    version_name text NOT NULL,
    channel text NOT NULL DEFAULT 'stable' CHECK (channel IN ('stable', 'beta', 'play')),
    min_supported boolean NOT NULL DEFAULT false,
    force_update boolean NOT NULL DEFAULT false,
    release_notes text NOT NULL DEFAULT '',
    created_at timestamptz NOT NULL DEFAULT now()
);
ALTER TABLE public.app_versions ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS app_versions_read_all ON public.app_versions;
CREATE POLICY app_versions_read_all ON public.app_versions
    FOR SELECT USING (true);

INSERT INTO public.feature_flags (flag_key, enabled, rollout_pct, description)
VALUES ('play_billing_enabled', false, 0, 'Keep disabled until explicit authorization for Google Play Billing launch')
ON CONFLICT (flag_key) DO NOTHING;
