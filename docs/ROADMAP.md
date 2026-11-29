# ARTA implementation roadmap

## Milestone 0 — repository foundation
- [x] Create ARTA-Messenger repository.
- [x] Record product principles and technical architecture.
- [x] Record upstream and GPL-2.0 obligations.
- [ ] Pin the upstream Telegram Android source revision.
- [ ] Verify a clean upstream Android build.

## Milestone 1 — Android client baseline
- [ ] Import/fork the official Telegram Android client into the ARTA workspace.
- [ ] Build the unmodified client and document the exact toolchain.
- [ ] Apply ARTA app name, package identity, icons, and selected brand assets.
- [ ] Preserve upstream UI and interaction behavior.

## Milestone 2 — ARTA client boundary
- [ ] Define typed ARTA API contracts.
- [ ] Add authentication and device-session adapters.
- [ ] Add local persistence and synchronization boundaries.
- [ ] Add feature flags so unfinished services cannot be mistaken for working features.

## Milestone 3 — independent backend
- [ ] Design API and realtime protocol.
- [ ] Implement authentication, contacts, dialogs, and messages.
- [ ] Implement media, groups, channels, roles, and moderation.
- [ ] Implement push notifications and multi-device sync.
- [ ] Implement call signaling and media transport.

## Milestone 4 — production readiness
- [ ] Security and privacy review.
- [ ] Load, reliability, and abuse testing.
- [ ] GPL and third-party license compliance review.
- [ ] Automated Android builds, signing, and release process.

## Current truth

Only Milestone 0 documentation is committed at this point. No client source, backend, or APK has been delivered yet.
