package org.arta.messenger.auth;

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
import java.util.regex.Pattern;

/**
 * Minimal ARTA email-OTP client for Supabase Auth.
 *
 * Call these methods from a background thread. Never pass a Supabase
 * secret/service-role key here; the client accepts only a publishable key.
 * The returned verify response contains access/refresh tokens and must be
 * stored and refreshed securely by the session layer before production use.
 */
public final class ArtaAuthClient {
    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 15000;
    private static final Pattern SIX_DIGIT_OTP = Pattern.compile("^[0-9]{6}$");

    private final String projectUrl;
    private final String publishableKey;

    public ArtaAuthClient(String projectUrl, String publishableKey) {
        if (projectUrl == null || projectUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("Supabase project URL is required");
        }
        if (publishableKey == null || publishableKey.trim().isEmpty()) {
            throw new IllegalArgumentException("Supabase publishable key is required");
        }
        this.projectUrl = trimTrailingSlash(projectUrl.trim());
        this.publishableKey = publishableKey.trim();
    }

    /** Sends an email OTP. Supabase's Magic Link template must contain {{ .Token }}. */
    public JSONObject sendEmailOtp(String email) throws IOException {
        validateEmail(email);
        JSONObject body = new JSONObject();
        try {
            body.put("email", email.trim());
            body.put("create_user", true);
        } catch (Exception e) {
            throw new IOException("Could not prepare OTP request", e);
        }
        return post("/auth/v1/otp", body);
    }

    /** Verifies a six-digit email OTP and returns the Supabase session JSON. */
    public JSONObject verifyEmailOtp(String email, String token) throws IOException {
        validateEmail(email);
        if (token == null || !SIX_DIGIT_OTP.matcher(token.trim()).matches()) {
            throw new IllegalArgumentException("The verification code must contain exactly six digits");
        }
        JSONObject body = new JSONObject();
        try {
            body.put("email", email.trim());
            body.put("token", token.trim());
            body.put("type", "email");
        } catch (Exception e) {
            throw new IOException("Could not prepare OTP verification", e);
        }
        return post("/auth/v1/verify", body);
    }

    /** Refreshes a Supabase session using its refresh token. */
    public JSONObject refreshSession(String refreshToken) throws IOException {
        if (refreshToken == null || refreshToken.trim().isEmpty()) {
            throw new IllegalArgumentException("A refresh token is required");
        }
        JSONObject body = new JSONObject();
        try {
            body.put("refresh_token", refreshToken.trim());
        } catch (Exception e) {
            throw new IOException("Could not prepare session refresh", e);
        }
        return post("/auth/v1/token?grant_type=refresh_token", body);
    }

    /** Signs out the current Supabase session on the server. */
    public void signOut(String accessToken) throws IOException {
        if (accessToken == null || accessToken.trim().isEmpty()) {
            throw new IllegalArgumentException("An access token is required");
        }
        post("/auth/v1/logout", new JSONObject(), accessToken.trim());
    }

    private JSONObject post(String path, JSONObject body) throws IOException {
        return post(path, body, null);
    }

    private JSONObject post(String path, JSONObject body, String bearerToken) throws IOException {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(projectUrl + path);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setDoOutput(true);
            connection.setRequestProperty("apikey", publishableKey);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");
            if (bearerToken != null) {
                connection.setRequestProperty("Authorization", "Bearer " + bearerToken);
            }

            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(payload.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(payload);
            }

            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String response = readFully(stream);
            JSONObject json;
            try {
                json = response.isEmpty() ? new JSONObject() : new JSONObject(response);
            } catch (JSONException e) {
                throw new IOException("Invalid JSON response from Supabase Auth", e);
            }
            if (status < 200 || status >= 300) {
                String message = json.optString("msg",
                        json.optString("message", json.optString("error_description",
                                json.optString("error", "Supabase Auth request failed"))));
                throw new AuthException(status, message);
            }
            return json;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static String readFully(InputStream stream) throws IOException {
        if (stream == null) return "";
        StringBuilder result = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                result.append(line);
            }
        }
        return result.toString();
    }

    private static void validateEmail(String email) {
        if (email == null || email.trim().isEmpty() || !android.util.Patterns.EMAIL_ADDRESS
                .matcher(email.trim()).matches()) {
            throw new IllegalArgumentException("A valid email address is required");
        }
    }

    private static String trimTrailingSlash(String value) {
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }

    public static final class AuthException extends IOException {
        private final int statusCode;

        AuthException(int statusCode, String message) {
            super(message);
            this.statusCode = statusCode;
        }

        public int getStatusCode() {
            return statusCode;
        }
    }
}
