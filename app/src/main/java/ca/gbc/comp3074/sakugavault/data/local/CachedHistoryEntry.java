package ca.gbc.comp3074.sakugavault.data.local;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Room table "CachedHistoryEntry": a saved copy of the watch history so Profile works offline.
 * The back end gives one entry per show (the latest episode watched), so anime_id is the key.
 */
@Entity(tableName = "CachedHistoryEntry")
public class CachedHistoryEntry {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "anime_id")
    public String animeId = "";

    @NonNull
    @ColumnInfo(name = "title")
    public String title = "";

    @Nullable
    @ColumnInfo(name = "poster_image_url")
    public String posterImageUrl;

    /** The latest episode watched for this show. */
    @ColumnInfo(name = "episode_number")
    public int episodeNumber;

    /** How far into the episode the user got, in seconds. */
    @ColumnInfo(name = "position_seconds")
    public int positionSeconds;

    /** How long the episode is, in seconds. */
    @ColumnInfo(name = "duration_seconds")
    public int durationSeconds;

    /** true if they finished the episode. */
    @ColumnInfo(name = "completed")
    public boolean completed;

    /**
     * When they last watched it, kept as the ISO date string the API sends (UTC),
     * for example "2026-11-28T19:30:00Z". Sorting these as text still gives newest first.
     */
    @Nullable
    @ColumnInfo(name = "last_watched_at")
    public String lastWatchedAt;
}
