# Recon map: Spotify (Android)

Scope: the core music loop: library, search, album/artist/playlist pages, player, queue, playlists
For: personal use, playing the user's own music collection
Date: 2026-12-25

**How to read this map.** Evidence tags: **[D]** documented on a public page
read for this map. **[N]** reported in a web search summary, page not opened.
**[A]** assumed from general knowledge of the app; check it in the app before
building. No screenshots were captured and the app itself was not opened, so
**every layout, component and "states" entry is [A] unless tagged otherwise.**

**The big difference from the original.** Spotify streams a licensed catalogue.
Yours plays files already on the phone. Scanning and tag reading replace the
catalogue, and accounts, downloads and billing disappear.

## Sources

| # | source | URL | notes |
| --- | --- | --- | --- |
| 1 | Play Store listing | https://play.google.com/store/apps/details?id=com.spotify.music | text read; screenshots not viewed. 4.3 stars, 1B+ downloads, updated 2026-12-15 |
| 2 | Help: Play Queue | https://support.spotify.com/us/article/play-queue/ | |
| 3 | Help: Create and edit playlists | https://support.spotify.com/us/article/create-playlists/ | |
| 4 | Help: Playlist folders | https://support.spotify.com/us/article/playlist-folders/ | |
| 5 | Help: Save and recover playlists | https://support.spotify.com/us/article/save-recover-playlists/ | |
| 6 | Help: Your Library | https://support.spotify.com/us/article/your-library/ | |
| 7 | Help: Sort and filter | https://support.spotify.com/us/article/sort-and-filter/ | |
| 8 | Help: Search | https://support.spotify.com/us/article/search/ | |
| 9 | Help: Local files | https://support.spotify.com/us/article/local-files/ | closest thing to your version |
| 10 | Help: Track transitions | https://support.spotify.com/us/article/tracks-transitions/ | |
| 11 | Help: Shuffle | https://support.spotify.com/us/article/shuffle-play/ | |
| 12 | Help: Equalizer | https://support.spotify.com/us/article/equalizer/ | |
| 13 | Help: Volume normalization | https://support.spotify.com/us/article/volume-normalization/ | |
| 14 | Help: Lyrics | https://support.spotify.com/us/article/lyrics/ | |
| 15 | Help: Offline, Audio quality | https://support.spotify.com/us/article/listen-offline/ , https://support.spotify.com/us/article/audio-quality/ | not needed for local files |
| 16 | Premium page (US) | https://www.spotify.com/us/premium/ | Individual $12.99/month |
| 17 | Public API docs: track, playlist, playback | https://developer.spotify.com/documentation/web-api/reference/get-track | data model evidence |
| 18 | Newsroom, May 2026 | https://newsroom.spotify.com/2026-05-28/playlist-folders-mobile-queue-controls-updates/ | [N] |
| 19 | User Guidelines | https://www.spotify.com/us/legal/user-guidelines/ | see Terms |
| 20 | Developer Terms | https://developer.spotify.com/terms | see Terms |
| 21 | Android: shared media | https://developer.android.com/training/data-storage/shared/media | for the build |
| 22 | Android: background playback | https://developer.android.com/media/media3/session/background-playback | for the build |

The sleep timer help URL returned no article text; that feature rests on source 18's search summary.

## Terms

Not legal advice.

- The User Guidelines bar reverse-engineering, decompiling, "ripping", and
  importing local files you have no right to copy. This map uses public pages
  only. Do not decompile the app, and do not fill your library with ripped
  Spotify audio.
- They also bar "crawling" or "scraping", "whether manually or by automated
  means". This clause was found after public pages (sources 1-17, 19-20)
  had been requested by a script, in one short pass. Requests to Spotify's sites
  stopped there. Read further pages yourself in a browser.
- The API docs say Spotify content may not be downloaded and visual content is
  subject to attribution rules. Do not use the API as a source of cover art.
- No clause against building a similar product was found by keyword search of
  the two documents. The full Terms of Use were not read.

## Core loop

Pick something from your library, it plays at once, and it keeps playing while
you do something else.

What the original charges for [D]: no ads, any-order play, unlimited skips,
offline listening, lossless. Your own files give you all five by default.

## Screens

| ID | screen | route / how to reach | purpose | key components | states to cover |
| --- | --- | --- | --- | --- | --- |
| S01 | Library setup | first run (original: profile picture > Settings and privacy > Apps and devices > Local audio files [D]) | get file access and scan | explainer, permission prompt, progress | not asked, denied, scanning, done, no music found |
| S02 | Home | bottom nav | jump back in | shortcut grid, horizontal rows | first run (no history), filled |
| S03 | Search | bottom nav | find or browse | search field, genre tiles, recent searches | idle, no recents |
| S04 | Search results | type in S03 | mixed results | filter chips, track and entity rows | typing, results, no results |
| S05 | Your Library | bottom nav [D] | everything saved | filter chips, sort, grid/list toggle, pins, search [D] | empty, filled, filtered to none |
| S06 | Liked Songs | S05 > Playlists [D] | all liked tracks | header, play, shuffle, filters [D] | empty, filled |
| S07 | Playlist | S05, S02, S04 | play and manage a playlist | cover, play, shuffle, Add, Edit [D], pull-down search and sort [D] | empty, filled, file missing |
| S08 | Edit playlist | S07 > Edit [D] | remove and reorder | remove button, drag handle [D] | unchanged, changed, empty |
| S09 | Album | S04, S05, track menu | play an album in order | cover, year, numbered tracks, save | filled, multi-disc, no cover |
| S10 | Artist | S04, S05, track menu | an artist's music | songs, albums, follow [D] | filled, single album, unknown artist |
| S11 | Now Playing | tap the bar [D] | control playback | cover, seek bar, transport, shuffle, repeat, like, queue button [D] | playing, paused, no cover, file error |
| S12 | Queue | S11 > queue button [D] | see and change what is next | drag, swipe to remove, Clear [D] | empty, manual items, context only |
| S13 | Lyrics | scroll down in S11, tap for full screen [D] | follow along | synced lines | synced, unsynced, none |
| S14 | Track menu | three dots on a track [D] | act on a track | sheet: add to queue, add to playlist [D], go to album/artist | liked, not liked |
| S15 | Add to playlist | S14 > Add to Playlist [D] | pick playlists | playlist list, new playlist, Done [D] | no playlists, already added |
| S16 | Create playlist | Create > Playlist [D] | name it | text field, Create [D] | empty name, filled |
| S17 | Settings | profile picture > Settings and privacy [D] | preferences | section list | default |
| S18 | Playback settings | S17 > Playback [D] | crossfade, gapless, normalization, equalizer [D] | sliders, switches | each on and off |
| S19 | Equalizer | S18 > Equalizer [D] | shape the sound | presets, draggable points [D] | off, preset, custom, unsupported |
| S20 | System controls | notification, lock screen | control from outside the app | art, transport, seek | playing, paused, dismissed |

Spotify is reported to be testing a redesigned library with a four-column pins
grid (December 2026) [N]. Build the current version.

## Flows

Click counts start from the first screen listed and are counted from the
documented steps where [D]; the rest are estimates.

```
F01 Set up the library (yours only)
    S01 -> system permission -> S01 scanning -> S02
    happy path clicks: 2
    edge: permission denied, no audio found, thousands of files, broken tags

F02 Find a song and play it
    S03 -> S04 -> playing (mini player)
    happy path clicks: 2 plus typing
    edge: no results, accents and typos, same title by several artists

F03 Play an album or playlist
    S05 -> S07 or S09 -> playing
    happy path clicks: 2
    edge: shuffle already on, empty playlist, a file has been deleted

F04 Control playback
    mini player -> S11 -> skip / seek / shuffle / repeat
    happy path clicks: 2
    edge: last track with repeat off, incoming call, headphones unplugged

F05 Add a song to the queue [D]
    any track -> S14 -> Add to Queue
    happy path clicks: 2
    edge: nothing playing, same track twice

F06 Rearrange the queue [D]
    mini player -> S11 -> S12 -> drag, swipe or Clear
    happy path clicks: 2 plus the gesture
    edge: clearing keeps the current track, moving context tracks

F07 Create a playlist [D]
    Create -> Playlist -> S16 -> S07
    happy path clicks: 3 plus typing
    edge: duplicate name, blank name

F08 Add a song to a playlist [D]
    any track -> S14 -> S15 -> Done
    happy path clicks: 4
    edge: already in the playlist, no playlists yet

F09 Edit a playlist [D]
    S07 -> S08 -> remove or drag -> S07
    happy path clicks: 2 plus the gesture
    edge: removing the playing track, very long lists

F10 Like a song and find it again
    S11 like -> S05 -> S06
    happy path clicks: 3
    edge: unlike from inside S06

F11 Organise the library [D]
    S05 -> filter / sort / pin / grid
    happy path clicks: 1 to 2 each
    edge: filter with no matches

F12 Tune the sound [D]
    S17 -> S18 -> S19
    happy path clicks: 3
    edge: equalizer missing on the device, crossfade on very short tracks

F13 Come back later
    notification or app icon -> same track, queue and position
    happy path clicks: 1
    edge: app killed, phone restarted, file moved
```

## Components

| component | variants | states | used on |
| --- | --- | --- | --- |
| Bottom nav | Home, Search, Library, optional Create [D] | selected, default | S02-S10 |
| Mini player | with progress line | playing, paused, hidden | S02-S10 |
| Track row | with cover, numbered, draggable | default, playing, pressed, file missing | S04, S06-S10, S12 |
| Entity row / tile | list, grid; square, round for artists | default, pinned, playing | S02, S04, S05 |
| Detail header | cover, artist | expanded, collapsed, no cover | S06, S07, S09, S10 |
| Play button | large, small | play, pause, loading | S06-S11 |
| Toggle icon | shuffle, repeat, like | off, on, repeat one | S06-S11 |
| Seek bar | full, thin | idle, dragging | S11, S20 |
| Filter chip | single, combined | default, selected | S04-S06 |
| Sort sheet | library, playlist | option selected | S05, S07 |
| Action sheet | track, album, playlist, artist | default | S14 |
| Search field | page, inline | empty, focused, filled | S03-S05, S07 |
| Switch / slider | setting row | on, off, disabled | S18 |
| Equalizer graph | presets, custom | off, on, dragging | S19 |
| Snackbar | info, with undo | shown, dismissed | all |
| Dialog | text input, confirm | valid, invalid | S07, S16 |
| Empty state | with action | default | S02, S04-S07, S12, S13 |

## Inferred data model

Shaped for a local app: one user, one device, no server.

```
Track           id, media_uri, title, album_id, disc_number, track_number,
                duration_ms, genre, year, file_format, gain_db, date_added,
                is_missing
                evidence: API track (disc_number, track_number, duration_ms, name)
                confidence: high; media_uri, gain_db, is_missing are yours only

Artist          id, name, sort_name, is_followed
                evidence: API artist (id, name), S10
                confidence: high

Album           id, name, album_type (album | single | compilation),
                release_date, cover_ref, is_saved, saved_at
                evidence: API album object, S09
                confidence: high

TrackArtist     track_id, artist_id, position
AlbumArtist     album_id, artist_id, position
                evidence: API returns artists as a list on tracks and albums
                confidence: high

Playlist        id, name, description, cover_ref, folder_id, created_at,
                updated_at, deleted_at
                evidence: API playlist, S07, 90-day recovery article
                confidence: high; deleted_at is a guess at how recovery works

PlaylistItem    id, playlist_id, track_id, position, added_at
                evidence: API items (added_at), S08 reorder
                confidence: high; own id so a track can appear twice

PlaylistFolder  id, name, parent_id
                evidence: folder article (folders inside folders)
                confidence: high

LikedTrack      track_id, liked_at
                evidence: S06; liking is separate from saving an album
                confidence: high

Pin             item_type, item_id, position
                evidence: sort and filter article
                confidence: medium

PlaybackState   context_type, context_id, current_queue_item_id, progress_ms,
                shuffle, repeat (off | track | context), updated_at
                evidence: API playback (context, progress_ms, is_playing,
                shuffle_state, repeat_state)
                confidence: high; the repeat values are from general knowledge

QueueItem       id, track_id, position, source (manual | context)
                evidence: S12; Clear removes "tracks you've added"
                confidence: medium, the manual/context split is a guess

PlayEvent       id, track_id, played_at, ms_played, context_type, context_id
                evidence: Recents sort, fewer-repeats shuffle, Home
                confidence: medium

RecentSearch    id, query or item, searched_at
                evidence: S03
                confidence: guess

Settings        crossfade_ms, gapless, normalization, volume_level,
                eq_enabled, eq_preset, eq_bands, shuffle_style
                evidence: S18, S19 help articles
                confidence: high
```

Relationships: Album 1-n Track, Track n-n Artist, Album n-n Artist,
Playlist 1-n PlaylistItem n-1 Track, PlaylistFolder 1-n Playlist,
PlaylistFolder 1-n PlaylistFolder, Track 1-n PlayEvent, Track 0-1 LikedTrack.

## Notes for the build

- Reading music from other apps needs `READ_MEDIA_AUDIO` (older Android:
  `READ_EXTERNAL_STORAGE`). [D, source 21] Confirm the version split.
- Background playback: a Media3 `MediaSessionService` with foreground type
  `mediaPlayback`. `MediaLibraryService` adds browsing for other apps. [D, source 22]
- Resuming after a restart is opt-in: the app saves and restores the queue and
  position itself. [D, source 22]

## Feature matrix

See `features.csv`. Must: 31, should: 15, could: 13, skip: 9.

## Out of scope (cannot or should not be cloned)

- The music catalogue: licensed from labels and publishers.
- Editorial playlists, artist photos and bios, licensed lyrics: not yours to copy.
- Recommendations, AI DJ, Blend, Jam, profiles: depend on Spotify's users and data.
- Spotify Connect: proprietary protocol and hardware partners.
- Podcasts and audiobooks: outside the chosen slice.
- Accounts, billing, downloads, streaming quality: not needed with local files.
- Spotify's name, logo, colours, icons and typeface: use your own.

## Size

Screens 20, flows 13, entities 15. Hard parts:

1. The playback service: background play, interruptions, resume, and keeping
   queue + shuffle + repeat consistent.
2. Library scan: missing or messy tags, compilations, moved files, large libraries.
3. Audio polish: true crossfade (two tracks at once, which conflicts with a
   simple gapless setup), normalization, equalizer differences between phones.

Size: **M**. The must rows alone are a smaller first version.

## Still to verify

Open the app on your own phone, look at these, and put any screenshots in
`replica/screens/` as `S02.png` and so on (reference only, never shipped):

- [ ] S11 Now Playing: button positions, what sits below the controls
- [ ] S12 Queue: how manual and context tracks are separated
- [ ] S14 Track menu: full list and order
- [ ] S02 Home and S05 Library: current layout
- [ ] Empty states: new playlist, empty queue, no search results
- [ ] Sleep timer: where it lives and its options
