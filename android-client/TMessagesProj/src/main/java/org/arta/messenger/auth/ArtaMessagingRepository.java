package org.arta.messenger.auth;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Minimal ARTA-owned text-message REST layer.
 * All calls must run off the UI thread. Supabase RLS must verify conversation
 * membership and sender identity; client-side checks are not a security boundary.
 */
public final class ArtaMessagingRepository {
    private static final int TIMEOUT_MS = 15000;
    private final String endpoint;
    private final String publishableKey;

    public ArtaMessagingRepository(String projectUrl, String publishableKey) {
        if (projectUrl == null || projectUrl.trim().isEmpty()
                || publishableKey == null || publishableKey.trim().isEmpty()) {
            throw new IllegalArgumentException("ARTA backend configuration is required");
        }
        String base = projectUrl.trim();
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        endpoint = base + "/rest/v1/messages";
        this.publishableKey = publishableKey.trim();
    }

    /** Loads newest messages first; RLS must restrict rows to conversation members. */
    public JSONArray getMessages(String accessToken, String conversationId, int limit)
            throws IOException {
        validate(accessToken, conversationId);
        int safeLimit = Math.max(1, Math.min(limit, 100));
        return request("GET", "?select=id,conversation_id,sender_id,body,message_type,media_url,created_at,edited_at,deleted_at"
                + "&conversation_id=eq." + conversationId
                + "&order=created_at.desc&limit=" + safeLimit, accessToken, null);
    }

    /** Sends a plain-text message as the currently authenticated user. */
    public JSONObject sendText(String accessToken, String userId,
                                String conversationId, String text) throws IOException {
        validate(accessToken, conversationId);
        if (userId == null || !userId.matches("[0-9a-fA-F-]{36}")) {
            throw new IllegalArgumentException("Invalid authenticated user id");
        }
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("Message cannot be empty");
        }
        if (text.length() > 10000) {
            throw new IllegalArgumentException("Message is too long");
        }
        JSONObject body = new JSONObject();
        try {
            body.put("conversation_id", conversationId);
            body.put("sender_id", userId);
            body.put("body", text.trim());
            body.put("message_type", "text");
        } catch (Exception e) {
            throw new IOException("Could not encode message", e);
        }
        JSONArray result = request("POST", "?select=id,conversation_id,sender_id,body,message_type,created_at",
                accessToken, body);
        if (result.length() == 0) throw new IOException("Message was not accepted by ARTA server");
        return result.optJSONObject(0);
    }

    private JSONArray request(String method, String query, String token, JSONObject body)
            throws IOException {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint + query).openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestProperty("apikey", publishableKey);
            connection.setRequestProperty("Authorization", "Bearer " + token);
            connection.setRequestProperty("Accept", "application/json");
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setRequestProperty("Prefer", "return=representation");
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream out = connection.getOutputStream()) { out.write(bytes); }
            }
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String response = read(stream);
            if (status < 200 || status >= 300) {
                String message = response;
                try { message = new JSONObject(response).optString("message", response); }
                catch (Exception ignored) { }
                throw new IOException("ARTA message API error (" + status + "): " + message);
            }
            return response.isEmpty() ? new JSONArray() : new JSONArray(response);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String read(InputStream stream) throws IOException {
        if (stream == null) return "";
        StringBuilder out = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) out.append(line);
        }
        return out.toString();
    }

    private static void validate(String token, String conversationId) {
        if (token == null || token.trim().isEmpty()) {
            throw new IllegalArgumentException("A signed-in ARTA session is required");
        }
        if (conversationId == null || !conversationId.matches("[0-9a-fA-F-]{36}")) {
            throw new IllegalArgumentException("Invalid conversation id");
        }
    }
}
