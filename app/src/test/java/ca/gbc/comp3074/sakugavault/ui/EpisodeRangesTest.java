package ca.gbc.comp3074.sakugavault.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import ca.gbc.comp3074.sakugavault.api.dto.WatchEpisodeDto;

/** Unit tests: splitting a season into the "EP 1–50" range pills. */
public class EpisodeRangesTest {

    private static List<WatchEpisodeDto> episodes(int count) {
        List<WatchEpisodeDto> list = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            WatchEpisodeDto dto = new WatchEpisodeDto();
            dto.episodeNumber = i;
            list.add(dto);
        }
        return list;
    }

    @Test
    public void pageCountRoundsUp() {
        assertEquals(0, EpisodeRanges.pageCount(0));
        assertEquals(1, EpisodeRanges.pageCount(12));
        assertEquals(1, EpisodeRanges.pageCount(50));
        assertEquals(2, EpisodeRanges.pageCount(51));
        assertEquals(3, EpisodeRanges.pageCount(120));
    }

    @Test
    public void pagesHoldFiftyEpisodesAndTheLastHoldsTheRest() {
        List<WatchEpisodeDto> all = episodes(120);
        assertEquals(50, EpisodeRanges.page(all, 0).size());
        assertEquals(51, EpisodeRanges.page(all, 1).get(0).episodeNumber);
        assertEquals(20, EpisodeRanges.page(all, 2).size());
        assertTrue(EpisodeRanges.page(all, 3).isEmpty());
        assertTrue(EpisodeRanges.page(null, 0).isEmpty());
    }

    @Test
    public void labelsComeFromTheEpisodeNumbers() {
        List<WatchEpisodeDto> all = episodes(120);
        assertEquals("EP 1–50", EpisodeRanges.label(all, 0));
        assertEquals("EP 51–100", EpisodeRanges.label(all, 1));
        assertEquals("EP 101–120", EpisodeRanges.label(all, 2));
        assertEquals("EP 1–12", EpisodeRanges.label(episodes(12), 0));
        assertEquals("EP 1", EpisodeRanges.label(episodes(1), 0));
    }

    @Test
    public void pageOfFindsTheRangeHoldingTheCurrentEpisode() {
        List<WatchEpisodeDto> all = episodes(120);
        assertEquals(0, EpisodeRanges.pageOf(all, 1));
        assertEquals(0, EpisodeRanges.pageOf(all, 50));
        assertEquals(1, EpisodeRanges.pageOf(all, 51));
        assertEquals(2, EpisodeRanges.pageOf(all, 120));
        assertEquals(0, EpisodeRanges.pageOf(all, 999)); // not listed: first range
    }

    @Test
    public void fatherShowsThePlayingEpisodeOnlyWhenItHoldsIt() {
        List<WatchEpisodeDto> all = episodes(120);
        assertEquals("EP 17", EpisodeRanges.fatherLabel(all, 0, 17));
        assertEquals("EP 51–100", EpisodeRanges.fatherLabel(all, 1, 17));
        assertEquals("EP 55", EpisodeRanges.fatherLabel(all, 1, 55));
        assertEquals("EP 1–50", EpisodeRanges.fatherLabel(all, 0, 55));
        assertEquals("EP 1–50", EpisodeRanges.fatherLabel(all, 0, 999)); // not listed: range label
    }

    @Test
    public void holdsChecksOnlyThatPage() {
        List<WatchEpisodeDto> all = episodes(120);
        assertTrue(EpisodeRanges.holds(all, 0, 50));
        assertTrue(EpisodeRanges.holds(all, 1, 51));
        assertEquals(false, EpisodeRanges.holds(all, 0, 51));
        assertEquals(false, EpisodeRanges.holds(all, 5, 1));
    }

    @Test
    public void titlePageShowsTenRowsOfThree() {
        assertEquals(30, EpisodeRanges.INLINE_LIMIT);
    }
}
