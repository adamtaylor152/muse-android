# Muse 360 for Android & Tablets

Native Kotlin / Jetpack Compose Material 3 media management companion app for [Muse 360](https://github.com/adamtaylor152/muse) — covering **Movies, TV Shows, Discover & Household Requests, Live Download Queue, Upcoming Calendar, Dropping Today Alerts, and System Health**.

> Looking for the dedicated lossless music streaming, Android Auto, and Wear OS app? See [`adamtaylor152/muse-music-android`](https://github.com/adamtaylor152/muse-music-android) — kept cleanly separate from media management per ADR-009.

## Architecture

- **Pure Native Kotlin + Jetpack Compose Material 3** (Android API 26+, adaptive phone & tablet navigation).
- **Gradle Multi-Module Design:**
  - `:core:playback` — sign-in, the one connection to the server, and the [Muse Playback API](https://github.com/adamtaylor152/muse/blob/main/docs/API.md) client (browse, play, report), tested against recorded answers in `fixtures/playback`. Nothing in it finds or acquires titles.
  - `:core:model` — `kotlinx.serialization` DTOs matching Muse 360's REST API, `PairingUriParser`, and golden contract tests (`fixtures/*.json`).
  - `:core:network` — `Muse360ApiClient` for library management and requests, on the connection from `:core:playback`, and Cloudflare R2 Edge 2.0 WebP artwork URL rewriting.
  - `:app` — Tri-Media Lens Obsidian Material 3 UI with Coil 3 artwork loading.

## Milestone 1 Capabilities

1. **Dual LAN/WAN Discovery & Pairing:** Auto-discovers your Muse 360 server (`GET /api/v1/music/discovery`), supports single-use QR pairing codes (`muse360://pair?...`) or local username/password sign-in.
2. **Home Cinema Dashboard:** Live server route pill, library/queue/request KPIs, **Dropping Today** release alerts, live download progress cards, and recently added Movie & TV poster rails.
3. **Movies & TV Library + Title Detail:** Poster grid with search and status filters (`Available`, `Wanted`), plus Title Detail modal with synopsis, monitoring toggle, one-tap indexer search, files on disk, and episode status.
4. **Discover & Household Requests:** Live TMDB multi-search and trending shelves with one-tap **Add** or **Request**, plus household requests with `+1` upvote and Admin **Approve / Decline**.
5. **Live Activity Queue, Calendar & System Health:** Real-time download progress with Retry/Remove, upcoming release calendar, disk storage runway bars, indexers/clients status, and background task triggers.

## Building & Testing Locally

```bash
# Run Kotlin unit & golden contract tests
./gradlew :core:playback:test :core:model:test :core:network:test

# Assemble Debug APK
./gradlew :app:assembleDebug
```

## License

[PolyForm Noncommercial License 1.0.0](./LICENSE)
