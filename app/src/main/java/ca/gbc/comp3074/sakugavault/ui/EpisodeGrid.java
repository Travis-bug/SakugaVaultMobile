package ca.gbc.comp3074.sakugavault.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import ca.gbc.comp3074.sakugavault.R;
import ca.gbc.comp3074.sakugavault.api.dto.WatchEpisodeDto;

/**
 * The "EP 1–50 / EP 51–100" range pills plus a 3-column episode grid for the selected range.
 * The title page uses it with a limit of 10 rows and a "Load more" button;
 * the episode drawer uses it with no limit.
 */
public class EpisodeGrid {

    private final LinearLayout rangeBar;
    private final EpisodeAdapter adapter;
    @Nullable
    private final View loadMore;
    private final List<WatchEpisodeDto> episodes = new ArrayList<>();
    private int page;
    private int current = 1;

    /**
     * @param rangeBar holder for the range pills (inside a HorizontalScrollView)
     * @param list     the grid
     * @param limit    the most cells to show, or {@link EpisodeAdapter#NO_LIMIT}
     * @param loadMore shown when the selected range has more episodes than the limit; null for none
     */
    public EpisodeGrid(LinearLayout rangeBar, RecyclerView list, int limit,
                       @Nullable View loadMore, EpisodeAdapter.OnEpisodeClick onEpisode) {
        this.rangeBar = rangeBar;
        this.loadMore = loadMore;
        this.adapter = new EpisodeAdapter(onEpisode, limit);
        list.setLayoutManager(new GridLayoutManager(list.getContext(), EpisodeRanges.COLUMNS));
        list.setAdapter(adapter);
    }

    /** Shows a season's episodes, opening the range that holds the current episode. */
    public void submit(@Nullable List<WatchEpisodeDto> data, int current) {
        episodes.clear();
        if (data != null) {
            episodes.addAll(data);
        }
        this.current = current;
        showPage(EpisodeRanges.pageOf(episodes, current));
    }

    /** Marks a new episode as playing, switching to its range if needed. */
    public void setCurrent(int current) {
        this.current = current;
        int pageOfCurrent = EpisodeRanges.pageOf(episodes, current);
        if (pageOfCurrent != page) {
            showPage(pageOfCurrent);
        } else {
            adapter.setCurrent(current);
        }
    }

    public int page() {
        return page;
    }

    public void showPage(int index) {
        int pages = EpisodeRanges.pageCount(episodes.size());
        page = pages == 0 ? 0 : Math.max(0, Math.min(index, pages - 1));
        adapter.submit(EpisodeRanges.page(episodes, page), current);
        buildPills(pages);
        if (loadMore != null) {
            loadMore.setVisibility(adapter.hasMore() ? View.VISIBLE : View.GONE);
        }
    }

    private void buildPills(int pages) {
        rangeBar.removeAllViews();
        View scroller = (View) rangeBar.getParent();
        if (scroller != null) {
            scroller.setVisibility(pages == 0 ? View.GONE : View.VISIBLE);
        }
        Context context = rangeBar.getContext();
        LayoutInflater inflater = LayoutInflater.from(context);
        for (int i = 0; i < pages; i++) {
            TextView pill = (TextView) inflater.inflate(R.layout.item_episode_range, rangeBar, false);
            pill.setText(EpisodeRanges.label(episodes, i));
            pill.setSelected(i == page);
            int index = i;
            pill.setOnClickListener(v -> {
                if (index != page) {
                    showPage(index);
                }
            });
            rangeBar.addView(pill);
        }
    }
}
