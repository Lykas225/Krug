# Project notes

## Build / run
- Android (Kotlin + Jetpack Compose) + Supabase backend.
- No Gradle/Android SDK in this sandbox: APK builds run via GitHub Actions (workflow `.github/workflows/build.yml`), not locally. Version bump = edit `versionCode`/`versionName` in `app/build.gradle.kts`.
- Compose BOM 2025.01.00 (Material3 1.3.x) → `PullToRefreshBox` is available.

## UI conventions
- Main tabs (Chats/Family/Events/Gallery) each wrap their `LazyColumn` in `PullToRefreshBox`; local `isRefreshing` state + `delay(600)` so the indicator is visible.
- Empty states use the shared `NexoEmptyState` component (`ui/components/NexoComponents.kt`).
- Theme colors are mutable `NexoColors` state (Profile → Appearance re-colors live).
- Media panel (photo/video/docs/links tabs) lives in `ui/components/ChatExtras.kt` (`NexoMediaPanel`). `MessageKind` has TEXT/VOICE/PHOTO/FILE (no VIDEO type); video is sent as FILE (mime video/*).

## Base version
- Base is GitHub 1.0.23 (v1.0.23). Features from GitHub: translator (`data/Translator.kt`), chat wallpapers (`data/WallpaperStore.kt`, `ChatWallpaper.kt`, `ChatPrefs.wallpapers`), emoji panel (`EmojiPanel.kt`), folders (`ChatFolder`/`FolderDialog.kt`), chat info (`ChatInfoDialog.kt`), reactions (`ReactionGroup`), pins (`ChatMessage.isPinned`), mute (`ChatPrefs.mutedChats`).
- Reactions/pins/folders/mute/wallpapers are LOCAL-only (SharedPreferences via `ChatPrefs`), not synced to Supabase.

## Added on top of GitHub base (this session)
- `NexoEmptyState` + empty states on all 4 tabs.
- Pull-to-refresh (`PullToRefreshBox`) on Chats/Family/Events/Gallery; public `refreshChats()` added to ViewModel.
- Media panel button (📷) in chat top bar → `NexoMediaPanel`.
