package org.arta.messenger.auth;

import org.json.JSONArray;
import org.json.JSONException;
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
 * REST access to the signed-in user's ARTA profile.
 * Calls must run on a worker thread. Supabase RLS remains the authority:
 * this repository never accepts a user id for writes from the caller.
 */
public final class ArtaProfileRepository {
    private static final int TIMEOUT_MS = 15000;
    private final String baseUrl;
    private final String publishableKey;

    public ArtaProfileRepository(String projectUrl, String publishableKey) {
        if (projectUrl == null || projectUrl.trim().isEmpty()
                || publishableKey == null || publishableKey.trim().isEmpty()) {
            throw new IllegalArgumentException("Supabase client configuration is required");
        }
        String url = projectUrl.trim();
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        this.baseUrl = url + "/rest/v1/profiles";
        this.publishableKey = publishableKey.trim();
    }

    /** Fetches the profile belonging to the authenticated user. */
    public ArtaProfile getMyProfile(String accessToken, String userId) throws IOException {
        validateCredentials(accessToken, userId);
        String query = "?id=eq." + userId + "&select=id,username,display_name,avatar_url,bio";
        JSONArray rows = request("GET", query, accessToken, null);
        if (rows.length() == 0) return null;
        return parseProfile(rows);
    }

    /**
     * Updates only the current authenticated user's profile row.
     * The id is fixed to the user id from the verified Supabase session.
     */
    public ArtaProfile updateMyProfile(String accessToken, String userId,
                                       String username, String displayName,
                                       String avatarUrl, String bio) throws IOException {
        validateCredentials(accessToken, userId);
        final ArtaProfile profile;
        try {
            profile = new ArtaProfile(userId, username, displayName, avatarUrl, bio);
        } catch (IllegalArgumentException e) {
            throw e;
        }
        JSONArray rows = request("PATCH", "?id=eq." + userId
                + "&select=id,username,display_name,avatar_url,bio",
                accessToken, profileToJson(profile));
        if (rows.length() == 0) {
            throw new IOException("Profile was not updated. Check that the profile row exists and RLS permits owner updates.");
        }
        return ArtaProfile.fromJson(rows.getJSONObject(0));
    }

    private JSONArray request(String method, String query, String accessToken,
                              JSONObject body) throws IOException {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(baseUrl + query).openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestProperty("apikey", publishableKey);
            connection.setRequestProperty("Authorization", "Bearer " + accessToken);
            connection.setRequestProperty("Accept", "application/json");
            if ("PATCH".equals(method)) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setRequestProperty("Prefer", "return=representation");
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(bytes);
                }
            }

            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String response = readFully(stream);
            if (status < 200 || status >= 300) {
                String message = response;
                try {
                    JSONObject error = new JSONObject(response);
                    message = error.optString("message",
                            error.optString("details", error.optString("hint", "Profile request failed")));
                } catch (Exception ignored) {
                    // Keep the response body as a diagnostic if it is not JSON.
                }
                throw new IOException("Supabase profile error (" + status + "): " + message);
            }
            try {
                return response.isEmpty() ? new JSONArray() : new JSONArray(response);
            } catch (JSONException e) {
                throw new IOException("Invalid JSON returned by Supabase profile endpoint", e);
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static ArtaProfile parseProfile(JSONArray rows) throws IOException {
        try {
            return ArtaProfile.fromJson(rows.getJSONObject(0));
        } catch (JSONException e) {
            throw new IOException("Invalid profile data returned by Supabase", e);
        }
    }

    private static JSONObject profileToJson(ArtaProfile profile) throws IOException {
        try {
            return profile.toJson();
        } catch (Exception e) {
            throw new IOException("Could not encode ARTA profile", e);
        }
    }

    private static String readFully(InputStream stream) throws IOException {
        if (stream == null) return "";
        StringBuilder result = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) result.append(line);
        }
        return result.toString();
    }

    private static void validateCredentials(String accessToken, String userId) {
        if (accessToken == null || accessToken.trim().isEmpty()
                || userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("A verified user session is required");
        }
        if (!userId.matches("[0-9a-fA-F-]{36}")) {
            throw new IllegalArgumentException("Invalid Supabase user id");
        }
    }
}
