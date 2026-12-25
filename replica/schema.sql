-- On-device SQLite schema (implemented with Room).
-- Single user, no server. Times are INTEGER epoch milliseconds in UTC.
-- Booleans are INTEGER 0/1. Foreign keys must be switched on per connection
-- (Room does this).
pragma foreign_keys = on;

-- ---------- catalogue: rebuilt from the files on the phone ----------

create table artists (
  id          integer primary key autoincrement,
  name        text not null,
  name_key    text not null unique,             -- trimmed, lower-cased, no accents
  followed_at integer,                          -- null = not followed
  created_at  integer not null
);
create index idx_artists_followed on artists (followed_at);

create table albums (
  id           integer primary key autoincrement,
  name         text not null,
  -- name + album artist; falls back to name + folder when there is no album
  -- artist, so two different "Greatest Hits" stay apart
  album_key    text not null unique,
  album_type   text not null default 'album'
               check (album_type in ('album','single','compilation')),
  release_year integer,
  cover_uri    text,
  saved_at     integer,                         -- null = not saved
  created_at   integer not null
);
create index idx_albums_name  on albums (name);
create index idx_albums_saved on albums (saved_at);

create table tracks (
  id              integer primary key autoincrement,
  -- MediaStore ids can change after a reinstall or restore, so the file's
  -- location is the identity and media_store_id is only a pointer to it
  volume          text not null,
  relative_path   text not null,
  file_name       text not null,
  media_store_id  integer not null,
  title           text not null,
  title_key       text not null,
  album_id        integer references albums(id) on delete set null,
  disc_number     integer not null default 1,
  track_number    integer,
  duration_ms     integer not null check (duration_ms >= 0),
  genre           text,
  year            integer,
  mime_type       text,
  size_bytes      integer not null,
  gain_db         real,                         -- null = not measured
  date_added      integer not null,
  date_modified   integer not null,
  -- a deleted file is flagged, not removed, so playlists and likes survive
  -- if it comes back
  is_missing      integer not null default 0 check (is_missing in (0,1)),
  unique (volume, relative_path, file_name)
);
create index idx_tracks_media_store on tracks (volume, media_store_id);
create index idx_tracks_album   on tracks (album_id, disc_number, track_number);
create index idx_tracks_title   on tracks (title_key);
create index idx_tracks_added   on tracks (date_added);
create index idx_tracks_genre   on tracks (genre);

create table track_artists (
  track_id  integer not null references tracks(id)  on delete cascade,
  artist_id integer not null references artists(id) on delete cascade,
  position  integer not null,
  primary key (track_id, artist_id)
);
create index idx_track_artists_artist on track_artists (artist_id);

create table album_artists (
  album_id  integer not null references albums(id)  on delete cascade,
  artist_id integer not null references artists(id) on delete cascade,
  position  integer not null,
  primary key (album_id, artist_id)
);
create index idx_album_artists_artist on album_artists (artist_id);

-- rowid = tracks.id; written in the same transaction as the track
create virtual table track_search using fts4(
  title, artist_names, album_name, tokenize=unicode61
);

-- ---------- the user's own data: never rebuilt, always backed up ----------

create table playlist_folders (
  id         integer primary key autoincrement,
  name       text not null check (length(trim(name)) > 0),
  parent_id  integer references playlist_folders(id) on delete set null,
  created_at integer not null,
  updated_at integer not null,
  check (parent_id is null or parent_id <> id)
);
create index idx_folders_parent on playlist_folders (parent_id);

create table playlists (
  id          integer primary key autoincrement,
  name        text not null check (length(trim(name)) > 0),
  description text,
  cover_uri   text,
  folder_id   integer references playlist_folders(id) on delete set null,
  created_at  integer not null,
  updated_at  integer not null,
  deleted_at  integer                           -- soft delete, purged after 90 days
);
create index idx_playlists_folder  on playlists (folder_id);
create index idx_playlists_deleted on playlists (deleted_at);

create table playlist_items (
  id          integer primary key autoincrement, -- same track may appear twice
  playlist_id integer not null references playlists(id) on delete cascade,
  track_id    integer not null references tracks(id)    on delete cascade,
  position    integer not null,
  added_at    integer not null
);
create index idx_playlist_items_order on playlist_items (playlist_id, position);
create index idx_playlist_items_track on playlist_items (track_id);

create table liked_tracks (
  track_id integer primary key references tracks(id) on delete cascade,
  liked_at integer not null
);
create index idx_liked_at on liked_tracks (liked_at);

-- item_id points at a different table per type, so there is no foreign key;
-- whoever deletes an item deletes its pin in the same transaction
create table pins (
  item_type text not null check (item_type in ('playlist','folder','album','artist','liked')),
  item_id   integer not null,                   -- 0 for 'liked'
  position  integer not null,
  primary key (item_type, item_id)
);

create table play_events (
  id           integer primary key autoincrement,
  track_id     integer not null references tracks(id) on delete cascade,
  played_at    integer not null,
  ms_played    integer not null check (ms_played >= 0),
  context_type text not null
               check (context_type in ('album','artist','playlist','liked','all_tracks','search','queue')),
  context_id   integer
);
create index idx_play_events_time    on play_events (played_at);
create index idx_play_events_track   on play_events (track_id, played_at);
create index idx_play_events_context on play_events (context_type, context_id, played_at);

create table recent_searches (
  id          integer primary key autoincrement,
  query       text not null unique,
  searched_at integer not null
);
create index idx_recent_searches_time on recent_searches (searched_at);

-- ---------- player state: survives the app being killed ----------

create table queue_items (
  id               integer primary key autoincrement,
  track_id         integer not null references tracks(id) on delete cascade,
  position         integer not null,            -- the order it will actually play
  source           text not null check (source in ('manual','context')),
  context_position integer,                     -- order before shuffle; null for manual
  check (source = 'manual' or context_position is not null)
);
create index idx_queue_position on queue_items (position);
create index idx_queue_track    on queue_items (track_id);

create table playback_state (
  id              integer primary key check (id = 1),   -- exactly one row
  current_item_id integer references queue_items(id) on delete set null,
  progress_ms     integer not null default 0 check (progress_ms >= 0),
  context_type    text
                  check (context_type in ('album','artist','playlist','liked','all_tracks','search','queue')),
  context_id      integer,
  shuffle         integer not null default 0 check (shuffle in (0,1)),
  repeat_mode     text not null default 'off' check (repeat_mode in ('off','context','track')),
  updated_at      integer not null
);
create index idx_playback_current on playback_state (current_item_id);

create table settings (
  id              integer primary key check (id = 1),   -- exactly one row
  gapless         integer not null default 1 check (gapless in (0,1)),
  crossfade_ms    integer not null default 0 check (crossfade_ms between 0 and 12000),
  normalization   integer not null default 0 check (normalization in (0,1)),
  volume_level    text not null default 'normal' check (volume_level in ('loud','normal','quiet')),
  eq_enabled      integer not null default 0 check (eq_enabled in (0,1)),
  eq_preset       text,
  eq_bands        text,                         -- JSON array of band levels
  shuffle_style   text not null default 'standard' check (shuffle_style in ('standard','fewer_repeats')),
  library_view    text not null default 'list' check (library_view in ('list','grid')),
  library_sort    text not null default 'recents'
                  check (library_sort in ('recents','added','alphabetical','creator'))
);
