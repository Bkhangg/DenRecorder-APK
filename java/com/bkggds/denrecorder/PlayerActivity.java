package com.bkggds.denrecorder;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;

import java.util.Locale;

/**
 * Plays a recording right inside the app. The layout follows the gallery-style
 * player in the design: a glass back/title bar at the top, one glass pill with
 * previous, play/pause and next in the middle, and a single progress row at the
 * bottom (current time, slider, total time) over a dark scrim.
 */
public class PlayerActivity extends Activity {

    public static final String EXTRA_URI = "com.bkggds.denrecorder.extra.PLAYER_URI";
    public static final String EXTRA_TITLE = "com.bkggds.denrecorder.extra.PLAYER_TITLE";

    private static final int TEXT = Color.parseColor("#FAFAFA");
    private static final int MUTED = Color.parseColor("#D4D4D8");
    private static final int GLASS = Color.parseColor("#CC1C1D20");
    private static final int GLASS_BORDER = Color.parseColor("#40FFFFFF");
    private static final int PILL = Color.parseColor("#7A1C1D20");
    private static final int PILL_BORDER = Color.parseColor("#33FFFFFF");
    private static final int TRACK = Color.parseColor("#66FFFFFF");

    private static final int SEEK_STEP_MS = 10_000;

    private VideoView videoView;
    private ImageView playButton;
    private ImageView rotateButton;
    private android.view.GestureDetector gestures;
    private TextView seekHint;
    private LinearLayout topBar;
    private LinearLayout bottomBar;
    private LinearLayout centerPill;
    private SeekBar seekBar;
    private TextView currentTimeView;
    private TextView totalTimeView;
    private TextView errorView;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean dragging;
    private boolean prepared;
    private boolean controlsVisible = true;
    private boolean finished;
    private boolean iconShowsPause;
    private boolean hidePending;

    private final Runnable hideControls = new Runnable() {
        @Override
        public void run() {
            hidePending = false;
            if (videoView != null && videoView.isPlaying() && !dragging && !finished) {
                setControlsVisible(false);
            }
        }
    };

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateProgress();
            handler.postDelayed(this, 250);
        }
    };

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        Uri uri = null;
        try {
            uri = getIntent().getData();
        } catch (Exception ignored) { }
        if (uri == null) {
            finish();
            return;
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.setClipChildren(false);
        setContentView(root);

        videoView = new VideoView(this);
        root.addView(videoView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER));

        topBar = createTopBar();
        root.addView(topBar, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        centerPill = createCenterPill();
        root.addView(centerPill, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        seekHint = new TextView(this);
        seekHint.setTextColor(TEXT);
        seekHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        seekHint.setTypeface(Typeface.DEFAULT_BOLD);
        seekHint.setGravity(Gravity.CENTER);
        seekHint.setBackground(round(PILL, 16, PILL_BORDER));
        seekHint.setPadding(dp(16), dp(9), dp(16), dp(9));
        seekHint.setAlpha(0f);
        seekHint.setTranslationY(-dp(86));
        root.addView(seekHint, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        errorView = new TextView(this);
        errorView.setText(getString(R.string.player_error));
        errorView.setTextColor(MUTED);
        errorView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        errorView.setGravity(Gravity.CENTER);
        errorView.setVisibility(View.GONE);
        root.addView(errorView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        bottomBar = createBottomBar();
        root.addView(bottomBar, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int l;
            int t;
            int r;
            int b;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                        android.view.WindowInsets.Type.systemBars()
                                | android.view.WindowInsets.Type.displayCutout());
                l = bars.left;
                t = bars.top;
                r = bars.right;
                b = bars.bottom;
            } else {
                l = insets.getSystemWindowInsetLeft();
                t = insets.getSystemWindowInsetTop();
                r = insets.getSystemWindowInsetRight();
                b = insets.getSystemWindowInsetBottom();
            }
            applyInsets(l, Math.max(t, statusBarHeight()), r,
                    Math.max(b, navigationBarHeight()));
            return insets;
        });
        applyInsets(0, statusBarHeight(), 0, navigationBarHeight());
        root.requestApplyInsets();

        // One tap shows or hides the controls, two taps seek by ten seconds
        // (left side back, right side on, in the middle play/pause).
        gestures = new android.view.GestureDetector(this,
                new android.view.GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onSingleTapConfirmed(MotionEvent event) {
                        if (!controlsVisible) {
                            setControlsVisible(true);
                        } else if (videoView != null && videoView.isPlaying()) {
                            setControlsVisible(false);
                        }
                        return true;
                    }

                    @Override
                    public boolean onDoubleTap(MotionEvent event) {
                        if (!prepared) return false;
                        int width = root.getWidth();
                        if (event.getX() < width / 3f) {
                            seekBy(-SEEK_STEP_MS);
                        } else if (event.getX() > width * 2f / 3f) {
                            seekBy(SEEK_STEP_MS);
                        } else {
                            togglePlay();
                        }
                        return true;
                    }
                });
        View.OnTouchListener gestureTouch = (v, event) -> {
            gestures.onTouchEvent(event);
            return true;
        };
        root.setOnTouchListener(gestureTouch);
        videoView.setOnTouchListener(gestureTouch);

        videoView.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer player) {
                prepared = true;
                seekBar.setMax(Math.max(1, videoView.getDuration()));
                videoView.start();
                updateProgress();
                setControlsVisible(true);
            }
        });
        videoView.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override
            public void onCompletion(MediaPlayer player) {
                finished = true;
                setPlayingIcon(false);
                setControlsVisible(true);
                updateProgress();
            }
        });
        videoView.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer player, int what, int extra) {
                prepared = false;
                errorView.setVisibility(View.VISIBLE);
                if (centerPill != null) centerPill.setVisibility(View.GONE);
                setPlayingIcon(false);
                setControlsVisible(true);
                return true;
            }
        });

        videoView.setVideoURI(uri);
        handler.post(tick);
    }

    /** Keeps the bars clear of the status and navigation bars. */
    private void applyInsets(int left, int top, int right, int bottom) {
        if (topBar != null) {
            topBar.setPadding(left + dp(14), top + dp(10), right + dp(14), dp(28));
        }
        if (bottomBar != null) {
            bottomBar.setPadding(left + dp(18), dp(40), right + dp(18), bottom + dp(16));
        }
    }

    private LinearLayout createTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xB3000000, 0x00000000}));

        // Round glass back button, like the gallery player.
        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_back);
        back.setColorFilter(TEXT);
        back.setBackground(round(GLASS, 22, GLASS_BORDER));
        back.setPadding(dp(10), dp(10), dp(10), dp(10));
        back.setContentDescription(getString(R.string.player_close));
        back.setOnClickListener(v -> finish());
        pressEffect(back, 0.92f);
        bar.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));

        // The long glass pill holds the title and the rotate button.
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(round(GLASS, 22, GLASS_BORDER));
        pill.setPadding(dp(18), 0, dp(4), 0);
        pill.setClickable(true);
        LinearLayout.LayoutParams pillParams = new LinearLayout.LayoutParams(
                0, dp(44), 1f);
        pillParams.setMargins(dp(10), 0, 0, 0);
        bar.addView(pill, pillParams);

        TextView title = new TextView(this);
        title.setText(intentTitle());
        title.setTextColor(TEXT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        pill.addView(title, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        // Turns the player itself, so a phone with rotation lock on still gets
        // the landscape view.
        rotateButton = new ImageView(this);
        rotateButton.setImageResource(R.drawable.ic_rotate);
        rotateButton.setColorFilter(TEXT);
        rotateButton.setBackground(round(0x1FFFFFFF, 18, 0));
        rotateButton.setPadding(dp(8), dp(8), dp(8), dp(8));
        rotateButton.setContentDescription(getString(R.string.player_rotate));
        rotateButton.setOnClickListener(v -> toggleOrientation());
        pressEffect(rotateButton, 0.92f);
        pill.addView(rotateButton, new LinearLayout.LayoutParams(dp(38), dp(38)));
        return bar;
    }

    /** The single glass pill in the middle: previous, play/pause, next. */
    private LinearLayout createCenterPill() {
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(round(PILL, 30, PILL_BORDER));
        pill.setPadding(dp(8), dp(5), dp(8), dp(5));
        pill.setElevation(dp(6));
        pill.setClickable(true);

        ImageView prev = new ImageView(this);
        prev.setImageResource(R.drawable.ic_skip_prev);
        prev.setColorFilter(TEXT);
        prev.setPadding(dp(11), dp(11), dp(11), dp(11));
        prev.setBackground(round(0x00000000, 22, 0));
        prev.setContentDescription(getString(R.string.player_seek_back));
        prev.setOnClickListener(v -> seekBy(-SEEK_STEP_MS));
        pressEffect(prev, 0.9f);
        pill.addView(prev, new LinearLayout.LayoutParams(dp(46), dp(46)));

        playButton = new ImageView(this);
        playButton.setImageResource(R.drawable.ic_play);
        playButton.setColorFilter(TEXT);
        playButton.setBackground(round(0x26FFFFFF, 26, 0));
        playButton.setPadding(dp(13), dp(13), dp(13), dp(13));
        playButton.setContentDescription(getString(R.string.player_play));
        playButton.setOnClickListener(v -> togglePlay());
        pressEffect(playButton, 0.9f);
        LinearLayout.LayoutParams playParams =
                new LinearLayout.LayoutParams(dp(52), dp(52));
        playParams.setMargins(dp(6), 0, dp(6), 0);
        pill.addView(playButton, playParams);

        ImageView next = new ImageView(this);
        next.setImageResource(R.drawable.ic_skip_next);
        next.setColorFilter(TEXT);
        next.setPadding(dp(11), dp(11), dp(11), dp(11));
        next.setBackground(round(0x00000000, 22, 0));
        next.setContentDescription(getString(R.string.player_seek_forward));
        next.setOnClickListener(v -> seekBy(SEEK_STEP_MS));
        pressEffect(next, 0.9f);
        pill.addView(next, new LinearLayout.LayoutParams(dp(46), dp(46)));
        return pill;
    }

    /** One row at the bottom: current time, slider, total time. */
    private LinearLayout createBottomBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, 0xD9000000}));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        Typeface timeFace = Typeface.create("sans-serif-medium", Typeface.NORMAL);

        currentTimeView = new TextView(this);
        currentTimeView.setText("00:00");
        currentTimeView.setTextColor(TEXT);
        currentTimeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        currentTimeView.setTypeface(timeFace);
        row.addView(currentTimeView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        seekBar = new SeekBar(this);
        seekBar.setSplitTrack(false);
        seekBar.setPadding(0, dp(4), 0, dp(4));
        seekBar.setProgressTintList(ColorStateList.valueOf(TEXT));
        seekBar.setThumbTintList(ColorStateList.valueOf(TEXT));
        seekBar.setProgressBackgroundTintList(ColorStateList.valueOf(TRACK));
        LinearLayout.LayoutParams seekParams =
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        seekParams.setMargins(dp(12), 0, dp(12), 0);
        row.addView(seekBar, seekParams);

        totalTimeView = new TextView(this);
        totalTimeView.setText("00:00");
        totalTimeView.setTextColor(TEXT);
        totalTimeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        totalTimeView.setTypeface(timeFace);
        row.addView(totalTimeView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        bar.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar1, int progress, boolean fromUser) {
                if (fromUser) currentTimeView.setText(length(progress));
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar1) {
                dragging = true;
                cancelHide();
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar1) {
                dragging = false;
                if (prepared) videoView.seekTo(bar1.getProgress());
                finished = false;
                if (videoView != null && videoView.isPlaying()) {
                    scheduleHide();
                }
            }
        });
        return bar;
    }

    /**
     * Flips between portrait and landscape. setRequestedOrientation is used on
     * purpose: it is not affected by the phone's own rotation lock.
     */
    private void toggleOrientation() {
        try {
            boolean landscape = getResources().getConfiguration().orientation
                    == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
            setRequestedOrientation(landscape
                    ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        } catch (Exception ignored) { }
    }

    /** Jumps ten seconds back or on, with a short hint pill. */
    private void seekBy(int delta) {
        if (!prepared) return;
        int position = videoView.getCurrentPosition();
        int duration = Math.max(1, videoView.getDuration());
        int target = Math.max(0, Math.min(duration, position + delta));
        videoView.seekTo(target);
        finished = false;
        updateProgress();
        showSeekHint(delta < 0 ? R.string.player_seek_back : R.string.player_seek_forward);
        if (videoView.isPlaying()) {
            scheduleHide();
        }
    }

    /** A short "« 10s" pill so the jump is visible. */
    private void showSeekHint(int textRes) {
        if (seekHint == null) return;
        seekHint.animate().cancel();
        seekHint.setText(getString(textRes));
        seekHint.setAlpha(1f);
        seekHint.animate().alpha(0f).setStartDelay(500).setDuration(400).start();
    }

    private String intentTitle() {
        try {
            String title = getIntent().getStringExtra(EXTRA_TITLE);
            if (title != null && !title.isEmpty()) return title;
        } catch (Exception ignored) { }
        return getString(R.string.nav_recordings);
    }

    private void togglePlay() {
        if (!prepared) return;
        if (videoView.isPlaying()) {
            videoView.pause();
            setPlayingIcon(false);
            setControlsVisible(true);
            return;
        }
        if (finished) {
            // A finished player needs its seek to land before it will start
            // again, otherwise start() can be dropped and the button seems dead.
            finished = false;
            videoView.seekTo(0);
            setPlayingIcon(true);
            setControlsVisible(true);
            videoView.postDelayed(this::startAfterRewind, 140);
            return;
        }
        videoView.start();
        setPlayingIcon(true);
        setControlsVisible(true);
    }

    /** Starts the rewind from the end once the seek has been handed over. */
    private void startAfterRewind() {
        if (!prepared || finished || videoView == null || videoView.isPlaying()) return;
        videoView.start();
        updateProgress();
    }

    private void setPlayingIcon(boolean playing) {
        if (playButton == null || iconShowsPause == playing) return;
        iconShowsPause = playing;
        playButton.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
        playButton.setContentDescription(getString(
                playing ? R.string.player_pause : R.string.player_play));
    }

    /** Arms the idle timer that folds the controls away while playing. */
    private void scheduleHide() {
        cancelHide();
        hidePending = true;
        handler.postDelayed(hideControls, 3000);
    }

    private void cancelHide() {
        hidePending = false;
        handler.removeCallbacks(hideControls);
    }

    private void setControlsVisible(boolean visible) {
        controlsVisible = visible;
        cancelHide();
        if (visible) {
            // Armed even if the player has not flipped to playing yet: the
            // tick below re-arms it, and hideControls only folds while playing.
            hidePending = true;
            handler.postDelayed(hideControls, 3000);
        }
        animate(topBar, visible);
        animate(bottomBar, visible);
        animate(centerPill, visible);
    }

    private void animate(View view, boolean visible) {
        if (view == null) return;
        view.animate().cancel();
        if (visible) {
            if (view.getVisibility() != View.VISIBLE) {
                view.setAlpha(0f);
                view.setVisibility(View.VISIBLE);
            }
            view.setClickable(true);
            view.animate()
                    .alpha(1f)
                    .setDuration(180)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        } else {
            view.setClickable(false);
            view.animate()
                    .alpha(0f)
                    .setDuration(160)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> {
                        if (!controlsVisible && view.getAlpha() < 0.05f) {
                            view.setVisibility(View.INVISIBLE);
                        }
                    })
                    .start();
        }
    }

    private void updateProgress() {
        if (videoView == null || !prepared || seekBar == null) return;
        int position = videoView.getCurrentPosition();
        int duration = videoView.getDuration();
        if (duration > 0 && seekBar.getMax() != duration) seekBar.setMax(duration);
        if (!dragging) seekBar.setProgress(Math.max(0, Math.min(position, seekBar.getMax())));
        currentTimeView.setText(length(position));
        totalTimeView.setText(length(Math.max(0, duration)));
        boolean playing = videoView.isPlaying();
        if (!dragging) setPlayingIcon(playing);
        if (playing && controlsVisible && !dragging && !finished && !hidePending) {
            scheduleHide();
        }
    }

    private static String length(int ms) {
        long total = Math.max(0, ms) / 1000L;
        long hours = total / 3600;
        long minutes = (total % 3600) / 60;
        long seconds = total % 60;
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }

    /** Round buttons shrink a touch while a finger is on them. */
    private void pressEffect(final View view, final float pressedScale) {
        if (view == null) return;
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().cancel();
                    v.animate().scaleX(pressedScale).scaleY(pressedScale)
                            .setDuration(90)
                            .setInterpolator(new DecelerateInterpolator())
                            .start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().cancel();
                    v.animate().scaleX(1f).scaleY(1f)
                            .setDuration(150)
                            .setInterpolator(new android.view.animation.OvershootInterpolator(1.6f))
                            .start();
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    private GradientDrawable round(int color, float radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if (stroke != 0) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private int statusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(24);
    }

    private int navigationBarHeight() {
        int id = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(24);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (videoView != null) {
            try {
                if (videoView.isPlaying()) videoView.pause();
            } catch (Exception ignored) { }
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (videoView != null) {
            try {
                videoView.stopPlayback();
            } catch (Exception ignored) { }
        }
        super.onDestroy();
    }

    /** Opens a recording in the player. */
    public static void open(Context context, Uri uri, String title) {
        Intent intent = new Intent(context, PlayerActivity.class)
                .setData(uri)
                .putExtra(EXTRA_TITLE, title)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        context.startActivity(intent);
    }
}
