package org.arta.messenger.auth;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Encrypted local storage for the Supabase session.
 *
 * The refresh token is a bearer credential. This class encrypts the session
 * with an AES-256-GCM key held by Android Keystore (API 23+). Never back up
 * or log the plaintext session JSON.
 */
public final class ArtaSessionStore {
    private static final String PREFS = "arta_secure_session";
    private static final String SESSION_KEY = "encrypted_session";
    private static final String KEY_ALIAS = "arta.supabase.session.v1";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;

    private ArtaSessionStore() {
    }

    public static synchronized void saveSession(Context context, JSONObject session) throws Exception {
        if (context == null || session == null
                || session.optString("access_token").isEmpty()
                || session.optString("refresh_token").isEmpty()) {
            throw new IllegalArgumentException("A valid Supabase session is required");
        }
        byte[] iv = new byte[IV_LENGTH];
        new SecureRandom().nextBytes(iv);

        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(TAG_LENGTH_BITS, iv));
        byte[] encrypted = cipher.doFinal(session.toString().getBytes(StandardCharsets.UTF_8));

        String packed = Base64.encodeToString(iv, Base64.NO_WRAP) + ":"
                + Base64.encodeToString(encrypted, Base64.NO_WRAP);
        preferences(context).edit().putString(SESSION_KEY, packed).apply();
    }

    public static synchronized JSONObject readSession(Context context) {
        String packed = preferences(context).getString(SESSION_KEY, null);
        if (packed == null) return null;

        try {
            int separator = packed.indexOf(':');
            if (separator <= 0 || separator == packed.length() - 1) {
                clearSession(context);
                return null;
            }
            byte[] iv = Base64.decode(packed.substring(0, separator), Base64.NO_WRAP);
            byte[] encrypted = Base64.decode(packed.substring(separator + 1), Base64.NO_WRAP);
            if (iv.length != IV_LENGTH) {
                clearSession(context);
                return null;
            }

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] plaintext = cipher.doFinal(encrypted);
            return new JSONObject(new String(plaintext, StandardCharsets.UTF_8));
        } catch (Exception e) {
            // If the keystore key was invalidated or data was tampered with,
            // fail closed and require the user to sign in again.
            clearSession(context);
            return null;
        }
    }

    public static synchronized void clearSession(Context context) {
        preferences(context).edit().remove(SESSION_KEY).apply();
    }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static SecretKey getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        java.security.Key existing = keyStore.getKey(KEY_ALIAS, null);
        if (existing instanceof SecretKey) {
            return (SecretKey) existing;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            throw new IllegalStateException("Android Keystore AES-GCM requires Android 6.0 or newer");
        }

        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build();
        generator.init(spec);
        return generator.generateKey();
    }
}
