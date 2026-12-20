package com.bkggds.denrecorder;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.Toast;

/**
 * Full-screen 3-2-1 countdown shown before a recording starts. It draws over
 * whatever app is on screen (when "display over other apps" is allowed) and
 * removes itself before the first frame of the recording is captured, so it
 * never ends up in the video. Without the overlay permission it falls back to
 * a short toast for each number.
 */
final class CountdownOverlay {

    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int badgeSize;

    private WindowManager windowManager;
    private FrameLayout root;
    private CountdownView badge;
    private boolean attached;
    private boolean active;
    private int remaining;
    private Runnable onDone;
    private ValueAnimator ringAnimator;
    private ValueAnimator pulseAnimator;

    CountdownOverlay(Context context) {
        this.context = context.getApplicationContext();
        this.badgeSize = (int) (context.getResources().getDisplayMetrics().density * 176 + 0.5f);
    }

    /** Shows {@code seconds}, then calls {@code done} on the main thread. */
    void start(int seconds, Runnable done) {
        cancel();
        active = true;
        remaining = Math.max(1, seconds);
        onDone = done;
        attach();
        tick.run();
    }

    /** Stops immediately without calling the finished callback. */
    void cancel() {
        active = false;
        onDone = null;
        handler.removeCallbacks(tick);
        detach();
    }

    boolean isActive() {
        return active;
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!active) return;
            if (remaining <= 0) {
                finish();
                return;
            }
            showNumber(remaining);
            if (!attached) {
                try {
                    Toast.makeText(context,
                            context.getString(R.string.countdown_toast, remaining),
                            Toast.LENGTH_SHORT).show();
                } catch (Exception ignored) { }
            }
            remaining--;
            handler.postDelayed(this, 1000L);
        }
    };

    private void finish() {
        active = false;
        handler.removeCallbacks(tick);
        detach();
        Runnable done = onDone;
        onDone = null;
        if (done != null) done.run();
    }

    private void showNumber(int number) {
        if (attached && badge != null) {
            badge.setNumber(String.valueOf(number));
            badge.setProgress(1f);
            if (ringAnimator != null) ringAnimator.cancel();
            ringAnimator = ValueAnimator.ofFloat(1f, 0f);
            ringAnimator.setDuration(1000L);
            ringAnimator.addUpdateListener(a -> badge.setProgress((float) a.getAnimatedValue()));
            ringAnimator.start();

            if (pulseAnimator != null) pulseAnimator.cancel();
            pulseAnimator = ValueAnimator.ofFloat(1.28f, 1f);
            pulseAnimator.setDuration(230L);
            pulseAnimator.setInterpolator(new DecelerateInterpolator());
            pulseAnimator.addUpdateListener(a -> {
                float s = (float) a.getAnimatedValue();
                badge.setScaleX(s);
                badge.setScaleY(s);
            });
            pulseAnimator.start();
        }
    }

    private void attach() {
        if (attached) return;
        try {
            windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            if (windowManager == null) return;
            root = new FrameLayout(context);
            root.setBackgroundColor(0x55000000);
            badge = new CountdownView(context, context.getString(R.string.countdown_title));
            FrameLayout.LayoutParams badgeParams =
                    new FrameLayout.LayoutParams(badgeSize, badgeSize, Gravity.CENTER);
            root.addView(badge, badgeParams);
            root.setClickable(false);
            root.setFocusable(false);

            int type = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.CENTER;
            if (Build.VERSION.SDK_INT >= 28) {
                lp.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            }
            windowManager.addView(root, lp);
            attached = true;
        } catch (Exception e) {
            attached = false;
            root = null;
            badge = null;
            windowManager = null;
        }
    }

    private void detach() {
        if (ringAnimator != null) {
            ringAnimator.cancel();
            ringAnimator = null;
        }
        if (pulseAnimator != null) {
            pulseAnimator.cancel();
            pulseAnimator = null;
        }
        if (attached && root != null && windowManager != null) {
            try { windowManager.removeViewImmediate(root); } catch (Exception ignored) { }
        }
        attached = false;
        root = null;
        badge = null;
        windowManager = null;
    }

    /** A dark round badge with a light accent ring and the big countdown number. */
    private static final class CountdownView extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint numberPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF oval = new RectF();
        private final float stroke;
        private final String label;
        private String number = "";
        private float progress = 1f;

        CountdownView(Context context, String label) {
            super(context);
            this.label = label == null ? "" : label;
            float density = context.getResources().getDisplayMetrics().density;
            stroke = 5f * density;
            bgPaint.setColor(0xEE141417);
            trackPaint.setStyle(Paint.Style.STROKE);
            trackPaint.setStrokeWidth(stroke);
            trackPaint.setColor(0x33FFFFFF);
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(stroke);
            ringPaint.setStrokeCap(Paint.Cap.ROUND);
            ringPaint.setColor(Color.parseColor("#FAFAFA"));
            numberPaint.setColor(Color.WHITE);
            numberPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            numberPaint.setTextAlign(Paint.Align.CENTER);
            numberPaint.setTextSize(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP, 66f,
                    context.getResources().getDisplayMetrics()));
            labelPaint.setColor(0xCCFFFFFF);
            labelPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            labelPaint.setTextAlign(Paint.Align.CENTER);
            labelPaint.setLetterSpacing(0.07f);
            labelPaint.setTextSize(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP, 10.5f,
                    context.getResources().getDisplayMetrics()));
        }

        void setNumber(String value) {
            number = value == null ? "" : value;
            invalidate();
        }

        void setProgress(float value) {
            progress = Math.max(0f, Math.min(1f, value));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            float cx = w / 2f;
            float cy = h / 2f;
            float inset = stroke / 2f + 1f;
            float radius = Math.min(w, h) / 2f - inset;
            canvas.drawCircle(cx, cy, radius, bgPaint);

            oval.set(cx - radius, cy - radius, cx + radius, cy + radius);
            canvas.drawArc(oval, -90f, 360f, false, trackPaint);
            if (progress > 0.001f) {
                canvas.drawArc(oval, -90f, 360f * progress, false, ringPaint);
            }

            // Number sits a little above the middle, the label below it.
            Paint.FontMetrics numberMetrics = numberPaint.getFontMetrics();
            float numberY = cy - (numberMetrics.ascent + numberMetrics.descent) / 2f - radius * 0.14f;
            canvas.drawText(number, cx, numberY, numberPaint);

            Paint.FontMetrics labelMetrics = labelPaint.getFontMetrics();
            float labelY = cy + radius * 0.42f - (labelMetrics.ascent + labelMetrics.descent) / 2f;
            canvas.drawText(label.toUpperCase(), cx, labelY, labelPaint);
        }
    }
}
