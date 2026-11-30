# CYRUS Messenger

Native Android messenger foundation built with Kotlin and Jetpack Compose.

## Current implementation
- Persian right-to-left email sign-in experience
- Six-digit email OTP verification through Supabase Auth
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
1. Enable Email authentication.
2. In Authentication > Email Templates, edit the Magic Link template to show the one-time token using `{{ .Token }}` instead of only the confirmation URL. The app expects a numeric email OTP, not a clickable magic link.
3. Set the email OTP length to 6 digits and expiry to 300 seconds.
4. Configure SMTP for reliable email delivery (the default provider may have sending limits).
5. Test sending and verifying an OTP before public release.

The app uses Supabase passwordless Email OTP. Email delivery will not work until the Supabase project, email template, and SMTP settings are configured.

## Build
Run `gradle :app:assembleDebug`. GitHub Actions also runs this task on pushes to `main` and uploads `app-debug.apk` as a workflow artifact.

Minimum Android SDK: 26.
