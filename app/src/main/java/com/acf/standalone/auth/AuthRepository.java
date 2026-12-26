package com.acf.standalone.auth;

import com.acf.standalone.data.SupabaseClient;

import org.json.JSONObject;

import java.util.Locale;

public final class AuthRepository {
    private final SupabaseClient client;
    private final SessionManager session;

    public AuthRepository(SupabaseClient client, SessionManager session) {
        this.client = client;
        this.session = session;
    }

    public static boolean isValidStrongPassword(String password) {
        if (password == null || password.length() < 8) return false;
        boolean hasLetter = false;
        boolean hasDigit = false;
        boolean hasSymbol = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (Character.isLetter(c)) hasLetter = true;
            else if (Character.isDigit(c)) hasDigit = true;
            else hasSymbol = true;
        }
        return hasLetter && hasDigit && hasSymbol;
    }

    public void signIn(String identifier, String password) throws Exception {
        String cleanId = identifier != null ? identifier.trim() : "";
        if (cleanId.isEmpty() || password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Enter your Email or Username and Password.");
        }

        try {
            String loginEmail = cleanId.toLowerCase(Locale.US);
            if (!loginEmail.contains("@")) {
                String resolved = client.requestRaw(
                        "POST",
                        SupabaseClient.BASE_URL + "/rest/v1/rpc/resolve_nexora_login",
                        SupabaseClient.ANON_KEY,
                        null,
                        SupabaseClient.json("p_identifier", loginEmail),
                        null
                ).replace("\"", "").trim().toLowerCase(Locale.US);

                if (!resolved.contains("@")) {
                    throw new IllegalArgumentException("Username '@" + cleanId + "' not found.");
                }
                loginEmail = resolved;
            }

            JSONObject authResp = client.postSupabase(
                    "/auth/v1/token?grant_type=password",
                    null,
                    SupabaseClient.json("email", loginEmail, "password", password),
                    null
            );
            session.setLastLoginIdentifier(cleanId);
            session.installSession(authResp, null);
            try {
                session.syncProfileAndEntitlements();
            } catch (Exception syncEx) {
                session.signOut();
                throw syncEx;
            }
        } catch (Exception netEx) {
            if (netEx instanceof IllegalArgumentException) throw netEx;
            String msg = netEx.getMessage() != null ? netEx.getMessage() : "Unable to connect to authentication server.";
            throw new IllegalStateException("Online sign-in failed: " + msg);
        }
    }

    public boolean registerAccount(String fullName, String rawUsername, String rawEmail,
                                   String password, String confirmPassword) throws Exception {
        String name = fullName != null ? fullName.trim() : "";
        String uname = rawUsername != null ? rawUsername.trim().toLowerCase(Locale.US) : "";
        String email = rawEmail != null ? rawEmail.trim().toLowerCase(Locale.US) : "";

        if (name.length() < 2) {
            throw new IllegalArgumentException("Enter your full name (at least 2 characters).");
        }
        if (!uname.matches("[a-z0-9_]{3,20}")) {
            throw new IllegalArgumentException("Username must be 3-20 characters using lowercase letters, numbers, or _.");
        }
        if (email.isEmpty() || !email.contains("@") || !email.contains(".")) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
        if (password == null || !isValidStrongPassword(password)) {
            throw new IllegalArgumentException("Password must be 8+ characters with at least 1 letter, 1 number, and 1 special symbol.");
        }
        if (password.equalsIgnoreCase(uname) || password.equalsIgnoreCase(email)) {
            throw new IllegalArgumentException("Password cannot match your username or email.");
        }
        if (!password.equals(confirmPassword)) {
            throw new IllegalArgumentException("Confirm password does not match.");
        }

        // Strict availability check (never swallow errors)
        String avail = client.requestRaw(
                "POST",
                SupabaseClient.BASE_URL + "/rest/v1/rpc/check_nexora_signup_availability",
                SupabaseClient.ANON_KEY,
                null,
                SupabaseClient.json("p_email", email, "p_username", uname),
                null
        ).replace("\"", "").trim();

        if ("EMAIL_EXISTS".equals(avail)) {
            throw new IllegalArgumentException("This email is already registered.");
        }
        if ("USERNAME_EXISTS".equals(avail)) {
            throw new IllegalArgumentException("Username '@" + uname + "' is already taken.");
        }
        if (!"OK".equals(avail)) {
            throw new IllegalStateException("Account validation check failed (" + avail + "). Try again.");
        }

        JSONObject meta = SupabaseClient.json("display_name", name, "username", uname);
        JSONObject signupResp = client.postSupabase(
                "/auth/v1/signup",
                null,
                SupabaseClient.json("email", email, "password", password, "data", meta),
                null
        );

        session.setLastLoginIdentifier(uname);

        if (!signupResp.optString("access_token", "").isEmpty()) {
            session.installSession(signupResp, null);
            try {
                String tok = session.ensureValidToken();
                client.postSupabase(
                        "/rest/v1/profiles?on_conflict=id",
                        tok,
                        SupabaseClient.json("id", session.getUid(), "display_name", name, "username", uname, "email", email),
                        "resolution=merge-duplicates,return=representation"
                );
                session.syncProfileAndEntitlements();
            } catch (Exception syncEx) {
                session.signOut();
                throw syncEx;
            }
            return true; // Signed in immediately
        }
        return false; // Email confirmation required
    }

    public void sendPasswordResetOtp(String rawEmail) throws Exception {
        String email = rawEmail != null ? rawEmail.trim().toLowerCase(Locale.US) : "";
        if (email.isEmpty() || !email.contains("@")) {
            throw new IllegalArgumentException("Enter your registered email address.");
        }
        client.postSupabase("/auth/v1/recover", null, SupabaseClient.json("email", email), null);
    }

    public void verifyOtpAndResetPassword(String rawEmail, String otpCode,
                                          String newPassword, String confirmPassword) throws Exception {
        String email = rawEmail != null ? rawEmail.trim().toLowerCase(Locale.US) : "";
        String code = otpCode != null ? otpCode.trim() : "";
        if (email.isEmpty() || !email.contains("@")) {
            throw new IllegalArgumentException("Enter your registered email address.");
        }
        if (code.length() < 6) {
            throw new IllegalArgumentException("Enter the 6-digit verification code sent to your email.");
        }
        if (!isValidStrongPassword(newPassword)) {
            throw new IllegalArgumentException("New password must be 8+ chars with letter, number, and symbol.");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new IllegalArgumentException("Confirm password does not match.");
        }

        JSONObject verifyResp = client.postSupabase(
                "/auth/v1/verify",
                null,
                SupabaseClient.json("type", "recovery", "email", email, "token", code),
                null
        );
        String recoveryToken = verifyResp.optString("access_token", "");
        if (recoveryToken.isEmpty()) {
            throw new IllegalStateException("Verification code invalid or expired.");
        }

        client.requestRaw(
                "PUT",
                SupabaseClient.BASE_URL + "/auth/v1/user",
                SupabaseClient.ANON_KEY,
                recoveryToken,
                SupabaseClient.json("password", newPassword),
                null
        );
        session.setLastLoginIdentifier(email);
    }

    public void updateProfileAndPassword(String newDisplayName, String newPassword) throws Exception {
        String tok = session.ensureValidToken();
        if (newDisplayName != null && !newDisplayName.trim().isEmpty()) {
            String cleanName = newDisplayName.trim();
            client.postSupabase(
                    "/rest/v1/profiles?on_conflict=id",
                    tok,
                    SupabaseClient.json("id", session.getUid(), "display_name", cleanName),
                    "resolution=merge-duplicates,return=representation"
            );
            session.updateLocalDisplayName(cleanName);
        }
        if (newPassword != null && !newPassword.isEmpty()) {
            if (!isValidStrongPassword(newPassword)) {
                throw new IllegalArgumentException("New password must be 8+ chars with letter, number, and symbol.");
            }
            client.requestRaw(
                    "PUT",
                    SupabaseClient.BASE_URL + "/auth/v1/user",
                    SupabaseClient.ANON_KEY,
                    tok,
                    SupabaseClient.json("password", newPassword),
                    null
            );
        }
    }
}
