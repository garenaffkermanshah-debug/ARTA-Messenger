# ARTA Service Migration

**Status:** Integration boundary added; backend migration not yet complete.

## What changed

Added `android-client/TMessagesProj/src/main/java/org/telegram/messenger/ArtaServiceConfig.java`.

This class is the ARTA-owned configuration boundary for the future native client integration. It:

- contains no Telegram API credentials or private secrets;
- does not guess or invent a server address;
- requires an HTTPS base URL before a future ARTA API caller can obtain it;
- fails closed when the backend URL is unset, rather than silently falling back to Telegram.

The base URL is intentionally empty until an actual ARTA backend exists.

## What has not changed

The current imported client still uses Telegram's MTProto networking stack and upstream BuildVars configuration for its existing Telegram functionality. The new configuration class is not yet wired into sign-in, chats, contacts, media, calls, notifications, or message synchronization.

This is intentional: changing the server URL alone cannot make Telegram's MTProto protocol speak to an unrelated ARTA backend. ARTA needs its own API contract, authentication, user/account model, message delivery, media storage, push notifications, and server implementation. A blind endpoint replacement would break the app and would not create an independent messenger.

## Next implementation stages

1. Specify the ARTA backend API: health, registration/login, sessions, contacts, conversations, messages, delivery/read receipts, uploads, and push tokens.
2. Deploy a development HTTPS backend and define its environment-specific base URL outside source control.
3. Add a dedicated ARTA HTTP client and authentication/session storage.
4. Implement a small end-to-end vertical slice (register, sign in, send/receive text message) behind an explicit feature boundary.
5. Migrate additional features in stages; retain the existing upstream client only as a temporary code/UI reference, not as ARTA's service infrastructure.

## Branding and visual constraints

The current Telegram-derived layouts, colors, theme resources, and interaction patterns remain unchanged. The ARTA service migration does not include a visual redesign.
