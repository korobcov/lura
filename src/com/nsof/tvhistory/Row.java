package com.nsof.tvhistory;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;
import android.widget.HorizontalScrollView;

/**
 * A shelf row that scrolls by whole cards and clips cleanly in scroll-aware coordinates.
 *
 * The system scrolls a row just far enough to show the focused card, and the leftover pixels leave
 * the card on the left cut off at the screen edge: the row then starts flush against the edge while
 * every other row keeps its margin. Here, after the focus moves, the row is moved onto a card
 * boundary that still keeps the focused card whole, so the left card always sits on the same margin
 * the row has at rest.
 */
final class Row extends HorizontalScrollView {

    /** Card width plus the gap after it; zero until the row is filled. */
    private int step;
    /** True on content shelves that sit to the left of the detail panel. */
    private boolean strictRightClip;

    Row(Context context) {
        super(context);
    }

    void setStep(int px) {
        step = px;
    }

    void setStrictRightClip(boolean strict) {
        strictRightClip = strict;
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        int sx = getScrollX();
        int pad = dp(10);
        // Content shelves leave only 4dp on the right for the 1.04x focus ring of the last visible
        // whole card, cutting off any next card well before the details panel's left edge.
        int rightPad = strictRightClip ? dp(4) : pad;
        canvas.save();
        canvas.clipRect(sx - pad, -pad, sx + getWidth() + rightPad, getHeight() + pad);
        super.dispatchDraw(canvas);
        canvas.restore();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    /** The last card of the row: Right must not jump into the shelf below. */
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        if (e.getAction() == android.view.KeyEvent.ACTION_DOWN
                && e.getKeyCode() == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) {
            View focus = findFocus();
            if (focus != null && focus.getParent() instanceof android.view.ViewGroup) {
                android.view.ViewGroup parent = (android.view.ViewGroup) focus.getParent();
                if (parent.indexOfChild(focus) == parent.getChildCount() - 1) return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    @Override public void requestChildFocus(View child, View focused) {
        int fromX = getScrollX();
        super.requestChildFocus(child, focused);
        if (focused == null) return;
        // HorizontalScrollView first jumps just far enough to expose the card. Undo that internal
        // jump and apply the card-boundary position now, before the frame is drawn, not in a later
        // runnable where it becomes a visible second movement.
        scrollTo(fromX, 0);
        align(focused, fromX);
    }

    private void align(View focused, int fromX) {
        if (step <= 0) return;
        int width = getWidth();
        if (width <= 0) return;
        View content = getChildAt(0);
        int max = content == null ? 0 : Math.max(0, content.getWidth() - width);

        // A boundary that keeps the card whole lies between "the card's right edge at the window's
        // right edge" and "the card's left edge at the window's left edge".
        int lo = Math.max(0, focused.getRight() - width);
        int hi = Math.min(max, Math.max(0, focused.getLeft()));
        if (lo > hi) return;

        // Nearest such boundary to where the system left the row. If no step boundary falls inside
        // [lo, hi] (e.g. the last tile in the row), clamp to hi so the whole tile stays visible.
        int target = Math.min(Math.max(fromX, lo), hi);
        target = (target / step) * step;
        if (target < lo) target += step;
        if (target > hi) target = hi;
        if (target < 0) target = 0;
        if (target > max) target = max;

        if (target != getScrollX()) scrollTo(target, 0);
    }
}
