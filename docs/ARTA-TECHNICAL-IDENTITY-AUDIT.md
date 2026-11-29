# ARTA Technical Identity Audit

**Date:** 2026-11-29  
**Scope:** Inspection of the imported Android client and first safe application-ID migration. The base Android application ID was changed to `com.arta.messenger`; source namespaces, Java/Kotlin packages, credentials, colors, and runtime behavior were left unchanged.

## Executive summary

The Android client currently remains a Telegram Android codebase with ARTA display-name and selected visible-label changes. Its technical identity and service configuration have not yet been converted into ARTA-owned values. A global replacement of `org.telegram` would be unsafe because the package namespace is used by Java/Kotlin classes, manifest component declarations, build modules, and integrations.

## Findings

### 1. Application ID

- `android-client/gradle.properties` now defines `APP_PACKAGE=com.arta.messenger` (updated 2026-11-29).
- `TMessagesProj_App/build.gradle`, `TMessagesProj_AppHuawei/build.gradle`, `TMessagesProj_AppStandalone/build.gradle`, and `TMessagesProj_AppHockeyApp/build.gradle` assign `defaultConfig.applicationId = APP_PACKAGE`.
- The regular app debug build adds the suffix `.beta`.
- The standalone app adds `.web` in its debug and standalone build types.
- The HockeyApp variants add `.beta`.

**Change applied:** the production/base application ID is now `com.arta.messenger`. Build variants that add suffixes remain distinct: regular debug/HockeyApp variants use `.beta`, and standalone variants use `.web` where configured. The resulting IDs therefore include `com.arta.messenger.beta` and `com.arta.messenger.web` for those variants.

**Impact:** Android treats the new package as a separate app from `org.telegram.messenger`; it will install separately rather than update an existing Telegram installation. The Android namespace and Java/Kotlin package names remain upstream names for now.

### 2. Android namespace and Java package

- `TMessagesProj/build.gradle` declares namespace `org.telegram.messenger`.
- The application modules declare namespaces including `org.telegram.messenger.regular`, `org.telegram.messenger.huawei`, and `org.telegram.messenger.web`.
- The main manifest declares Telegram-namespaced application and component classes, including `org.telegram.messenger.ApplicationLoader` and `org.telegram.ui.LaunchActivity`.
- The source file `TMessagesProj/src/main/java/org/telegram/messenger/BuildVars.java` is in package `org.telegram.messenger`.

**Impact:** namespace/package migration is a broad source-code refactor, not a cosmetic rename. It must include source directories, imports, manifest component names, generated BuildConfig references, resource references, and build scripts. Do not globally search-and-replace this yet.

### 3. Upstream service and credential configuration

The inspected `BuildVars.java` still contains upstream Telegram client configuration, including an API ID/hash, a SafetyNet key, a Google OAuth client ID, and Telegram Play Store URL. These are not ARTA-owned service settings.

**Impact:** ARTA needs its own approved app credentials and service configuration. The existing values must not be presented as ARTA credentials or used as proof that ARTA has an independent backend. Avoid copying or publishing any private credentials. Public client identifiers are not substitutes for backend authentication or security controls.

### 4. Firebase configuration

- Firebase messaging and app-indexing dependencies are present in `TMessagesProj/build.gradle`.
- Google Services Gradle plugin is applied in the app modules.
- The expected `google-services.json` was not found at either `android-client/TMessagesProj/google-services.json` or `android-client/TMessagesProj_App/google-services.json` during this audit.

**Impact:** Firebase-dependent builds or push-notification setup may require an ARTA Firebase project and its matching configuration file. This audit did not establish whether a configuration file exists elsewhere in the repository.

### 5. Build and version details

- Gradle wrapper: 8.13.
- Android Gradle Plugin: 8.13.2.
- Compile SDK / Build Tools: 36 / 36.0.0.
- NDK: 27.2.12479018.
- Minimum SDK: 23.
- The checked `gradle.properties` reports version name `13.2.2` and version code `7303`.

These values describe the current imported upstream build configuration; they are not yet an ARTA release configuration.

### 6. Display branding

The user-visible app name and selected visible labels were previously changed to ARTA. This audit did not change app colors, theme resources, layout styling, or Telegram-like interaction design.

## Recommended safe sequence

1. Base production application ID has been set to `com.arta.messenger`; verify all build variants and Google/Firebase configuration against their resulting package IDs.
2. Create ARTA-owned API/backend configuration and Firebase project, if Firebase push notifications are intended.
3. Introduce an ARTA service/configuration layer so the client no longer assumes Telegram's production services.
4. Only then plan the package/namespace migration as a dedicated change with a build check.
5. Keep the current Telegram-derived visual styling unchanged unless the owner explicitly requests a redesign.

## Not done in this audit

- Base application ID changed from `org.telegram.messenger` to `com.arta.messenger`.
- No Android namespace, Java/Kotlin package, API ID/hash, OAuth client ID, Firebase configuration, or server endpoint was changed.
- No APK was built or tested.
- No independent ARTA messaging backend, account system, database, or push-notification service has been implemented.
- No claim is made that the current client can sign in to ARTA servers.

## Files inspected

- `android-client/gradle.properties`
- `android-client/TMessagesProj/build.gradle`
- `android-client/TMessagesProj_App/build.gradle`
- `android-client/TMessagesProj_AppHuawei/build.gradle`
- `android-client/TMessagesProj_AppStandalone/build.gradle`
- `android-client/TMessagesProj_AppHockeyApp/build.gradle`
- `android-client/TMessagesProj/src/main/AndroidManifest.xml`
- `android-client/TMessagesProj_App/src/main/AndroidManifest.xml`
- `android-client/TMessagesProj/src/main/java/org/telegram/messenger/BuildVars.java`
- `android-client/gradle/wrapper/gradle-wrapper.properties`
