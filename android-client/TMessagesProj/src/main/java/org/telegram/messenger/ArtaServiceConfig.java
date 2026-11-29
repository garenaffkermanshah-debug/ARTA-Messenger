/*
 * ARTA service configuration boundary.
 *
 * This file is an ARTA-owned integration point. It deliberately contains no
 * Telegram credentials, private keys, or guessed server addresses.
 *
 * Until ARTA's backend is deployed and its HTTPS base URL is configured,
 * the Android client must not pretend that ARTA accounts or messaging work.
 */
package org.telegram.messenger;

public final class ArtaServiceConfig {

    private ArtaServiceConfig() {
        // Utility class.
    }

    /**
     * Set this only after the ARTA backend is deployed and reachable over HTTPS.
     * Keep empty in source control until a real production endpoint exists.
     */
    public static final String API_BASE_URL = "";

    /**
     * ARTA's own service API is not implemented/deployed yet.
     * This guard prevents future integration code from accidentally treating
     * an empty endpoint as a working service.
     */
    public static boolean isBackendConfigured() {
        return API_BASE_URL != null
                && !API_BASE_URL.trim().isEmpty()
                && API_BASE_URL.startsWith("https://");
    }

    /**
     * Returns the configured ARTA API base URL, or throws while it is unset.
     */
    public static String requireApiBaseUrl() {
        if (!isBackendConfigured()) {
            throw new IllegalStateException(
                    "ARTA backend is not configured. Do not route requests to Telegram as a fallback."
            );
        }
        return API_BASE_URL;
    }
}
