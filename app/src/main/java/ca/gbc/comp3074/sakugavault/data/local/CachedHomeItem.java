package ca.gbc.comp3074.sakugavault.data.local;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;

/**
 * Room table "CachedHomeItem": a saved copy of the Home feed so the app has something to show offline.
 * One row = one poster on Home, either in the hero carousel or in one of the genre rows.
 * The same show can be in more than one row, so the key is (is_hero, genre_row, anime_id).
 */
@Entity(tableName = "CachedHomeItem", primaryKeys = {"is_hero", "genre_row", "anime_id"})
public class CachedHomeItem {

    @NonNull
    @ColumnInfo(name = "anime_id")
    public String animeId = "";

    @NonNull
    @ColumnInfo(name = "title")
    public String title = "";

    @Nullable
    @ColumnInfo(name = "poster_image_url")
    public String posterImageUrl;

    /** Name of the genre row this poster is in, like "Action". Empty for hero items. */
    @NonNull
    @ColumnInfo(name = "genre_row")
    public String genreRow = "";

    /** true = it's in the hero carousel at the top, false = it's in a genre row. */
    @ColumnInfo(name = "is_hero")
    public boolean isHero;

    /** Index of the genre row from the back end (0 for hero items). */
    @ColumnInfo(name = "row_index")
    public int rowIndex;

    /** Where it sits in its row (0 = first), so we can show them back in the same order. */
    @ColumnInfo(name = "position")
    public int position;

    /** When we saved this copy (milliseconds since 1970). */
    @ColumnInfo(name = "cached_at")
    public long cachedAt;
}
