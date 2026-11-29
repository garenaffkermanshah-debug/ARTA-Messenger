package org.arta.messenger.auth;

import org.json.JSONObject;

/** ARTA-owned public profile data for an authenticated Supabase user. */
public final class ArtaProfile {
    private final String id;
    private final String username;
    private final String displayName;
    private final String avatarUrl;
    private final String bio;

    public ArtaProfile(String id, String username, String displayName, String avatarUrl, String bio) {
        this.id = required(id, "User id");
        this.username = clean(username);
        this.displayName = clean(displayName);
        this.avatarUrl = clean(avatarUrl);
        this.bio = clean(bio);
        if (this.username.length() > 32) {
            throw new IllegalArgumentException("Username must be at most 32 characters");
        }
        if (!this.username.isEmpty() && !this.username.matches("[A-Za-z0-9_]{3,32}")) {
            throw new IllegalArgumentException("Username must contain 3-32 letters, numbers, or underscores");
        }
        if (this.displayName.length() > 64) {
            throw new IllegalArgumentException("Display name must be at most 64 characters");
        }
        if (this.avatarUrl.length() > 2048) {
            throw new IllegalArgumentException("Avatar URL is too long");
        }
        if (this.bio.length() > 160) {
            throw new IllegalArgumentException("Bio must be at most 160 characters");
        }
    }

    public String getId() { return id; }
    public String getUsername() { return username; }
    public String getDisplayName() { return displayName; }
    public String getAvatarUrl() { return avatarUrl; }
    public String getBio() { return bio; }

    JSONObject toJson() throws Exception {
        JSONObject json = new JSONObject();
        json.put("id", id);
        json.put("username", username.isEmpty() ? JSONObject.NULL : username);
        json.put("display_name", displayName.isEmpty() ? JSONObject.NULL : displayName);
        json.put("avatar_url", avatarUrl.isEmpty() ? JSONObject.NULL : avatarUrl);
        json.put("bio", bio.isEmpty() ? JSONObject.NULL : bio);
        return json;
    }

    static ArtaProfile fromJson(JSONObject json) {
        return new ArtaProfile(
                json.optString("id", ""),
                json.optString("username", ""),
                json.optString("display_name", ""),
                json.optString("avatar_url", ""),
                json.optString("bio", "")
        );
    }

    private static String required(String value, String label) {
        if (value == null || value.trim().isEmpty()) throw new IllegalArgumentException(label + " is required");
        return value.trim();
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
