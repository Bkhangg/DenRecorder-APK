package com.bkggds.denrecorder;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.widget.OverScroller;
import android.widget.ScrollView;

/**
 * A ScrollView with its own drag handling. A plain ScrollView can hesitate to
 * take a vertical drag away from a clickable row on some devices, which makes
 * quick scrolls on settings rows feel stuck. This one starts scrolling as soon
 * as the finger clearly moves vertically and flings naturally on release.
 */
class FriendlyScrollView extends ScrollView {

    private final int touchSlop;
    private final int minFling;
    private final int maxFling;
    private final OverScroller scroller;

    private VelocityTracker velocityTracker;
    private float downX;
    private float downY;
    private float lastY;
    private boolean dragging;

    FriendlyScrollView(Context context) {
        super(context);
        ViewConfiguration vc = ViewConfiguration.get(context);
        touchSlop = vc.getScaledTouchSlop();
        minFling = vc.getScaledMinimumFlingVelocity();
        maxFling = vc.getScaledMaximumFlingVelocity();
        scroller = new OverScroller(context);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (!scroller.isFinished()) scroller.abortAnimation();
            releaseVelocityTracker();
            velocityTracker = VelocityTracker.obtain();
            velocityTracker.addMovement(ev);
            downX = ev.getX();
            downY = ev.getY();
            lastY = downY;
            dragging = false;
            return false;
        }
        if (velocityTracker != null) velocityTracker.addMovement(ev);
        if (action == MotionEvent.ACTION_MOVE) {
            if (dragging) return true;
            float dx = ev.getX() - downX;
            float dy = ev.getY() - downY;
            if (Math.abs(dy) > touchSlop && Math.abs(dy) > Math.abs(dx)) {
                dragging = true;
                return true;
            }
            return false;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            dragging = false;
            releaseVelocityTracker();
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
        velocityTracker.addMovement(ev);
        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                if (!scroller.isFinished()) scroller.abortAnimation();
                downX = ev.getX();
                downY = ev.getY();
                lastY = downY;
                dragging = false;
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (!dragging) {
                    float dx = ev.getX() - downX;
                    float dy = ev.getY() - downY;
                    if (Math.abs(dy) > touchSlop && Math.abs(dy) > Math.abs(dx)) {
                        dragging = true;
                        lastY = ev.getY();
                    }
                    return true;
                }
                float y = ev.getY();
                int delta = (int) (lastY - y);
                lastY = y;
                if (delta != 0) scrollBy(0, delta);
                return true;
            }
            case MotionEvent.ACTION_UP: {
                if (dragging) {
                    velocityTracker.computeCurrentVelocity(1000, maxFling);
                    float vy = velocityTracker.getYVelocity();
                    dragging = false;
                    if (Math.abs(vy) > minFling) {
                        int range = maxScrollY();
                        if (range > 0) {
                            scroller.fling(0, getScrollY(), 0, -(int) vy, 0, 0, 0, range);
                            postInvalidateOnAnimation();
                        }
                    }
                }
                releaseVelocityTracker();
                return true;
            }
            case MotionEvent.ACTION_CANCEL: {
                dragging = false;
                releaseVelocityTracker();
                return true;
            }
            default:
                return true;
        }
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            int y = scroller.getCurrY();
            if (y != getScrollY()) scrollTo(0, y);
            postInvalidateOnAnimation();
        }
    }

    private int maxScrollY() {
        if (getChildCount() == 0) return 0;
        int content = getChildAt(0).getHeight() + getPaddingTop() + getPaddingBottom();
        return Math.max(0, content - getHeight());
    }

    private void releaseVelocityTracker() {
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
    }
}
