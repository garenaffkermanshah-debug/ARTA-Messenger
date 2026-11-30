# CYRUS Messenger

Native Android messenger foundation built with Kotlin and Jetpack Compose.

## Current implementation
- Persian right-to-left phone sign-in experience
- Six-digit SMS OTP verification through Supabase Auth
- Resend OTP and sign-out actions
- Dark graphite and bronze visual identity
- GitHub Actions workflow to build a debug APK

## Supabase configuration
Add the following values to the root `gradle.properties` for local builds:

```properties
SUPABASE_URL=https://YOUR_PROJECT_ID.supabase.co
SUPABASE_ANON_KEY=YOUR_SUPABASE_PUBLISHABLE_OR_ANON_KEY
```

Never put a Supabase `service_role` or secret key in the Android app. For GitHub Actions, add repository Actions secrets named `SUPABASE_URL` and `SUPABASE_ANON_KEY`.

In Supabase:
1. Enable Phone authentication.
2. Configure a real SMS provider or a Send SMS Hook.
3. Set the OTP length to 6 digits and expiry to 300 seconds.
4. Test sending and verifying an OTP before public release.

The app uses the official Supabase phone OTP flow. SMS delivery will not work until the Supabase project and SMS provider are configured.

## Build
Run `gradle :app:assembleDebug`. GitHub Actions also runs this task on pushes to `main` and uploads `app-debug.apk` as a workflow artifact.

Minimum Android SDK: 26.
