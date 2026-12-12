package ca.gbc.comp3074.sakugavault.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

/**
 * Wraps one sideways list (a RecyclerView or HorizontalScrollView) and fades its left and
 * right edges out with an alpha mask, so cards dissolve into the background instead of being
 * cut off. Each side only fades when there is more to scroll to on that side, and the fade
 * grows with the distance left to scroll, so it never pops in.
 *
 * <p>The mask is drawn at this layout's own bounds, so it works with lists that use
 * clipToPadding="false" (Android's built-in fading edge starts inside the padding instead).
 */
public class FadingEdgeLayout extends FrameLayout {

    private static final float FADE_DP = 28f;

    private final float fadeLength;
    private final Paint maskPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    // Opaque at 0, clear at 1: with DST_OUT this erases the content at the very edge.
    private final LinearGradient gradient =
            new LinearGradient(0f, 0f, 1f, 0f, Color.BLACK, Color.TRANSPARENT, Shader.TileMode.CLAMP);
    private final ViewTreeObserver.OnScrollChangedListener onScroll = this::invalidate;

    public FadingEdgeLayout(@NonNull Context context) {
        this(context, null);
    }

    public FadingEdgeLayout(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        fadeLength = FADE_DP * getResources().getDisplayMetrics().density;
        maskPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        maskPaint.setShader(gradient);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnScrollChangedListener(onScroll);
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnScrollChangedListener(onScroll);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        // New items change how far the list can scroll, so redraw the mask.
        invalidate();
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        View list = getChildCount() > 0 ? getChildAt(0) : null;
        int[] scroll = list == null || list.getVisibility() != VISIBLE ? null : scrollOf(list);
        float left = scroll == null ? 0f : strength(scroll[0]);
        float right = scroll == null ? 0f : strength(scroll[1] - scroll[0]);
        if (left == 0f && right == 0f) {
            super.dispatchDraw(canvas);
            return;
        }

        int width = getWidth();
        int height = getHeight();
        int layer = canvas.saveLayer(0f, 0f, width, height, null);
        super.dispatchDraw(canvas);
        if (left > 0f) {
            drawFade(canvas, 0f, fadeLength, left, height);
        }
        if (right > 0f) {
            drawFade(canvas, width, -fadeLength, right, height);
        }
        canvas.restoreToCount(layer);
    }

    /** Erases a band that starts fully cleared at {@code edge} and ends untouched {@code length} away. */
    private void drawFade(Canvas canvas, float edge, float length, float strength, int height) {
        matrix.setScale(length, 1f);
        matrix.postTranslate(edge, 0f);
        gradient.setLocalMatrix(matrix);
        maskPaint.setAlpha(Math.round(strength * 255));
        float from = Math.min(edge, edge + length);
        canvas.drawRect(from, 0f, from + Math.abs(length), height, maskPaint);
    }

    /** 0 when there is nothing to scroll to on that side, 1 once there is a full fade's worth. */
    private float strength(int pixelsLeft) {
        return Math.max(0f, Math.min(1f, pixelsLeft / fadeLength));
    }

    /** {current offset, largest offset} of the list, in pixels. */
    @Nullable
    private static int[] scrollOf(View list) {
        if (list instanceof RecyclerView) {
            RecyclerView rv = (RecyclerView) list;
            int max = rv.computeHorizontalScrollRange() - rv.computeHorizontalScrollExtent();
            return new int[]{rv.computeHorizontalScrollOffset(), Math.max(0, max)};
        }
        if (list instanceof HorizontalScrollView) {
            HorizontalScrollView sv = (HorizontalScrollView) list;
            if (sv.getChildCount() == 0) {
                return null;
            }
            int content = sv.getChildAt(0).getWidth() + sv.getPaddingLeft() + sv.getPaddingRight();
            return new int[]{sv.getScrollX(), Math.max(0, content - sv.getWidth())};
        }
        return null;
    }
}
