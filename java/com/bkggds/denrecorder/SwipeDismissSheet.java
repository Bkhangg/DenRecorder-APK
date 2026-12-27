package com.bkggds.denrecorder;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/**
 * Bottom-sheet card that can be dragged down to close. A drag that starts on
 * its content pulls the whole sheet once any inner scroll view is at the top;
 * dragging inside a scrolled list simply scrolls the list as usual.
 */
final class SwipeDismissSheet extends LinearLayout {

    interface OnDismissListener {
        void onDismissed();
    }

    private final OnDismissListener listener;
    private final int slop;
    private final float flingVelocity;
    private final float dismissDistance;

    private float downX;
    private float downY;
    private boolean dragging;
    private boolean settledDown;
    private VelocityTracker velocityTracker;

    SwipeDismissSheet(Context context, OnDismissListener listener) {
        super(context);
        this.listener = listener;
        setOrientation(VERTICAL);
        float density = context.getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        float scale = context.getSharedPreferences(
                LocaleHelper.PREFS, Context.MODE_PRIVATE).getInt("uiScalePercent", 100) / 100f;
        flingVelocity = 550f * density * scale;
        dismissDistance = 72f * density * scale;
        setClickable(true);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (settledDown) return true;
        if (action == MotionEvent.ACTION_DOWN) {
            cancelDrag();
            downX = ev.getX();
            downY = ev.getY();
            dragging = false;
            if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
            velocityTracker.clear();
            velocityTracker.addMovement(ev);
            return false;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (velocityTracker != null) velocityTracker.addMovement(ev);
            if (dragging) return true;
            float dx = ev.getX() - downX;
            float dy = ev.getY() - downY;
            if (dy > slop && dy > Math.abs(dx) * 1.15f && !innerCanScrollUp(ev)) {
                dragging = true;
                return true;
            }
            return false;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (!dragging) settle();
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (settledDown) return true;
        if (action == MotionEvent.ACTION_DOWN) {
            // The finger landed on an empty part of the sheet instead of a
            // child: start tracking here so that area can drag it too.
            cancelDrag();
            downX = ev.getX();
            downY = ev.getY();
            dragging = false;
            if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
            velocityTracker.clear();
            velocityTracker.addMovement(ev);
            return true;
        }
        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
        velocityTracker.addMovement(ev);
        switch (action) {
            case MotionEvent.ACTION_MOVE: {
                if (!dragging) {
                    float dx = ev.getX() - downX;
                    float dy = ev.getY() - downY;
                    if (dy > slop && dy > Math.abs(dx) * 1.15f && !innerCanScrollUp(ev)) {
                        dragging = true;
                    }
                }
                if (dragging) {
                    float dy = ev.getY() - downY;
                    setTranslationY(Math.max(0f, dy));
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                if (!dragging) {
                    settle();
                    return true;
                }
                velocityTracker.computeCurrentVelocity(1000);
                float vy = velocityTracker.getYVelocity();
                float dy = ev.getY() - downY;
                dragging = false;
                settle();
                float limit = Math.max(dismissDistance,
                        Math.min(dismissDistance * 1.5f, getHeight() * 0.22f));
                if (dy > limit || (vy > flingVelocity && dy > slop)) {
                    dismissDown();
                } else {
                    snapBack();
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL: {
                dragging = false;
                settle();
                snapBack();
                return true;
            }
            default:
                return true;
        }
    }

    private void settle() {
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
    }

    private void cancelDrag() {
        if (settledDown) return;
        dragging = false;
        animate().cancel();
        setTranslationY(0f);
        setAlpha(1f);
        settle();
    }

    private void snapBack() {
        animate().translationY(0f).setDuration(190)
                .setInterpolator(new DecelerateInterpolator(2f)).start();
    }

    private void dismissDown() {
        if (settledDown) return;
        settledDown = true;
        float target = Math.max(getHeight(), getTranslationY() + dp(160));
        animate().translationY(target).setDuration(180)
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .withEndAction(() -> {
                    if (listener != null) listener.onDismissed();
                }).start();
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    /** True when the finger is inside a list that can still scroll up. */
    private boolean innerCanScrollUp(MotionEvent ev) {
        View hit = deepestChildAt(this, ev.getX(), ev.getY());
        View current = hit;
        while (current != null && current != this) {
            if (current instanceof ScrollView && current.canScrollVertically(-1)) {
                return true;
            }
            if (!(current.getParent() instanceof View)) break;
            current = (View) current.getParent();
        }
        return false;
    }

    private View deepestChildAt(ViewGroup parent, float x, float y) {
        for (int i = parent.getChildCount() - 1; i >= 0; i--) {
            View child = parent.getChildAt(i);
            if (child.getVisibility() != VISIBLE) continue;
            float cx = x - child.getLeft() + parent.getScrollX();
            float cy = y - child.getTop() + parent.getScrollY();
            if (cx >= 0 && cx < child.getWidth() && cy >= 0 && cy < child.getHeight()) {
                if (child instanceof ViewGroup) {
                    View deeper = deepestChildAt((ViewGroup) child, cx, cy);
                    if (deeper != null) return deeper;
                }
                return child;
            }
        }
        return null;
    }
}
