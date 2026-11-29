# ARTA Messenger

**Beyond Borders — فراتر از مرزها**

ARTA is an independent messaging platform. Its Android client aims to preserve Telegram Android's familiar interaction model while using ARTA-owned accounts, services, and infrastructure.

## Project status

This is the initial project workspace. It is not yet a working messenger and does not contain the Telegram Android source code.

## Product principles

- Preserve Telegram Android's existing navigation, chat list, conversation screen, gestures, message actions, settings, groups, channels, and call flows as closely as technically and legally possible.
- Use ARTA identity and branding: matte black, gold, and the selected Persepolis-inspired emblem.
- Build independent ARTA backend services. Production messaging must not depend on Telegram accounts, servers, or APIs.
- Support Persian and English.

## Planned architecture

1. **Android client:** adapt the official Telegram Android open-source client incrementally. Do not replace its UI with a mockup or a new Compose-only prototype.
2. **ARTA service layer:** define ARTA interfaces for authentication, contacts, conversations, messages, media, groups/channels, synchronization, push notifications, and calls.
3. **Backend:** implement ARTA-owned identity, message delivery, media storage, permissions, and realtime services.
4. **Build and release:** add reproducible Android builds and CI after upstream client integration.

## Licensing and technical note

The official Telegram Android repository is a client application, not Telegram's server implementation. Reusing the client does not provide an independent backend. The upstream project is licensed under GPL-2.0; derivative distributions must comply with that license and preserve required notices and source-code obligations. Review all upstream and third-party licenses before release.

## Upstream client

- https://github.com/TelegramMessenger/Telegram-Android
- https://github.com/TelegramMessenger/Telegram-Android/blob/master/README.md

## Current milestone

Establish the architecture and integration plan before importing and modifying the upstream Android client. No APK or functioning messaging service is available yet.
