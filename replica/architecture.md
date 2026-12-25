# Architecture: personal music player (a rebuild of Spotify's core music loop)

Date: 2026-12-25. Built from `recon.md` and `features.csv`. S-IDs and F-IDs
refer to `recon.md`. The app has no name yet; `/replica-brand` picks one.

**In one line:** a native Android app that plays the files on the phone, with
one SQLite database and no server, account or internet access.

## Stack

| layer | choice | why |
| --- | --- | --- |
| app | Kotlin, native Android | the hard part is background audio, and Android's own media library is made for it |
| UI | Jetpack Compose + Navigation | one language, little code for lists, sheets and drag gestures |
| playback | Media3: ExoPlayer in a `MediaLibraryService` | background play, notification, lock screen and headset buttons; the same service later serves Android Auto. Version 0.1 uses the simpler `MediaSessionService`; switch in 2a, with resume |
| music source | Android `MediaStore` | the system already scans files and reads tags; no parser of our own |
| database | SQLite through Room | typed queries, live updates to the UI, tested migrations |
| background work | coroutines; WorkManager for the daily cleanup | nothing needs an exact time |
| images | Coil | loads and caches covers |
| tests | JUnit for queue and scan logic; Room tests on the device | the queue is where bugs will hide |
| distribution | signed APK installed directly | personal use needs no store |
| **not used** | web, auth, payments, email, hosting, analytics | one user, one phone |

Why not Expo, this pack's mobile default: the player service would need custom
native code anyway, and an iOS version is not in scope.

Android versions: minimum 8.0 (API 26). The compile and target versions and
all library versions are pinned when the project is created.

**Permissions:** `READ_MEDIA_AUDIO` (Android 13+), `READ_EXTERNAL_STORAGE`
(up to 12), `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`. There is
no `INTERNET` permission, so the app cannot send anything out.

## Structure

One Gradle module, split by package:

```
data/      Room entities, DAOs, repositories
scan/      MediaStore -> database
player/    PlaybackService, QueueEngine (plain Kotlin, no Android imports)
ui/        one package per screen, plus shared components and theme
```

- The service is the only owner of the player. Screens talk to it through a
  `MediaController`, exactly as the lock screen does.
- **The app owns the queue, not ExoPlayer.** `QueueEngine` works out the play
  order (manual items, context, shuffle, repeat) and hands ExoPlayer the result.
  This keeps "Add to queue" and un-shuffle predictable, and testable without a phone.
- Screens send ids ("play album 12 from track 3"), never whole song lists.
  Large lists can exceed Android's limit on messages between processes.

## Schema

Tables: 16, in [`schema.sql`](schema.sql). It has been run against SQLite, with
the constraints and accent-insensitive search checked. Room will generate the
real tables; `schema.sql` is the reference. Room cannot declare `CHECK`
constraints, so either the first migration adds them or the repositories
enforce the same rules.

| group | tables | on rescan |
| --- | --- | --- |
| catalogue | artists, albums, tracks, track_artists, album_artists, track_search | updated from the files |
| your data | playlist_folders, playlists, playlist_items, liked_tracks, pins, play_events, recent_searches | never touched |
| player | queue_items, playback_state, settings | never touched |

Differences from the pack's Postgres defaults, all because this is one user's
on-device database:

- Integer keys instead of UUIDs, and UTC milliseconds instead of `timestamptz`.
- No owner columns. **Access rule: Android's app sandbox.** Other apps cannot
  open the database.
- `updated_at` only where something reads it.

Rules the database guarantees:

- A file is one track: unique on volume + folder + file name.
- A deleted file is flagged `is_missing`, so playlists survive its return.
- One row each in `playback_state` and `settings`.
- Clearing the queue cannot leave the player pointing at a deleted row.

## Internal API

There is no HTTP API. These are the calls the screens make. "Player" runs in the
service, "Repo" in the data layer. The only caller is the app itself, except
where system controls are noted.

| call | does | input | output | flow |
| --- | --- | --- | --- | --- |
| Repo `scanLibrary` | sync MediaStore into the catalogue | full or changes only | progress, then counts | F01 |
| Repo `search` | tracks, artists, albums, playlists | text | grouped results | F02 |
| Repo `recentSearches` | list, add, clear | text | list | F02 |
| Player `playContext` | build the queue and play | type, id, start track, shuffle | playing | F02, F03 |
| Player `playPause`, `next`, `previous`, `seekTo` | transport; also from system controls | position for seek | player state | F04 |
| Player `setShuffle` | reorder what is next, keep the current track | on or off | new queue | F04 |
| Player `setRepeat` | off, context, track | mode | player state | F04 |
| Player `addToQueue` | insert after existing manual items | track id | queue | F05 |
| Player `moveQueueItem`, `removeQueueItem`, `clearQueue` | edit what is next | item id, position | queue | F06 |
| Repo `createPlaylist`, `renamePlaylist` | create or rename | name | playlist | F07 |
| Repo `deletePlaylist`, `restorePlaylist` | soft delete and undo | playlist id | done | F07 |
| Repo `addToPlaylists` | append | track ids, playlist ids | which were already there | F08 |
| Repo `removeItem`, `moveItem` | edit order | item id, position | done | F09 |
| Repo `toggleLike` | like or unlike | track id | new state | F10 |
| Repo `library` | saved items | filter, sort, text | live list | F11 |
| Repo `setSaved`, `setPinned` | save, follow, pin | type, id, on or off | done | F11 |
| Repo `updateSettings` | sound and view options | changed fields | applied at once | F12 |
| Player `restore` | rebuild queue and position; also from system controls | none | paused, ready | F13 |
| Repo `exportBackup`, `importBackup` | user data to and from one JSON file | file chosen by the user | counts, unmatched tracks | should-have |

Webhooks: none, in or out.

| job | when | does |
| --- | --- | --- |
| library sync | app open, and when MediaStore reports a change | runs `scanLibrary` for changes, debounced |
| save position | every 5 seconds while playing, and on pause or skip | writes `playback_state` |
| cleanup | daily | purges playlists deleted more than 90 days ago |

## The parts that bite

- **Interruptions:** pause for calls and for unplugged headphones. ExoPlayer
  handles both, but only when switched on.
- **Battery savers:** some phone makers kill background apps. Test on your own
  phone with the screen off for 30 minutes.
- **Resume:** the service must save the queue itself; Android does not. After a
  restart, load the saved queue quickly or the system gives up.
- **Changing ids:** MediaStore ids can change, so files are matched by location.
  A moved or renamed file is matched by size, duration and title when exactly
  one missing track fits; otherwise it is a new track.
- **Removed SD card:** skip its files instead of marking them all missing.
- **Messy tags:** no artist becomes "Unknown artist", no title becomes the file
  name. "A feat. B" is not split, because guessing breaks real band names.
- **Races:** all queue changes run one at a time in the service; every reorder is
  one database transaction.
- **Large libraries:** insert in batches, page long lists. Target: 10,000 tracks
  without stutter.
- **Search:** matches the start of words and ignores accents, not the middle of words.
- **Crossfade:** needs two players overlapping, which clashes with gapless and
  complicates the notification. Built last, on its own.
- **Normalization:** needs loudness tags or an analysis pass over every file.
- **Equalizer:** the system effect differs per phone; hide S19 if it is missing.
- **Backup:** exports use file path plus title, artist and duration, so they still
  match on a new phone.
- **Signing key:** Android only updates an app signed with the same key. Lose it
  and you must uninstall, which deletes your playlists. **Never commit the key:
  this repository is public.**
- **Does not apply:** time zones beyond display, webhooks, rate limits,
  multi-tenancy, email. Deleting the app deletes its data.

## Build order

1. **Vertical slice (APK 0.1).** Grant access, see your songs, tap one, lock the
   phone, it keeps playing.
   Screens: S01, a plain songs list, mini player, S11 basic, S20.
   Tables: artists, albums, tracks, track_artists, album_artists.
   Calls: `scanLibrary`, `playContext`, transport.
2. **Must-haves**
   - 2a Player: shuffle, repeat, queue, resume. S11, S12, S14. `queue_items`,
     `playback_state`. F04-F06, F13.
   - 2b Browse and search: S03, S04, S09, S10. `track_search`. F02, F03.
   - 2c Playlists and likes: S05-S08, S15, S16. `playlists`, `playlist_items`,
     `liked_tracks`. F07-F11.
3. **Should-haves**
   - 3a Home and history: S02. `play_events`, `recent_searches`.
   - 3b Library polish: save, follow, pins, playlist sort. `pins`.
   - 3c Backup and restore, before you depend on the app daily.
   - 3d Sound: S17-S19, gapless, sleep timer, equalizer, normalization, then
     crossfade. `settings`.
4. **Could-haves:** folders, lyrics (S13), widget, Android Auto, the rest.
5. **Fixes** from `/replica-entrepreneur`, if you run it.
