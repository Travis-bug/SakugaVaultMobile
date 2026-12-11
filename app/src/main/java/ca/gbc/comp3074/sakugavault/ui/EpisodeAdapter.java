package ca.gbc.comp3074.sakugavault.ui;

import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import ca.gbc.comp3074.sakugavault.R;
import ca.gbc.comp3074.sakugavault.api.dto.WatchEpisodeDto;

/** Episode grid cells ("EP 12") for one range of the selected season. */
public class EpisodeAdapter extends RecyclerView.Adapter<EpisodeAdapter.Holder> {

    /** No cap on how many episodes are shown (the drawer). */
    public static final int NO_LIMIT = Integer.MAX_VALUE;

    public interface OnEpisodeClick {
        void onEpisode(int number);
    }

    private final OnEpisodeClick listener;
    private final int limit;
    private final List<WatchEpisodeDto> episodes = new ArrayList<>();
    private int current = 1;

    public EpisodeAdapter(OnEpisodeClick listener) {
        this(listener, NO_LIMIT);
    }

    /** limit: the most cells to show; the rest stay behind "Load more". */
    public EpisodeAdapter(OnEpisodeClick listener, int limit) {
        this.listener = listener;
        this.limit = limit;
    }

    public void submit(List<WatchEpisodeDto> data, int current) {
        episodes.clear();
        if (data != null) {
            episodes.addAll(data);
        }
        this.current = current;
        notifyDataSetChanged();
    }

    public void setCurrent(int current) {
        this.current = current;
        notifyDataSetChanged();
    }

    /** True when the range has more episodes than this grid shows. */
    public boolean hasMore() {
        return episodes.size() > limit;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_episode, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        WatchEpisodeDto episode = episodes.get(position);
        int number = episode.episodeNumber;
        boolean playing = number == current;
        holder.number.setText(cellLabel(number));
        holder.number.setTypeface(null, playing ? Typeface.BOLD : Typeface.NORMAL);
        holder.number.setTextColor(ContextCompat.getColor(holder.itemView.getContext(),
                playing ? R.color.sv_accent_soft : R.color.sv_text));
        holder.itemView.setBackgroundResource(playing ? R.drawable.bg_episode_active : R.drawable.bg_episode);
        holder.itemView.setContentDescription(label(episode) + (playing ? ", now playing" : ""));
        holder.itemView.setOnClickListener(v -> listener.onEpisode(number));
    }

    /** The text in a grid cell: "EP 12". */
    static String cellLabel(int number) {
        return String.format(Locale.US, "EP %d", number);
    }

    /**
     * "Episode 3", or "Episode 3 · The title" when the provider gives a real episode name.
     * The back end sends "Episode 3 · <provider title>", and many providers use "Episode 3" as the
     * title too, so a repeated "Episode 3" is dropped. Read out by TalkBack for each cell.
     */
    static String label(WatchEpisodeDto episode) {
        String base = String.format(Locale.US, "Episode %d", episode.episodeNumber);
        String title = episode.label == null ? "" : episode.label.trim();
        Pattern prefix = Pattern.compile("^episode\\s*" + episode.episodeNumber + "(?!\\d)\\s*[·:\\-]?\\s*",
                Pattern.CASE_INSENSITIVE);
        for (int i = 0; i < 2; i++) {
            title = prefix.matcher(title).replaceFirst("").trim();
        }
        return title.isEmpty() ? base : base + " · " + title;
    }

    @Override
    public int getItemCount() {
        return Math.min(episodes.size(), limit);
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView number;

        Holder(@NonNull View itemView) {
            super(itemView);
            number = itemView.findViewById(R.id.epNumber);
        }
    }
}
