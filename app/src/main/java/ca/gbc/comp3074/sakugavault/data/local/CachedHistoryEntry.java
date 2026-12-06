package ca.gbc.comp3074.sakugavault.data.local;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;

/**
 * Room table "CachedHistoryEntry": a saved copy of the watch history so Profile works offline.
 * Scoped to user_id so signing into a different account on the same phone keeps histories separate.
 */
@Entity(tableName = "CachedHistoryEntry", primaryKeys = {"user_id", "anime_id"})
public class CachedHistoryEntry {

    @NonNull
    @ColumnInfo(name = "user_id")
    public String userId = "";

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
