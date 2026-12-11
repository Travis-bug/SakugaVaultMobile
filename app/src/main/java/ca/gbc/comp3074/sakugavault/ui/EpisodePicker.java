package ca.gbc.comp3074.sakugavault.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ArgbEvaluator;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import ca.gbc.comp3074.sakugavault.R;
import ca.gbc.comp3074.sakugavault.api.dto.WatchEpisodeDto;

/**
 * The episode picker on the title page.
 *
 * <p>Episodes are grouped under "father" pills of 50 ("EP 1–50", "EP 51–100", …). The father that
 * holds the playing episode shows it ("EP 17") in the accent colour. Tapping a father:
 * <ol>
 *   <li>the other fathers flow into it from both sides,</li>
 *   <li>it pops with a small shake, and</li>
 *   <li>its drawer of children drops from under it a moment later (10 rows of 3, then "Load more").</li>
 * </ol>
 * Picking a child (or tapping the father again) retracts the drawer into the father, which takes
 * the impact with a slam-pop from the bottom, updates its label, and the other fathers slide back
 * out from its sides. Movement is "fast to leave, slow to arrive" (decelerate).
 */
public class EpisodePicker {

    public interface Listener {
        /** A child episode was picked: play it. */
        void onEpisode(int number);

        /** "Load more" was tapped while this father's drawer was open. */
        void onLoadMore(int page);
    }

    private static final long GATHER_MS = 280;
    private static final long POP_MS = 380;
    private static final long DROP_DELAY_MS = 70;
    private static final long DROP_MS = 340;
    private static final long RETRACT_MS = 220;
    private static final long SLAM_MS = 300;
    private static final long SPREAD_MS = 340;
    private static final long COLOUR_MS = 140;

    private final LinearLayout bar;
    private final ViewGroup drawer;
    private final View loadMore;
    private final EpisodeAdapter adapter;
    private final Listener listener;
    private final List<WatchEpisodeDto> episodes = new ArrayList<>();
    private final List<TextView> fathers = new ArrayList<>();
    private int current = 1;
    /** The father whose drawer is open, or -1 when every drawer is retracted. */
    private int openPage = -1;
    private boolean animating;

    private final int accentFill;
    private final int accentStroke;
    private final int accentText;
    private final int idleFill;
    private final int idleStroke;
    private final int idleText;
    private final int openStroke;
    private final int openText;

    /**
     * @param bar      holder for the father pills
     * @param drawer   the drawer under the pills, holding {@code grid} and {@code loadMore}
     * @param grid     the children grid inside the drawer
     * @param loadMore shown in the drawer when the father has more than 10 rows of children
     */
    public EpisodePicker(LinearLayout bar, ViewGroup drawer, RecyclerView grid, View loadMore, Listener listener) {
        this.bar = bar;
        this.drawer = drawer;
        this.loadMore = loadMore;
        this.listener = listener;
        this.adapter = new EpisodeAdapter(this::pick, EpisodeRanges.INLINE_LIMIT);
        grid.setLayoutManager(new GridLayoutManager(grid.getContext(), EpisodeRanges.COLUMNS));
        grid.setAdapter(adapter);
        loadMore.setOnClickListener(v -> {
            if (openPage >= 0 && !animating) {
                listener.onLoadMore(openPage);
            }
        });

        Context context = bar.getContext();
        accentFill = ContextCompat.getColor(context, R.color.sv_accent_dim);
        accentStroke = ContextCompat.getColor(context, R.color.sv_accent);
        accentText = ContextCompat.getColor(context, R.color.sv_accent_soft);
        idleFill = ContextCompat.getColor(context, R.color.sv_surface);
        idleStroke = ContextCompat.getColor(context, R.color.sv_line);
        idleText = ContextCompat.getColor(context, R.color.sv_muted);
        openStroke = ContextCompat.getColor(context, R.color.sv_muted);
        openText = ContextCompat.getColor(context, R.color.sv_text);

        drawer.setVisibility(View.GONE);
    }

    // ------------------------------------------------------------------ state

    /** Shows a season's episodes with every drawer retracted. */
    public void submit(@Nullable List<WatchEpisodeDto> data, int current) {
        episodes.clear();
        if (data != null) {
            episodes.addAll(data);
        }
        this.current = current;
        openPage = -1;
        animating = false;
        drawer.animate().cancel();
        drawer.setVisibility(View.GONE);
        buildFathers();
    }

    /** A new episode is playing. Updates the labels now unless an animation will do it. */
    public void setCurrent(int current) {
        this.current = current;
        adapter.setCurrent(current);
        if (openPage < 0 && !animating) {
            refreshFathers(true);
        }
    }

    /** Called when an episode was picked outside the drawer's grid (the "Load more" sheet). */
    public void pickFromSheet(int number) {
        pick(number);
    }

    private void buildFathers() {
        bar.removeAllViews();
        fathers.clear();
        int pages = EpisodeRanges.pageCount(episodes.size());
        View scroller = (View) bar.getParent();
        if (scroller != null) {
            scroller.setVisibility(pages == 0 ? View.GONE : View.VISIBLE);
        }
        LayoutInflater inflater = LayoutInflater.from(bar.getContext());
        float radius = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 999,
                bar.getResources().getDisplayMetrics());
        int strokeWidth = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1.5f,
                bar.getResources().getDisplayMetrics()));
        for (int i = 0; i < pages; i++) {
            TextView father = (TextView) inflater.inflate(R.layout.item_episode_range, bar, false);
            GradientDrawable background = new GradientDrawable();
            background.setCornerRadius(radius);
            father.setBackground(background);
            // A ripple clipped to the pill's shape (the default one is a square behind it).
            GradientDrawable mask = new GradientDrawable();
            mask.setCornerRadius(radius);
            mask.setColor(Color.WHITE);
            father.setForeground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, mask));
            father.setTag(R.id.tag_father_stroke, strokeWidth);
            int page = i;
            father.setOnClickListener(v -> onFatherTapped(page));
            bar.addView(father);
            fathers.add(father);
        }
        refreshFathers(false);
    }

    /** Sets every father's label and colour from the current state. */
    private void refreshFathers(boolean animate) {
        for (int i = 0; i < fathers.size(); i++) {
            TextView father = fathers.get(i);
            father.setText(EpisodeRanges.fatherLabel(episodes, i, current));
            boolean holds = EpisodeRanges.holds(episodes, i, current);
            int fill = holds ? accentFill : idleFill;
            int stroke = holds ? accentStroke : (i == openPage ? openStroke : idleStroke);
            int text = holds ? accentText : (i == openPage ? openText : idleText);
            setColours(father, fill, stroke, text, animate);
            father.setContentDescription(holds
                    ? "Episodes " + EpisodeRanges.label(episodes, i) + ", playing " + father.getText()
                    : "Episodes " + EpisodeRanges.label(episodes, i));
        }
    }

    /** Colour switch: fast to go, fast to arrive (short and linear). */
    private void setColours(TextView father, int fill, int stroke, int text, boolean animate) {
        GradientDrawable background = (GradientDrawable) father.getBackground();
        int strokeWidth = (Integer) father.getTag(R.id.tag_father_stroke);
        int[] from = (int[]) father.getTag(R.id.tag_father_colours);
        int[] to = {fill, stroke, text};
        father.setTag(R.id.tag_father_colours, to);
        if (!animate || from == null) {
            background.setColor(fill);
            background.setStroke(strokeWidth, stroke);
            father.setTextColor(text);
            return;
        }
        ArgbEvaluator argb = new ArgbEvaluator();
        ValueAnimator colour = ValueAnimator.ofFloat(0f, 1f).setDuration(COLOUR_MS);
        colour.setInterpolator(new LinearInterpolator());
        colour.addUpdateListener(a -> {
            float f = a.getAnimatedFraction();
            background.setColor((Integer) argb.evaluate(f, from[0], to[0]));
            background.setStroke(strokeWidth, (Integer) argb.evaluate(f, from[1], to[1]));
            father.setTextColor((Integer) argb.evaluate(f, from[2], to[2]));
        });
        colour.start();
    }

    // ------------------------------------------------------------------ taps

    private void onFatherTapped(int page) {
        if (animating) {
            return;
        }
        if (openPage < 0) {
            open(page);
        } else if (openPage == page) {
            close(); // tapped the open father again: retract without picking
        }
    }

    private void pick(int number) {
        if (animating) {
            return;
        }
        current = number;
        adapter.setCurrent(number);
        listener.onEpisode(number);
        close();
    }

    // ------------------------------------------------------------------ open

    private void open(int page) {
        animating = true;
        openPage = page;
        TextView selected = fathers.get(page);
        adapter.submit(EpisodeRanges.page(episodes, page), current);
        loadMore.setVisibility(adapter.hasMore() ? View.VISIBLE : View.GONE);
        refreshFathers(true); // the opened father gets an outline if it isn't the playing one
        for (TextView father : fathers) {
            father.setTranslationZ(father == selected ? dp(4) : 0f); // the selected one stays on top
        }

        // 1. The other fathers flow into the selected one from both sides.
        float targetX = centreX(selected);
        for (TextView father : fathers) {
            if (father == selected) {
                continue;
            }
            float dx = targetX - centreX(father);
            father.animate().cancel();
            father.animate()
                    .translationX(dx)
                    .scaleX(0.55f).scaleY(0.55f)
                    .alpha(0f)
                    .setDuration(GATHER_MS)
                    .setInterpolator(new DecelerateInterpolator(2f))
                    .withEndAction(() -> father.setVisibility(View.INVISIBLE))
                    .start();
        }

        // 2. The selected father pops with a slight shake, as the others arrive.
        AnimatorSet pop = popShake(selected);
        pop.setStartDelay(GATHER_MS / 2);
        pop.start();

        // 3. Its drawer drops from under it, a moment after the pop starts.
        dropDrawer(GATHER_MS / 2 + DROP_DELAY_MS, () -> animating = false);
    }

    private AnimatorSet popShake(View view) {
        view.setPivotX(view.getWidth() / 2f);
        view.setPivotY(view.getHeight() / 2f);
        ObjectAnimator scale = ObjectAnimator.ofPropertyValuesHolder(view,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.14f, 0.97f, 1.02f, 1f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.14f, 0.97f, 1.02f, 1f));
        ObjectAnimator shake = ObjectAnimator.ofFloat(view, View.ROTATION, 0f, -4f, 3.5f, -2f, 1f, 0f);
        AnimatorSet set = new AnimatorSet();
        set.playTogether(scale, shake);
        set.setDuration(POP_MS);
        set.setInterpolator(new DecelerateInterpolator());
        return set;
    }

    private void dropDrawer(long delay, Runnable done) {
        int width = ((View) drawer.getParent()).getWidth();
        drawer.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int target = drawer.getMeasuredHeight();
        setHeight(drawer, 0);
        drawer.setAlpha(0f);
        drawer.setTranslationY(-dp(12));
        drawer.setVisibility(View.VISIBLE);

        ValueAnimator drop = ValueAnimator.ofInt(0, target).setDuration(DROP_MS);
        drop.setStartDelay(delay);
        drop.setInterpolator(new DecelerateInterpolator(2f));
        drop.addUpdateListener(a -> {
            setHeight(drawer, (Integer) a.getAnimatedValue());
            float f = a.getAnimatedFraction();
            drawer.setAlpha(Math.min(1f, f * 1.6f));
            drawer.setTranslationY(-dp(12) * (1f - f));
        });
        drop.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                setHeight(drawer, ViewGroup.LayoutParams.WRAP_CONTENT);
                done.run();
            }
        });
        drop.start();
    }

    // ------------------------------------------------------------------ close

    private void close() {
        if (openPage < 0) {
            return;
        }
        animating = true;
        TextView selected = fathers.get(openPage);

        // 1. The drawer retracts up into its father (speeding up, like it's falling in).
        int start = drawer.getHeight();
        ValueAnimator retract = ValueAnimator.ofInt(start, 0).setDuration(RETRACT_MS);
        retract.setInterpolator(new AccelerateInterpolator(1.5f));
        retract.addUpdateListener(a -> {
            setHeight(drawer, (Integer) a.getAnimatedValue());
            drawer.setAlpha(1f - a.getAnimatedFraction() * 0.8f);
        });
        retract.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                drawer.setVisibility(View.GONE);
                setHeight(drawer, ViewGroup.LayoutParams.WRAP_CONTENT);
                drawer.setAlpha(1f);
                openPage = -1;

                // 2. The father takes the impact from below, then shows the playing episode
                //    (the colour moves to it if one of its children was just picked).
                refreshFathers(true);
                slamPop(selected).start();

                // 3. The other fathers slide back out from its sides once the new label is laid out.
                selected.post(() -> spread(selected));
            }
        });
        retract.start();
    }

    private AnimatorSet slamPop(View view) {
        view.setPivotX(view.getWidth() / 2f);
        view.setPivotY(view.getHeight()); // the impact comes from the bottom
        ObjectAnimator squash = ObjectAnimator.ofPropertyValuesHolder(view,
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 0.84f, 1.09f, 0.98f, 1f),
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.09f, 0.96f, 1.01f, 1f),
                PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, 0f, dp(2), -dp(3), 0f));
        ObjectAnimator shake = ObjectAnimator.ofFloat(view, View.ROTATION, 0f, 2.5f, -2f, 0.8f, 0f);
        AnimatorSet set = new AnimatorSet();
        set.playTogether(squash, shake);
        set.setDuration(SLAM_MS);
        set.setInterpolator(new DecelerateInterpolator());
        return set;
    }

    private void spread(TextView selected) {
        float fromX = centreX(selected);
        int pending = 0;
        for (TextView father : fathers) {
            if (father == selected) {
                continue;
            }
            pending++;
        }
        if (pending == 0) {
            animating = false;
            return;
        }
        int[] left = {pending};
        for (TextView father : fathers) {
            if (father == selected) {
                continue;
            }
            father.animate().cancel();
            float dx = fromX - (father.getLeft() + father.getWidth() / 2f);
            father.setTranslationX(dx);
            father.setScaleX(0.55f);
            father.setScaleY(0.55f);
            father.setAlpha(0f);
            father.setVisibility(View.VISIBLE);
            father.animate()
                    .translationX(0f)
                    .scaleX(1f).scaleY(1f)
                    .alpha(1f)
                    .setStartDelay(40)
                    .setDuration(SPREAD_MS)
                    .setInterpolator(new DecelerateInterpolator(2f))
                    .withEndAction(() -> {
                        if (--left[0] == 0) {
                            animating = false;
                        }
                    })
                    .start();
        }
    }

    // ------------------------------------------------------------------ helpers

    /** The pill's resting centre in the bar (ignores any translation). */
    private static float centreX(View view) {
        return view.getLeft() + view.getWidth() / 2f;
    }

    private static void setHeight(View view, int height) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        params.height = height;
        view.setLayoutParams(params);
    }

    private float dp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                bar.getResources().getDisplayMetrics());
    }
}
