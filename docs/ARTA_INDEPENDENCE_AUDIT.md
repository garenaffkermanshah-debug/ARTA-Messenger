# ARTA Messenger — Independence Audit

Date: 2026-11-29
Branch reviewed: `main`

## Scope

Read-only review of the repository's current Android client and project configuration. This document records verified findings; it does not claim that ARTA is already a functioning independent messenger.

## Verified repository state

- The Android project is under `android-client/` and uses Gradle Groovy files.
- The client contains Telegram Android package namespaces and build plugins, including `org.telegram.messenger`, `org.telegram.tgnet`, and Telegram-specific Gradle plugins.
- `android-client/TMessagesProj/build.gradle` configures the native Telegram networking module and its dependencies.
- `android-client/TMessagesProj/src/main/java/org/telegram/messenger/BuildVars.java` still defines Telegram-specific APP_ID and APP_HASH values, along with other upstream service identifiers.
- `android-client/TMessagesProj/src/main/java/org/telegram/ui/LoginActivity.java` is the inherited phone-number-based Telegram login screen; it is not yet ARTA's email OTP flow.
- `android-client/TMessagesProj/src/main/java/org/telegram/tgnet/ConnectionsManager.java` is the inherited Telegram MTProto connection manager. Adding a Supabase URL alone would not replace this transport.
- The root README describes the repository as an initial workspace and says no working messenger or APK is available yet.
- The project package identifier is configured as `com.arta.messenger` in `android-client/gradle.properties`.

## Consequences

1. Supabase Auth email OTP is not connected to the Android login UI yet.
2. The inherited Telegram login and MTProto transport must not be mistaken for ARTA-owned authentication or messaging.
3. The current Supabase database schema is only a starting point. Row-level security, membership creation, message permissions, media access, realtime delivery, and session lifecycle need dedicated review and tests before production use.
4. The repository has not been built or tested in this review environment. No claim is made that an APK can currently be produced.

## Safe implementation sequence

1. Keep the existing visual/client code intact while defining ARTA-owned interfaces.
2. Add an isolated ARTA authentication layer for Supabase email OTP (send code, verify code, persist/refresh session, sign out). The first isolated Java client for sending and verifying email OTP has now been added at `android-client/TMessagesProj/src/main/java/org/arta/messenger/auth/ArtaAuthClient.java`; it is not yet connected to the UI and does not yet persist or refresh sessions.
3. Review the new client and add secure session persistence/refresh and tests before replacing the inherited login entry flow; do not route ARTA users through Telegram phone authentication.
4. Implement ARTA conversation/message APIs and authorization against the existing Supabase schema; test RLS with separate users.
5. Replace Telegram MTProto-backed data operations incrementally with ARTA services. Do not merely change Telegram hostnames or credentials.
6. Remove or disable upstream Telegram-only features and identifiers as each dependency is replaced.
7. Build, install, and test on a real Android device before calling the app deployable.

## Security notes

- Never place Supabase secret/service-role keys, SMTP passwords, Resend keys, or other server secrets in Android source code or Git history.
- A Supabase publishable key is intended for client use, but it is safe only when database policies and authorization are correctly enforced.
- Any credential previously pasted into chat or committed publicly should be rotated.
- Keep upstream GPL-2.0 notices and satisfy source-distribution obligations for a distributed derivative.

## Next engineering task

Next: inspect app startup and login navigation, then implement secure session persistence/refresh and tests for the isolated ARTA Auth client. Only after that should the inherited phone-login entry flow be replaced. Do not modify the inherited Telegram connection manager as part of this auth step.
