package org.arta.messenger.auth;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * User-owned ARTA settings stored in Supabase with RLS.
 * Call network methods from a worker thread.
 */
public final class ArtaSettingsRepository {
    private final String projectUrl;
    private final String publishableKey;

    public ArtaSettingsRepository(String projectUrl, String publishableKey) {
        if (projectUrl == null || publishableKey == null) {
            throw new IllegalArgumentException("ARTA backend configuration is required");
        }
        this.projectUrl = projectUrl.replaceAll("/+$", "");
        this.publishableKey = publishableKey;
    }

    public JSONObject getMySettings(String accessToken, String userId) throws Exception {
        requireIdentity(accessToken, userId);
        HttpURLConnection c = open("/rest/v1/user_settings?select=*&user_id=eq." + userId,
                "GET", accessToken);
        int code = c.getResponseCode();
        String body = readBody(c, code);
        c.disconnect();
        if (code < 200 || code >= 300) throw new IllegalStateException("Settings read failed (" + code + "): " + body);
        JSONArray rows = new JSONArray(body);
        return rows.length() == 0 ? defaults(userId) : rows.getJSONObject(0);
    }

    public JSONObject saveMySettings(String accessToken, String userId,
            boolean notificationsEnabled, boolean readReceiptsEnabled,
            boolean showOnlineStatus, boolean allowMessageRequests) throws Exception {
        requireIdentity(accessToken, userId);
        JSONObject payload = new JSONObject();
        payload.put("user_id", userId);
        payload.put("notifications_enabled", notificationsEnabled);
        payload.put("read_receipts_enabled", readReceiptsEnabled);
        payload.put("show_online_status", showOnlineStatus);
        payload.put("allow_message_requests", allowMessageRequests);

        HttpURLConnection c = open("/rest/v1/user_settings?on_conflict=user_id", "POST", accessToken);
        c.setRequestProperty("Prefer", "resolution=merge-duplicates,return=representation");
        c.setDoOutput(true);
        byte[] bytes = payload.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream out = c.getOutputStream()) { out.write(bytes); }
        int code = c.getResponseCode();
        String body = readBody(c, code);
        c.disconnect();
        if (code < 200 || code >= 300) throw new IllegalStateException("Settings save failed (" + code + "): " + body);
        JSONArray rows = new JSONArray(body);
        if (rows.length() == 0) throw new IllegalStateException("Backend did not return saved settings");
        return rows.getJSONObject(0);
    }

    private HttpURLConnection open(String path, String method, String token) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(projectUrl + path).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(15000);
        c.setReadTimeout(15000);
        c.setRequestProperty("apikey", publishableKey);
        c.setRequestProperty("Authorization", "Bearer " + token);
        c.setRequestProperty("Accept", "application/json");
        c.setRequestProperty("Content-Type", "application/json");
        return c;
    }

    private static void requireIdentity(String token, String userId) {
        if (token == null || token.trim().isEmpty() || userId == null
                || !userId.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) {
            throw new IllegalArgumentException("A valid ARTA session and user ID are required");
        }
    }

    private static JSONObject defaults(String userId) throws Exception {
        JSONObject o = new JSONObject();
        o.put("user_id", userId);
        o.put("notifications_enabled", true);
        o.put("read_receipts_enabled", true);
        o.put("show_online_status", true);
        o.put("allow_message_requests", true);
        return o;
    }

    private static String readBody(HttpURLConnection c, int code) throws Exception {
        InputStream in = code >= 200 && code < 400 ? c.getInputStream() : c.getErrorStream();
        if (in == null) return "";
        StringBuilder b = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) b.append(line);
        }
        return b.toString();
    }
}
