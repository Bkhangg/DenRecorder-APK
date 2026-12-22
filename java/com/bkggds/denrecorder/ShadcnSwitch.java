package com.bkggds.denrecorder;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.animation.ValueAnimator;
import android.view.animation.PathInterpolator;

/**
 * iOS-style switch with the shadcn palette: a pill track and a round thumb
 * that slides between off and on. Off and on use the same zinc colours as the
 * rest of the settings cards, in both the dark and the light theme.
 */
final class ShadcnSwitch extends View {

    interface OnCheckedChangeListener {
        void onCheckedChanged(ShadcnSwitch view, boolean isChecked);
    }

    private final boolean lightTheme;
    private final float density;
    private final float trackHeight;
    private final float thumbSize;
    private final float inset;
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final int trackOff;
    private final int trackOn;
    private final int thumbOff;
    private final int thumbOn;

    private boolean checked;
    private float progress;
    /** Thumb stretch while it travels (0 at rest, peaks mid-slide). */
    private float motion;
    /** Soft press feedback while a finger is on the switch. */
    private float press;
    private ValueAnimator animator;
    private ValueAnimator pressAnimator;
    private OnCheckedChangeListener listener;

    ShadcnSwitch(Context context, boolean lightTheme) {
        super(context);
        this.lightTheme = lightTheme;
        float scale = context.getSharedPreferences(LocaleHelper.PREFS, Context.MODE_PRIVATE)
                .getInt("uiScalePercent", 100) / 100f;
        density = context.getResources().getDisplayMetrics().density * scale;
        trackHeight = dp(28, density);
        thumbSize = dp(24, density);
        inset = dp(2, density);

        if (lightTheme) {
            trackOff = 0xFFE4E4E7;
            trackOn = 0xFF18181B;
            thumbOff = 0xFFFFFFFF;
            thumbOn = 0xFFFAFAFA;
        } else {
            trackOff = 0xFF27272A;
            trackOn = 0xFFFAFAFA;
            thumbOff = 0xFFFAFAFA;
            thumbOn = 0xFF09090B;
        }
        shadowPaint.setColor(0x33000000);
        // The tiny drop shadow under the thumb needs a software layer.
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        setClickable(true);
        setFocusable(true);
        setFocusableInTouchMode(false);
        setContentDescription(null);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    private static float dp(float value, float density) {
        return value * density;
    }

    void setOnCheckedChangeListener(OnCheckedChangeListener listener) {
        this.listener = listener;
    }

    boolean isChecked() {
        return checked;
    }

    void setChecked(boolean value, boolean animate) {
        if (checked == value) {
            // A listener often echoes the new state back (animate=false) right
            // after the tap: let the running animation finish instead of
            // snapping the thumb to its end.
            if (animator != null) return;
            progress = value ? 1f : 0f;
            motion = 0f;
            invalidate();
            return;
        }
        checked = value;
        final float start = progress;
        final float target = value ? 1f : 0f;
        if (animator != null) {
            ValueAnimator old = animator;
            animator = null;
            old.cancel();
        }
        if (!animate) {
            progress = target;
            motion = 0f;
            invalidate();
            return;
        }
        animator = ValueAnimator.ofFloat(0f, 1f);
        // iOS-like spring: a smooth ease with the thumb stretching into a
        // capsule while it travels, then settling back into a circle.
        animator.setDuration(300L);
        animator.setInterpolator(new PathInterpolator(0.3f, 0.72f, 0f, 1f));
        animator.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            progress = start + (target - start) * f;
            float stretchPhase = Math.min(1f, f * 1.06f);
            motion = (float) Math.pow(Math.sin(Math.PI * stretchPhase), 0.85);
            invalidate();
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (animator != animation) return;
                animator = null;
                progress = target;
                motion = 0f;
                invalidate();
            }
        });
        animator.start();
    }

    private void animatePress(float target) {
        if (pressAnimator != null) {
            pressAnimator.cancel();
            pressAnimator = null;
        }
        pressAnimator = ValueAnimator.ofFloat(press, target);
        pressAnimator.setDuration(target > press ? 90L : 170L);
        pressAnimator.addUpdateListener(a -> {
            press = (float) a.getAnimatedValue();
            invalidate();
        });
        pressAnimator.start();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                animatePress(1f);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                animatePress(0f);
                break;
            default:
                break;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        boolean changed = !checked;
        setChecked(changed, true);
        if (listener != null) listener.onCheckedChanged(this, changed);
        super.performClick();
        return true;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = (int) Math.ceil(dp(48, density));
        int height = (int) Math.ceil(trackHeight);
        // Keep a comfortable touch target around the 48 x 28 track.
        int minTouch = (int) Math.ceil(dp(48, density));
        setMeasuredDimension(
                resolveSize(Math.max(width, getSuggestedMinimumWidth()), widthMeasureSpec),
                resolveSize(Math.max(height, Math.min(minTouch, height)), heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = Math.min(getHeight(), trackHeight);
        float top = (getHeight() - h) / 2f;
        float radius = h / 2f;
        rect.set(0f, top, w, top + h);

        int trackColor = blend(trackOff, trackOn, progress);
        trackPaint.setColor(trackColor);
        canvas.drawRoundRect(rect, radius, radius, trackPaint);

        float thumbRadius = thumbSize / 2f;
        float leftX = inset + thumbRadius;
        float rightX = w - inset - thumbRadius;
        float cx = leftX + (rightX - leftX) * progress;
        float cy = top + h / 2f;
        // While the thumb slides it stretches sideways, and a press makes it
        // swell a touch; both settle back to the plain round thumb.
        float halfW = thumbRadius * (1f + 0.24f * motion) * (1f + 0.06f * press);
        float halfH = thumbRadius * (1f + 0.035f * press);
        rect.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH);

        // Soft little shadow below the thumb.
        shadowPaint.setShadowLayer(dp(2, density),
                0f, dp(1, density), 0x33000000);
        thumbPaint.setColor(blend(thumbOff, thumbOn, progress));
        canvas.drawRoundRect(rect, halfH, halfH, shadowPaint);
        shadowPaint.clearShadowLayer();
        canvas.drawRoundRect(rect, halfH, halfH, thumbPaint);
    }

    private static int blend(int from, int to, float fraction) {
        float f = Math.max(0f, Math.min(1f, fraction));
        int a = (int) (android.graphics.Color.alpha(from)
                + (android.graphics.Color.alpha(to) - android.graphics.Color.alpha(from)) * f);
        int r = (int) (android.graphics.Color.red(from)
                + (android.graphics.Color.red(to) - android.graphics.Color.red(from)) * f);
        int g = (int) (android.graphics.Color.green(from)
                + (android.graphics.Color.green(to) - android.graphics.Color.green(from)) * f);
        int b = (int) (android.graphics.Color.blue(from)
                + (android.graphics.Color.blue(to) - android.graphics.Color.blue(from)) * f);
        return android.graphics.Color.argb(a, r, g, b);
    }

    @Override
    public void onInitializeAccessibilityEvent(AccessibilityEvent event) {
        super.onInitializeAccessibilityEvent(event);
        event.setClassName("android.widget.Switch");
        event.setChecked(checked);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Switch");
        info.setCheckable(true);
        info.setChecked(checked);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        if (pressAnimator != null) {
            pressAnimator.cancel();
            pressAnimator = null;
        }
        super.onDetachedFromWindow();
    }
}
