# ARTA technical architecture

## Goals

- Android-first client.
- Preserve Telegram Android's native UI and interaction patterns wherever feasible.
- Replace Telegram-specific account, transport, synchronization, and server dependencies with ARTA services.
- Isolate branding, configuration, and service integration so upstream changes can be reviewed and merged safely.

## Client layers

### 1. Presentation (upstream-derived)
Retain upstream Android screens, custom views, navigation, gestures, animations, message menus, settings, group/channel management screens, and call UI. Changes here should be limited to ARTA branding and unavoidable product differences.

### 2. ARTA domain contracts
Planned interfaces:
- AuthRepository
- ContactsRepository
- DialogsRepository
- MessagesRepository
- MediaRepository
- GroupsRepository
- ChannelsRepository
- CallsRepository
- SyncCoordinator

These are design contracts, not implemented classes yet.

### 3. Transport and persistence
A future ARTA SDK will own API transport, realtime connections, local database mapping, retry/offline queues, and synchronization. Do not embed server URLs, credentials, or protocol assumptions in presentation code.

### 4. Backend services
The backend must independently provide:
- account registration, authentication, sessions, and device management
- contacts and privacy controls
- one-to-one and group messaging
- edits, deletes, replies, forwards, reactions, and read states
- media upload, download, storage, and access control
- groups, channels, roles, permissions, and moderation
- push notifications and multi-device synchronization
- voice/video call signaling and media infrastructure

## Migration strategy

1. Pin an upstream Telegram Android commit and record its license/notices.
2. Build the unmodified upstream app first.
3. Add ARTA branding without changing behavior.
4. Map upstream UI actions to domain contracts behind adapters.
5. Replace Telegram-specific network/data implementations feature by feature.
6. Implement and test ARTA backend capabilities before enabling each production feature.
7. Maintain an upstream merge strategy and regression tests.

## Non-goals for the first milestone

- Do not claim a complete messenger or working backend.
- Do not ship an APK before a reproducible build and security review.
- Do not remove GPL or third-party license notices.
- Do not store production secrets in this repository.
