package com.acf.standalone.admin;

import com.acf.standalone.auth.SessionManager;
import com.acf.standalone.data.SupabaseClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class AdminRepository {
    public static class CustomerRecord {
        public final String id;
        public final String displayName;
        public final String username;
        public final String email;
        public final String status;
        public final String plan;
        public final String expiresAt;
        public final int maxDevices;
        public final int credits;
        public final int deviceCount;
        public final String adminNote;
        public final String role;

        public CustomerRecord(JSONObject o) {
            this.id = o.optString("id", "");
            this.displayName = o.optString("display_name", "User");
            this.username = o.optString("username", "");
            this.email = o.optString("email", "");
            this.status = o.optString("status", "pending");
            this.plan = o.optString("plan", "free");
            this.expiresAt = o.isNull("expires_at") ? "" : o.optString("expires_at", "");
            this.maxDevices = o.optInt("max_devices", 1);
            this.credits = o.optInt("credits", 0);
            this.deviceCount = o.optInt("device_count", 0);
            this.adminNote = o.optString("admin_note", "");
            this.role = o.optString("role", "customer");
        }
    }

    public static class PagedCustomers {
        public final int totalCount;
        public final List<CustomerRecord> items;

        public PagedCustomers(int totalCount, List<CustomerRecord> items) {
            this.totalCount = totalCount;
            this.items = items;
        }
    }

    private final SupabaseClient client;
    private final SessionManager session;

    public AdminRepository(SupabaseClient client, SessionManager session) {
        this.client = client;
        this.session = session;
    }

    public PagedCustomers fetchCustomers(String search, String statusFilter, int limit, int offset) throws Exception {
        if (!session.isAdmin()) throw new SecurityException("Admin privileges required.");
        String tok = session.ensureValidToken();
        int safeLimit = Math.max(1, Math.min(limit, 100));
        int safeOffset = Math.max(0, offset);
        String safeStatus = (statusFilter == null || statusFilter.trim().isEmpty())
                ? "all" : statusFilter.trim().toLowerCase(java.util.Locale.US);
        JSONObject resp = client.postSupabase(
                "/rest/v1/rpc/admin_list_customers",
                tok,
                SupabaseClient.json(
                        "p_search", search != null ? search.trim() : "",
                        "p_status", safeStatus,
                        "p_limit", safeLimit,
                        "p_offset", safeOffset
                ),
                null
        );
        int total = resp.optInt("total", 0);
        JSONArray arr = resp.optJSONArray("customers");
        List<CustomerRecord> list = new ArrayList<>();
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item != null) list.add(new CustomerRecord(item));
            }
        }
        return new PagedCustomers(total, list);
    }

    public void updateCustomer(String targetUid, String status, String plan, int maxDevices,
                               String expiresAtIso, Integer credits, boolean allowCloudGen, String note) throws Exception {
        if (!session.isAdmin()) throw new SecurityException("Admin privileges required.");
        if (targetUid == null || targetUid.trim().isEmpty()) {
            throw new IllegalArgumentException("Target user ID required.");
        }
        int safeMaxDevices = Math.max(1, Math.min(maxDevices, 20));
        String tok = session.ensureValidToken();
        JSONObject body = SupabaseClient.json(
                "p_target_user_id", targetUid.trim(),
                "p_status", status != null ? status.trim().toLowerCase(java.util.Locale.US) : "",
                "p_plan", plan != null ? plan.trim().toLowerCase(java.util.Locale.US) : "",
                "p_max_devices", safeMaxDevices,
                "p_expires_at", (expiresAtIso == null || expiresAtIso.trim().isEmpty()) ? JSONObject.NULL : expiresAtIso.trim(),
                "p_credits", credits != null ? credits : JSONObject.NULL,
                "p_cloud_gen", allowCloudGen,
                "p_note", note != null ? note : JSONObject.NULL
        );
        client.requestRaw(
                "POST",
                SupabaseClient.BASE_URL + "/rest/v1/rpc/admin_update_customer",
                SupabaseClient.ANON_KEY,
                tok,
                body,
                null
        );
    }

    public void deleteCustomerPermanently(String targetUid) throws Exception {
        if (!session.isAdmin()) throw new SecurityException("Admin privileges required.");
        if (targetUid == null || targetUid.trim().isEmpty()) {
            throw new IllegalArgumentException("Target user ID required.");
        }
        String tok = session.ensureValidToken();
        client.requestRaw(
                "POST",
                SupabaseClient.BASE_URL + "/rest/v1/rpc/owner_delete_customer",
                SupabaseClient.ANON_KEY,
                tok,
                SupabaseClient.json("p_user_id", targetUid.trim()),
                null
        );
    }

    public JSONArray fetchRecentAuditLogs() throws Exception {
        if (!session.isAdmin()) throw new SecurityException("Admin privileges required.");
        String tok = session.ensureValidToken();
        return client.getSupabaseArray("/rest/v1/audit_logs?select=*&order=created_at.desc&limit=25", tok);
    }
}
