package ca.gbc.comp3074.sakugavault.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import ca.gbc.comp3074.sakugavault.api.dto.WatchEpisodeDto;

/**
 * Splits a season's episodes into pages of {@link #PAGE_SIZE} for the range pills
 * ("EP 1–50", "EP 51–100", …). The pages follow the episode list the back end sent,
 * so a season with 12 episodes has one pill and a season with 120 has three.
 */
public final class EpisodeRanges {

    /** Episodes per range pill. */
    public static final int PAGE_SIZE = 50;
    /** Columns in the episode grid. */
    public static final int COLUMNS = 3;
    /** Rows shown on the title page before "Load more" opens the drawer. */
    public static final int INLINE_ROWS = 10;
    /** Episodes shown on the title page before "Load more". */
    public static final int INLINE_LIMIT = COLUMNS * INLINE_ROWS;

    private EpisodeRanges() {
    }

    /** How many range pills a list of this many episodes needs (0 for an empty list). */
    public static int pageCount(int episodeCount) {
        return episodeCount <= 0 ? 0 : (episodeCount + PAGE_SIZE - 1) / PAGE_SIZE;
    }

    /** The episodes on one page; an empty list for a page that doesn't exist. */
    public static List<WatchEpisodeDto> page(List<WatchEpisodeDto> episodes, int page) {
        if (episodes == null || page < 0) {
            return new ArrayList<>();
        }
        int from = page * PAGE_SIZE;
        if (from >= episodes.size()) {
            return new ArrayList<>();
        }
        int to = Math.min(episodes.size(), from + PAGE_SIZE);
        return new ArrayList<>(episodes.subList(from, to));
    }

    /** The page that holds this episode number, or 0 when it isn't in the list. */
    public static int pageOf(List<WatchEpisodeDto> episodes, int episodeNumber) {
        if (episodes == null) {
            return 0;
        }
        for (int i = 0; i < episodes.size(); i++) {
            if (episodes.get(i).episodeNumber == episodeNumber) {
                return i / PAGE_SIZE;
            }
        }
        return 0;
    }

    /** True when this page lists the episode number. */
    public static boolean holds(List<WatchEpisodeDto> episodes, int page, int episodeNumber) {
        for (WatchEpisodeDto episode : page(episodes, page)) {
            if (episode.episodeNumber == episodeNumber) {
                return true;
            }
        }
        return false;
    }

    /**
     * The father pill's text: the playing episode ("EP 17") when one of its children is playing,
     * otherwise its range ("EP 51–100").
     */
    public static String fatherLabel(List<WatchEpisodeDto> episodes, int page, int currentEpisode) {
        return holds(episodes, page, currentEpisode)
                ? String.format(Locale.US, "EP %d", currentEpisode)
                : label(episodes, page);
    }

    /** The pill text, from the first and last episode numbers on the page: "EP 1–50", or "EP 7" for one episode. */
    public static String label(List<WatchEpisodeDto> episodes, int page) {
        List<WatchEpisodeDto> items = page(episodes, page);
        if (items.isEmpty()) {
            return "";
        }
        int first = items.get(0).episodeNumber;
        int last = items.get(items.size() - 1).episodeNumber;
        return first == last
                ? String.format(Locale.US, "EP %d", first)
                : String.format(Locale.US, "EP %d–%d", first, last);
    }
}
