package org.arta.messenger.auth;

import android.content.Context;

import org.json.JSONObject;

/**
 * Coordinates ARTA's Supabase email OTP flow and encrypted session lifecycle.
 * All network methods are synchronous: invoke them on a worker thread, never
 * on Android's main/UI thread.
 */
public final class ArtaAuthManager {
    private static final long REFRESH_SKEW_SECONDS = 60L;

    private final Context appContext;
    private final ArtaAuthClient client;

    public ArtaAuthManager(Context context, String projectUrl, String publishableKey) {
        if (context == null) {
            throw new IllegalArgumentException("Android context is required");
        }
        appContext = context.getApplicationContext();
        client = new ArtaAuthClient(projectUrl, publishableKey);
    }

    /** Sends a one-time email code. */
    public void requestEmailCode(String email) throws Exception {
        client.sendEmailOtp(email);
    }

    /** Verifies the six-digit code and stores the resulting session encrypted. */
    public JSONObject verifyEmailCode(String email, String sixDigitCode) throws Exception {
        JSONObject session = client.verifyEmailOtp(email, sixDigitCode);
        normalizeExpiry(session);
        ArtaSessionStore.saveSession(appContext, session);
        return session;
    }

    /**
     * Returns a usable session, refreshing it when it is close to expiry.
     * Returns null when no local session exists or the refresh token is no
     * longer valid; in that case the user must sign in again.
     */
    public JSONObject getValidSession() throws Exception {
        JSONObject session = ArtaSessionStore.readSession(appContext);
        if (session == null) return null;

        long expiresAt = session.optLong("expires_at", 0L);
        long now = System.currentTimeMillis() / 1000L;
        if (!session.optString("access_token").isEmpty()
                && expiresAt > now + REFRESH_SKEW_SECONDS) {
            return session;
        }

        String refreshToken = session.optString("refresh_token");
        if (refreshToken.isEmpty()) {
            ArtaSessionStore.clearSession(appContext);
            return null;
        }

        try {
            JSONObject refreshed = client.refreshSession(refreshToken);
            normalizeExpiry(refreshed);
            ArtaSessionStore.saveSession(appContext, refreshed);
            return refreshed;
        } catch (ArtaAuthClient.AuthException e) {
            if (e.getStatusCode() == 400 || e.getStatusCode() == 401) {
                ArtaSessionStore.clearSession(appContext);
                return null;
            }
            throw e;
        }
    }

    /** Revokes the server session, then clears the encrypted local copy. */
    public void signOut() throws Exception {
        JSONObject session = ArtaSessionStore.readSession(appContext);
        if (session != null) {
            String accessToken = session.optString("access_token");
            if (!accessToken.isEmpty()) {
                client.signOut(accessToken);
            }
        }
        ArtaSessionStore.clearSession(appContext);
    }

    private static void normalizeExpiry(JSONObject session) throws Exception {
        if (session == null || session.optString("access_token").isEmpty()
                || session.optString("refresh_token").isEmpty()) {
            throw new IllegalStateException("Supabase did not return a complete session");
        }
        long expiresAt = session.optLong("expires_at", 0L);
        if (expiresAt <= 0L) {
            long expiresIn = session.optLong("expires_in", 3600L);
            expiresAt = System.currentTimeMillis() / 1000L + Math.max(0L, expiresIn);
            session.put("expires_at", expiresAt);
        }
    }
}
