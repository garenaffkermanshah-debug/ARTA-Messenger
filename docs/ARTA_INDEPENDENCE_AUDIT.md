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
3. An encrypted Android Keystore session store and session manager have now been added. They save the Supabase session using AES-GCM, refresh expiring access tokens, and support server sign-out. These classes are not yet connected to the UI and have not yet been built or tested.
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

Next: add automated tests/build verification for the isolated auth classes, configure the Supabase project URL and publishable key through a safe build configuration (never a service-role key), and design a separate ARTA sign-in entry point. The existing LaunchActivity and Telegram UserConfig/MTProto data model cannot simply be marked authenticated by a Supabase session. Do not replace the login routing until the app's ARTA user/session model and data layer are ready.


## Auth files added

- `android-client/TMessagesProj/src/main/java/org/arta/messenger/auth/ArtaAuthClient.java`: Supabase email OTP request, six-digit verification, refresh-token exchange, and server sign-out.
- `android-client/TMessagesProj/src/main/java/org/arta/messenger/auth/ArtaSessionStore.java`: AES-GCM encrypted session storage using an Android Keystore key.
- `android-client/TMessagesProj/src/main/java/org/arta/messenger/auth/ArtaAuthManager.java`: orchestration for OTP verification, local session persistence, expiry checks, refresh, and sign-out.

These are isolated building blocks only. They are not yet wired into `LaunchActivity` or any visible login screen, and no Android build or device test has been completed.

## Important workflow caution

The manual workflow `.github/workflows/import-telegram-android.yml` clones upstream source and runs `rsync --delete` into `android-client/`. Do not dispatch that workflow after ARTA-specific changes unless its overwrite behavior is intentionally revised; it could delete ARTA-specific files under that directory.


## Email login screen milestone

- Added `ArtaSupabaseConfig.java` with the Supabase project URL and client publishable key only. No service-role/secret key is included.
- Added `ArtaEmailLoginActivity.java`, a native Android email + six-digit OTP screen that invokes `ArtaAuthManager` off the UI thread.
- Registered the activity in the library manifest as non-exported. It is intentionally not the launcher and has not yet been connected to `LaunchActivity`.
- On successful verification the screen confirms that the encrypted Supabase session was stored. It does not yet enter the legacy chat UI, because that UI still expects Telegram's `UserConfig` and MTProto account state.
- The activity, manifest merge, and full Android project have not been built or device-tested in this environment.

## Current safe boundary

The ARTA email login flow now exists as an isolated, registered screen and can be wired into app navigation after the ARTA account/profile model and messaging repository replace the Telegram account assumptions. Do not treat successful Supabase authentication as proof that chat, contacts, push notifications, or media are already operational.


## ARTA profile foundation milestone

- Added `ArtaProfile.java` as a typed model for the user's own profile fields: Supabase user UUID, username, display name, avatar URL, and bio. It applies basic client-side length/format validation.
- Added `ArtaProfileRepository.java` for authenticated profile reads and updates through Supabase REST. It uses the verified user's UUID from the caller's session and sends the user's access token; database RLS remains the actual authorization boundary.
- Profile repository calls are synchronous and must be run on a worker thread.
- The profile classes are not yet wired to a profile screen. The current schema/policies have not been independently re-read from the live Supabase project in this step; in particular, username uniqueness and profile SELECT/UPDATE policies must be confirmed before treating profile editing as production-ready.
- No build or device test has been run.

## Next profile integration tasks

1. Read the authenticated Supabase session's nested `user.id` and pass that UUID with its access token to the profile repository.
2. Confirm the live `profiles` table columns, unique constraints, and RLS policies in Supabase.
3. Add a profile setup/edit screen and test with two distinct test accounts to verify users cannot read or modify each other's private data.


## Profile screen integration update — 2026-11-29

- Added `ArtaProfileActivity.java`: native black/bronze ARTA profile setup/editor for username, display name, bio, and optional avatar URL.
- Registered the profile activity as non-exported in `AndroidManifest.xml`.
- Updated `ArtaEmailLoginActivity` so successful OTP verification opens the profile screen.
- The profile activity obtains the Supabase session through `ArtaAuthManager.getValidSession()`, reads the nested `user.id`, and performs profile reads/updates on a worker thread.
- This remains an isolated flow. It is not the application launcher, and no APK build or device test has been completed.
- The profile update path expects the auth-user trigger to have created a row in `public.profiles`. If that trigger/policy is absent or the schema differs, saving will fail. Live Supabase constraints and RLS still require verification.
- Username uniqueness is not guaranteed by client-side validation; enforce it in the database, ideally case-insensitively, before production.

## Immediate next milestones

1. Verify the actual Supabase profile schema, trigger, unique username constraint, and RLS policies.
2. Add ARTA-owned conversation membership and message repositories with strict RLS checks.
3. Build and install a debug APK; fix compile/runtime issues before connecting ARTA auth to the main app launch flow.
4. Replace inherited Telegram network/session dependencies incrementally. Until then, the current chat interface is not yet using ARTA servers.


## Text messaging API foundation — 2026-11-29

- Added `ArtaMessagingRepository.java` with authenticated REST operations to load a bounded page of messages for a conversation and send a plain-text message.
- The repository uses the ARTA Supabase project endpoint and the signed-in user's access token; it does not call Telegram MTProto.
- The repository is not yet connected to a conversation list or chat screen. A conversation UUID must already exist.
- Security depends on correct database RLS policies for message SELECT/INSERT and conversation membership. In particular, INSERT must verify that `sender_id = auth.uid()` and that the caller is a member of the target conversation. The client-supplied sender id is not trusted.
- No live backend request, Gradle build, or Android device test has been performed.


## Settings UI preservation decision — 2026-11-29

The existing upstream-style settings screen is present at:
`android-client/TMessagesProj/src/main/java/org/telegram/ui/SettingsActivity.java`.

Verified implementation details:
- It is a `BaseFragment` using the existing `UniversalRecyclerView`, `UniversalAdapter`, `SettingCell`, action bar, avatar header, search UI, section headers, shadows, and native navigation transitions.
- Its primary rows already cover Account, Chat, Privacy & Security, Notifications, Data, Folders, Devices, Power Saving, and Language.
- Row taps open the existing dedicated fragments such as `UserInfoActivity`, `ThemeActivity`, `PrivacySettingsActivity`, `NotificationsSettingsActivity`, `DataSettingsActivity`, `FiltersSetupActivity`, `SessionsActivity`, `LiteModeSettingsActivity`, and `LanguageSelectActivity`.
- The same file also contains Telegram-specific premium, stars, wallet, business, FAQ, and support actions, and relies heavily on `UserConfig`, `MessagesController`, `ConnectionsManager`, and MTProto-backed state.

ARTA design decision:
1. Preserve this existing SettingsActivity and its native row/cell/navigation structure. Do not replace it with a custom dashboard, cards, charts, or a new Compose settings screen.
2. Keep the same familiar hierarchy and interaction model for all settings subpages.
3. Rebrand visible Telegram-only labels and remove or replace Telegram-only product rows only when their ARTA equivalents are defined.
4. Reconnect account, privacy, devices, notifications, and data actions to ARTA services in stages. Do not leave a row that appears functional while still calling Telegram MTProto.
5. Keep existing UI source intact while backend replacements are incomplete; avoid broad search-and-replace of Telegram package names or network classes.
6. This is a source-level design decision only. No settings code has been changed in this step, and no APK/build/device verification is claimed.


## ARTA settings backend foundation — 2026-11-29

- Added `supabase/migrations/20261129_arta_user_settings.sql`.
- The migration creates `public.user_settings` with per-user notification, read-receipt, online-visibility, and message-request preferences.
- RLS is enabled. SELECT/INSERT/UPDATE policies bind `user_id` to `auth.uid()`; authenticated grants are explicit. An update trigger maintains `updated_at`.
- Added `ArtaSettingsRepository.java` for authenticated read and upsert operations using the user's access token and UUID. Network methods must run off the UI thread.
- The migration has only been committed to GitHub. It has NOT been executed in the user's Supabase project, and the repository has not yet been wired into the visible settings screen.
- The current upstream `SettingsActivity.java` and its native row/cell/navigation structure remain unchanged. Its account/privacy/notification/data/devices subpages still contain Telegram-backed dependencies. Do not present them as ARTA-functional until each action is replaced and tested.
- Next: user runs the SQL migration in Supabase; then add ARTA-native subpage fragments that reuse the same native Telegram-style cells and navigation patterns, and route the corresponding existing settings rows to those fragments. Device/session management requires a trusted backend endpoint; do not expose Supabase admin credentials in the Android app.


## ARTA privacy and notification UI integration — 2026-11-29

- Added `ArtaAccountSettingsActivity.java`, a native `BaseFragment` subpage that reuses Telegram's `HeaderCell`, `TextCheckCell`, `ShadowSectionCell`, action bar, and navigation style.
- The page exposes four ARTA preferences: notifications, read receipts, online visibility, and message requests.
- It loads and saves through `ArtaAuthManager` and `ArtaSettingsRepository` on a single worker thread. It reads the authenticated UUID from `session.user.id`; the Supabase RLS policies remain the authorization boundary.
- Routed the existing SettingsActivity Privacy & Security row (id 3) and Notifications row (id 5) to this ARTA settings fragment. The existing top-level SettingsActivity layout and row design are preserved.
- The user confirmed the SQL migration ran successfully in Supabase without an error on 2026-11-29.
- This is source integration only. No Gradle build, APK installation, real OTP login, or live settings read/write test has been completed. Do not claim runtime success until those tests pass.
- The current implementation shows both privacy and notification controls in the same subpage. It does not yet replace Telegram-backed account, data, folders, devices, language, or other settings pages.
