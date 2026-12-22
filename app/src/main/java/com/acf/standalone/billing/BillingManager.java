package com.acf.standalone.billing;

import com.acf.standalone.auth.SessionManager;
import com.acf.standalone.data.SupabaseClient;

import org.json.JSONArray;

public final class BillingManager {
    private final SupabaseClient client;
    private final SessionManager session;

    public BillingManager(SupabaseClient client, SessionManager session) {
        this.client = client;
        this.session = session;
    }

    public String getPlanSummaryText() {
        String exp = session.getExpiresAt().isEmpty() ? "Lifetime / No Expiry" : session.getExpiresAt();
        return "Current Plan: " + session.getPlan().toUpperCase()
                + "\nStatus: " + (session.isAccountAllowed() ? "ACTIVE" : session.getAccountReason().toUpperCase())
                + "\nValidity: " + exp
                + "\nMax Devices: " + session.getMaxDevices()
                + "\nAI & Cloud Credits: " + session.getCreditBalance()
                + "\nStorage Quota: " + (session.getMaxStorageMb() / 1024) + " GB Local";
    }

    public void submitSupportOrUpgradeTicket(String subject, String message) throws Exception {
        String tok = session.ensureValidToken();
        if (subject == null || subject.trim().isEmpty() || message == null || message.trim().isEmpty()) {
            throw new IllegalArgumentException("Enter both subject and message.");
        }
        client.postSupabase(
                "/rest/v1/support_tickets",
                tok,
                SupabaseClient.json(
                        "user_id", session.getUid(),
                        "subject", subject.trim(),
                        "message", message.trim(),
                        "status", "open"
                ),
                "return=representation"
        );
    }

    public JSONArray fetchPaymentHistory() throws Exception {
        String tok = session.ensureValidToken();
        return client.getSupabaseArray(
                "/rest/v1/payments?user_id=eq." + session.getUid() + "&select=*&order=created_at.desc&limit=20",
                tok
        );
    }
}
