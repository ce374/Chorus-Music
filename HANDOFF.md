# :/W (SlashW) — slim Chorus fork — WORK IN PROGRESS

Fork: https://github.com/ce374/Chorus-Music (branch: main)
Local work copy: /home/z/my-project/SlashW (also zipped here)

## What is DONE
- Forked repo, all work committed and pushed to `main` of the fork (see git log there)
- App renamed: package `app.slashw.music`, app name ":/W", namespace/applicationId changed everywhere
- New app icon: blue circle bg (#2563EB), yellow triangle with ":/" — generated all densities + adaptive + monochrome
- Removed modules: betterlyrics, simpmusic, youlyplus, paxsenixlyrics, artistvideo, canvas,
  chorusmusiccanvas, applecanvas, unison, automation, seasonal, docs, fastlane, assets, changelog
- Removed deps: ffmpeg-kit, lottie, ucrop, kuromoji, tinypinyin, adaptive, browser
  (guava re-added temporarily — MediaController needs ListenableFuture)
- Trimmed features: lockscreen player, Discord, Last.fm, ListenBrainz, EQ, widgets, updater,
  stats/history screens, Spotify import, local media scanner, crash handler, seasonal icons,
  ringtone trimmer, canvas visualizers, ambient mode, login/account, browse/explore/home screens
- New UI written:
  - MainActivity rewritten: no bottom nav, search-first, SimpleMiniPlayer + SimplePlayer overlays
  - ui/navigation/SlashNavHost.kt: routes search_input, library, search/{query}, album, artist,
    online_playlist, local_playlist, settings, settings/storage
  - SearchScreen.kt rewritten (online only, no history)
  - OnlineSearchResult.kt rewritten: type tabs Songs/Albums/Artists/Playlists (merged), text-based rows
  - OnlineSearchViewModel.kt rewritten around SearchTab enum (playlists merges featured+community)
  - ui/player/SimplePlayer.kt: artwork, controls, queue list, lyrics (reuses Lyrics composable), sleep timer
  - ui/player/SimpleMiniPlayer.kt
  - settings/SettingsScreen.kt rewritten: dark mode, pure black, storage link
- Lyrics: registry trimmed to LrcLib/KuGou/Musixmatch/YouTubeSubtitle/YouTubeMusic (Genius removed with synced/ dir);
  ja/zh romanization no-op'd (kuromoji/pinyin jars removed)
- Downloads: NEW playback/SongDownloadService.kt — downloads MP4/AAC stream (AudioQuality.AAC added,
  YTPlayerUtils.findFormat prefers audio/mp4), embeds tags via NEW pure-Kotlin
  utils/Mp4TagWriter.kt (moov/udta/meta/ilst: title/artist/album/year/track/cover; stco/co64 patched),
  writes to SAF folder (ExportDirectoryUriKey) or public Music/WSL via MediaStore, progress notifications
- Room schemas dir renamed to match new package (app/schemas/app.slashw.music.db.InternalDatabase)
- AndroidManifest rewritten (minimal permissions/services), no more activity-aliases/widgets
- Android SDK installed at /home/z/android-sdk (platform-36, build-tools 36, platform-tools);
  gradle.properties tuned for 2-core/4GB machine

## What is NOT finished (compile loop was in progress)
Last state: `./gradlew :app:compileReleaseKotlin` — KSP/Room now passes; Kotlin errors remain.
Top error files and counts (from /tmp/gradle_compile.log, regenerate with the command below):
  playback/MusicService.kt (400 — structural damage from scripts/trim_musicservice.py; constants
    ROOT/SONG/ARTIST/ALBUM/PLAYLIST/SEARCH/SHUFFLE_ACTION/YOUTUBE_PLAYLIST already restored)
  ui/screens/library/LocalSongScreen.kt (99 — DELETE file, remove its route from nav)
  playback/MediaLibrarySessionCallback.kt (57 — unresolved MusicService.ROOT etc.; verify constants
    landed inside `companion object` of MusicService)
  ui/screens/playlist/TopPlaylistScreen.kt (53 — DELETE, stats-based)
  ui/component/PlaybackLogsDialog.kt (42 — DELETE)
  ui/menu/CsvColumnMappingDialog.kt (41 — DELETE)
  ui/component/Items.kt (30 — remove localmedia parts)
  ui/component/Lyrics.kt (27 — check references to removed stuff)
  viewmodels/LocalPlaylistViewModel.kt (19 — spotify refs partially stripped, recheck)
  ui/component/MetroLyrics.kt, ChorusMusicLyrics.kt (DELETE — unused alternative lyrics UIs)
  ui/component/RingtoneTrimmerDialog.kt (DELETE + remove uses in menus)
  menus: YouTubeSongMenu (LocalRingtoneViewModel refs), YouTubePlaylistMenu, SongMenu etc.
    — remove ringtone/localmedia/export-toggle refs; wire "Download" to SongDownloadService.start(...)
  SettingsScreen.kt (6), SimplePlayer.kt (5 — pluralStringResource import, ChorusSlider import),
  SongDownloadService.kt (5), OnlineSearchResult.kt (3), AlbumScreen.kt (5), ArtistViewModel (3), ArtistScreen/ArtistHero (3, canvas refs)
Also: StorageSettings.kt signature now (navController, scrollBehavior=null, ...) — compiles as called.
Batch-download wiring: AlbumMenu/PlaylistMenu should call SongDownloadService.start with all songs.
Strings: sweep remaining "Chorus" mentions in used strings (app_name already ":/W").

## Build commands
  export ANDROID_HOME=/home/z/android-sdk
  cd /home/z/my-project/SlashW
  ./gradlew :app:compileReleaseKotlin --no-daemon     # iterate until clean
  ./gradlew assembleRelease --no-daemon               # release APK (minify+R8 on)
Keystore: app/keystore/release.keystore with storepass/keypass "android", alias "release"
  (keytool -genkeypair -keystore app/keystore/release.keystore -alias release -storepass android
   -keypass android -keyalg RSA -keysize 2048 -validity 10000) — build.gradle auto-picks it up.
.github/workflows/android-build.yml needs rewrite: on push to main, JDK 21, ./gradlew assembleRelease,
upload artifact (no secrets needed since keystore is committed).

## Next steps
1. Continue the compile loop (delete/patch the files above).
2. Generate keystore, build release APK locally.
3. Update workflow, push to fork, run Actions build, deliver APK.
