package com.bkggds.denrecorder;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Plays a recording right inside the app. The layout follows the gallery-style
 * player in the design: a glass back/title bar at the top, one glass pill with
 * previous, play/pause and next in the middle, and a single progress row at the
 * bottom (current time, slider, total time) over a dark scrim.
 *
 * Highlight markers are drawn as amber ticks on the slider; the row under it
 * steps between markers, opens the marker sheet and adds a marker at the
 * current position. Everything stays compact under 360dp (small floating
 * windows): long labels are dropped and the badge shows just "3 ⚑".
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
    private static final int MARKER_AMBER = Color.parseColor("#F59E0B");
    private static final int MARKER_TEXT = Color.parseColor("#FDE68A");

    // Flat, minimal white sheet palette.
    private static final int SHEET_BG = Color.parseColor("#FFFFFF");
    private static final int SHEET_BORDER = Color.parseColor("#E4E4E7");
    private static final int SHEET_INK = Color.parseColor("#09090B");
    private static final int SHEET_MUTED = Color.parseColor("#71717A");
    private static final int SHEET_SOFT = Color.parseColor("#FAFAFA");
    private static final int SHEET_ACTIVE = Color.parseColor("#FEF3C7");

    private static final int SEEK_STEP_MS = 10_000;
    private static final int MATCH = FrameLayout.LayoutParams.MATCH_PARENT;
    private static final int WRAP = FrameLayout.LayoutParams.WRAP_CONTENT;

    private FrameLayout root;
    private VideoView videoView;
    private ImageView playButton;
    private ImageView rotateButton;
    private android.view.GestureDetector gestures;
    private TextView seekHint;
    private LinearLayout topBar;
    private LinearLayout bottomBar;
    private LinearLayout centerPill;
    private MarkerSeekBar seekBar;
    private TextView currentTimeView;
    private TextView totalTimeView;
    private TextView errorView;

    // Marker controls under the slider.
    private LinearLayout markerRow;
    private ImageView prevMarkerButton;
    private ImageView nextMarkerButton;
    private TextView markerBadge;
    private TextView addMarkerButton;

    // Marker bottom sheet.
    private FrameLayout sheetScrim;
    private LinearLayout sheetPanel;
    private ScrollView sheetScroll;
    private LinearLayout sheetList;
    private TextView sheetCountView;
    private final List<View> sheetRows = new ArrayList<>();
    private int sheetActiveIndex = -1;

    private String videoKey = "";
    private final List<Highlights.Marker> markers = new ArrayList<>();
    private boolean sheetOpen;
    private boolean compactMarkers;
    private android.window.OnBackInvokedCallback backCallback;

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
            if (videoView != null && videoView.isPlaying() && !dragging
                    && !finished && !sheetOpen) {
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
        videoKey = Highlights.resolveKey(this, uri);

        root = new FrameLayout(this);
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

        // Marker sheet: a flat white panel sliding up from the bottom, over a
        // dim scrim. Built once; the list rows are rebuilt when markers change.
        sheetScrim = new FrameLayout(this);
        sheetScrim.setBackgroundColor(0x99000000);
        sheetScrim.setVisibility(View.GONE);
        sheetScrim.setClickable(true);
        sheetScrim.setOnClickListener(v -> closeMarkerSheet());
        root.addView(sheetScrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        sheetPanel = buildMarkerSheet();
        sheetScrim.addView(sheetPanel, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            boolean compact = computeCompact();
            if (compact != compactMarkers) updateMarkerControls();
            if (seekBar != null) seekBar.invalidate();
        });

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
                refreshMarkers();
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
        updateMarkerControls();
        handler.post(tick);
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                backCallback = () -> {
                    if (sheetOpen) closeMarkerSheet();
                    else finish();
                };
                getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                        android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, backCallback);
            } catch (Exception ignored) { }
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (root != null) {
            root.requestApplyInsets();
            root.post(() -> {
                updateMarkerControls();
                if (seekBar != null) seekBar.invalidate();
                if (sheetOpen) rebuildSheetContent();
            });
        }
    }

    @Override
    public void onBackPressed() {
        if (sheetOpen) {
            closeMarkerSheet();
            return;
        }
        super.onBackPressed();
    }

    /** Keeps the bars clear of the status and navigation bars. */
    private void applyInsets(int left, int top, int right, int bottom) {
        if (topBar != null) {
            topBar.setPadding(left + dp(14), top + dp(10), right + dp(14), dp(28));
        }
        if (bottomBar != null) {
            bottomBar.setPadding(left + dp(18), dp(40), right + dp(18), bottom + dp(16));
        }
        if (sheetPanel != null) {
            sheetPanel.setPadding(dp(16), dp(8), dp(16), bottom + dp(16));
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
        title.setEllipsize(TextUtils.TruncateAt.END);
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

    /** One row at the bottom: current time, slider with marker ticks, total time. */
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
        currentTimeView.setFontFeatureSettings("tnum");
        row.addView(currentTimeView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        seekBar = new MarkerSeekBar(this);
        seekBar.setSplitTrack(false);
        seekBar.setPadding(0, dp(4), 0, dp(4));
        seekBar.setProgressTintList(ColorStateList.valueOf(TEXT));
        seekBar.setThumbTintList(ColorStateList.valueOf(TEXT));
        seekBar.setProgressBackgroundTintList(ColorStateList.valueOf(TRACK));
        seekBar.setMarkerTapListener((index, timestamp) -> jumpToMarker(index));
        LinearLayout.LayoutParams seekParams =
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        seekParams.setMargins(dp(12), 0, dp(12), 0);
        row.addView(seekBar, seekParams);

        totalTimeView = new TextView(this);
        totalTimeView.setText("00:00");
        totalTimeView.setTextColor(TEXT);
        totalTimeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        totalTimeView.setTypeface(timeFace);
        totalTimeView.setFontFeatureSettings("tnum");
        row.addView(totalTimeView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        bar.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        // Marker row: previous/next, count badge opening the sheet, add here.
        markerRow = new LinearLayout(this);
        markerRow.setOrientation(LinearLayout.HORIZONTAL);
        markerRow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);

        prevMarkerButton = markerStepButton(R.drawable.ic_skip_prev,
                R.string.player_marker_prev, v -> stepMarker(false));
        markerRow.addView(prevMarkerButton, new LinearLayout.LayoutParams(dp(34), dp(34)));

        nextMarkerButton = markerStepButton(R.drawable.ic_skip_next,
                R.string.player_marker_next, v -> stepMarker(true));
        LinearLayout.LayoutParams nextParams =
                new LinearLayout.LayoutParams(dp(34), dp(34));
        nextParams.setMargins(dp(6), 0, 0, 0);
        markerRow.addView(nextMarkerButton, nextParams);

        markerBadge = new TextView(this);
        markerBadge.setTextColor(MARKER_TEXT);
        markerBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        markerBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        markerBadge.setFontFeatureSettings("tnum");
        markerBadge.setGravity(Gravity.CENTER);
        markerBadge.setBackground(round(GLASS, 17, 0x99F59E0B));
        markerBadge.setPadding(dp(12), dp(7), dp(12), dp(7));
        markerBadge.setClickable(true);
        markerBadge.setFocusable(true);
        markerBadge.setOnClickListener(v -> openMarkerSheet());
        pressEffect(markerBadge, 0.95f);
        LinearLayout.LayoutParams badgeParams =
                new LinearLayout.LayoutParams(WRAP, LinearLayout.LayoutParams.WRAP_CONTENT);
        badgeParams.setMargins(dp(8), 0, 0, 0);
        markerRow.addView(markerBadge, badgeParams);

        addMarkerButton = new TextView(this);
        addMarkerButton.setText(getString(R.string.player_add_marker));
        addMarkerButton.setTextColor(TEXT);
        addMarkerButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        addMarkerButton.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        addMarkerButton.setGravity(Gravity.CENTER);
        addMarkerButton.setBackground(round(GLASS, 17, GLASS_BORDER));
        addMarkerButton.setPadding(dp(12), dp(7), dp(12), dp(7));
        addMarkerButton.setClickable(true);
        addMarkerButton.setFocusable(true);
        addMarkerButton.setOnClickListener(v -> addMarkerAtCurrentPosition());
        pressEffect(addMarkerButton, 0.95f);
        LinearLayout.LayoutParams addParams =
                new LinearLayout.LayoutParams(WRAP, LinearLayout.LayoutParams.WRAP_CONTENT);
        addParams.setMargins(dp(8), 0, 0, 0);
        markerRow.addView(addMarkerButton, addParams);

        LinearLayout.LayoutParams markerRowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        markerRowParams.setMargins(0, dp(8), 0, 0);
        bar.addView(markerRow, markerRowParams);

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar1, int progress, boolean fromUser) {
                if (fromUser) {
                    currentTimeView.setText(length(progress));
                    updateSheetActive();
                }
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

    private ImageView markerStepButton(int iconRes, int descriptionRes,
                                       View.OnClickListener click) {
        ImageView button = new ImageView(this);
        button.setImageResource(iconRes);
        button.setColorFilter(MARKER_AMBER);
        button.setBackground(round(GLASS, 17, GLASS_BORDER));
        button.setPadding(dp(8), dp(8), dp(8), dp(8));
        button.setContentDescription(getString(descriptionRes));
        button.setOnClickListener(click);
        pressEffect(button, 0.92f);
        return button;
    }

    // ----- Highlight markers -----

    private boolean computeCompact() {
        int width = root != null ? root.getWidth() : 0;
        if (width > 0) return width < dp(360);
        return getResources().getConfiguration().screenWidthDp < 360;
    }

    private void refreshMarkers() {
        List<Highlights.Marker> fresh = Highlights.getMarkers(this, videoKey);
        markers.clear();
        markers.addAll(fresh);
        if (seekBar != null) {
            long[] times = new long[markers.size()];
            for (int i = 0; i < markers.size(); i++) {
                times[i] = markers.get(i).timestampMs;
            }
            long duration = prepared && videoView != null
                    ? Math.max(0, videoView.getDuration()) : 0;
            seekBar.setMarkers(times, duration);
        }
        updateMarkerControls();
        if (sheetOpen) rebuildSheetContent();
    }

    /** Compact layout hides long labels but keeps ticks and the count badge. */
    private void updateMarkerControls() {
        if (markerRow == null) return;
        compactMarkers = computeCompact();
        int count = markers.size();
        if (count == 0) {
            prevMarkerButton.setVisibility(View.GONE);
            nextMarkerButton.setVisibility(View.GONE);
            markerBadge.setVisibility(View.GONE);
            // A video without markers only offers the small "+ ⚑".
            addMarkerButton.setVisibility(View.VISIBLE);
            addMarkerButton.setText(getString(R.string.player_add_marker_compact));
            return;
        }
        prevMarkerButton.setVisibility(View.VISIBLE);
        nextMarkerButton.setVisibility(View.VISIBLE);
        markerBadge.setVisibility(View.VISIBLE);
        addMarkerButton.setVisibility(View.VISIBLE);
        markerBadge.setText(compactMarkers
                ? getString(R.string.player_marker_compact, count)
                : getString(R.string.marker_badge_count, count));
        addMarkerButton.setText(getString(compactMarkers
                ? R.string.player_add_marker_compact
                : R.string.player_add_marker));
    }

    private void jumpToMarker(int index) {
        if (!prepared || index < 0 || index >= markers.size()) return;
        Highlights.Marker marker = markers.get(index);
        int duration = Math.max(1, videoView.getDuration());
        int target = (int) Math.max(0L, Math.min((long) duration, marker.timestampMs));
        videoView.seekTo(target);
        finished = false;
        updateProgress();
        showHint(getString(R.string.player_marker_line,
                Highlights.formatTime(marker.timestampMs), marker.label));
        if (videoView.isPlaying()) scheduleHide();
    }

    private void stepMarker(boolean forward) {
        if (!prepared || markers.isEmpty()) return;
        long position = videoView.getCurrentPosition();
        int target = -1;
        if (forward) {
            for (int i = 0; i < markers.size(); i++) {
                if (markers.get(i).timestampMs > position + 200L) {
                    target = i;
                    break;
                }
            }
            if (target < 0) target = 0;
        } else {
            for (int i = markers.size() - 1; i >= 0; i--) {
                if (markers.get(i).timestampMs < position - 200L) {
                    target = i;
                    break;
                }
            }
            if (target < 0) target = markers.size() - 1;
        }
        jumpToMarker(target);
    }

    private void addMarkerAtCurrentPosition() {
        if (!prepared || videoView == null || videoKey == null || videoKey.isEmpty()) return;
        int duration = Math.max(0, videoView.getDuration());
        long position = Math.max(0L, Math.min((long) duration, videoView.getCurrentPosition()));
        String label = Highlights.nextDefaultLabel(this, videoKey);
        Highlights.Marker added = Highlights.addMarker(this, videoKey, position, label);
        if (added == null) return;
        refreshMarkers();
        updateProgress();
        cancelHide();
        if (videoView.isPlaying()) scheduleHide();
        showHint(getString(R.string.player_marker_added, Highlights.formatTime(position)));
    }

    // ----- Marker bottom sheet -----

    private LinearLayout buildMarkerSheet() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable background = new GradientDrawable();
        background.setColor(SHEET_BG);
        float radius = dp(16);
        background.setCornerRadii(new float[]{radius, radius, radius, radius, 0, 0, 0, 0});
        background.setStroke(dp(1), SHEET_BORDER);
        panel.setBackground(background);
        panel.setPadding(dp(16), dp(8), dp(16), dp(16));
        panel.setClickable(true);
        panel.setElevation(dp(12));

        View handle = new View(this);
        handle.setBackground(round(SHEET_BORDER, 2, 0));
        LinearLayout.LayoutParams handleParams =
                new LinearLayout.LayoutParams(dp(36), dp(4));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        handleParams.setMargins(0, dp(2), 0, dp(10));
        panel.addView(handle, handleParams);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(getString(R.string.player_marker_sheet_title));
        title.setTextColor(SHEET_INK);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setSingleLine(true);
        header.addView(title, new LinearLayout.LayoutParams(0, WRAP, 1f));

        sheetCountView = new TextView(this);
        sheetCountView.setTextColor(SHEET_MUTED);
        sheetCountView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sheetCountView.setFontFeatureSettings("tnum");
        sheetCountView.setPadding(dp(8), 0, dp(4), 0);
        header.addView(sheetCountView, new LinearLayout.LayoutParams(WRAP, WRAP));

        ImageView close = new ImageView(this);
        close.setImageResource(R.drawable.ic_close);
        close.setColorFilter(SHEET_MUTED);
        close.setPadding(dp(8), dp(8), dp(8), dp(8));
        close.setContentDescription(getString(R.string.player_close));
        close.setOnClickListener(v -> closeMarkerSheet());
        pressEffect(close, 0.9f);
        header.addView(close, new LinearLayout.LayoutParams(dp(34), dp(34)));

        LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(MATCH, WRAP);
        headerParams.setMargins(0, 0, 0, dp(8));
        panel.addView(header, headerParams);

        sheetScroll = new ScrollView(this);
        sheetScroll.setVerticalScrollBarEnabled(false);
        sheetScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sheetList = new LinearLayout(this);
        sheetList.setOrientation(LinearLayout.VERTICAL);
        sheetScroll.addView(sheetList, new FrameLayout.LayoutParams(MATCH, WRAP));
        panel.addView(sheetScroll, new LinearLayout.LayoutParams(MATCH, WRAP));

        TextView add = new TextView(this);
        add.setText(getString(R.string.player_add_marker));
        add.setTextColor(SHEET_INK);
        add.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        add.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        add.setGravity(Gravity.CENTER);
        add.setBackground(round(SHEET_SOFT, 12, SHEET_BORDER));
        add.setPadding(dp(12), dp(13), dp(12), dp(13));
        add.setClickable(true);
        add.setFocusable(true);
        add.setOnClickListener(v -> addMarkerAtCurrentPosition());
        pressEffect(add, 0.97f);
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(MATCH, WRAP);
        addParams.setMargins(0, dp(10), 0, 0);
        panel.addView(add, addParams);
        return panel;
    }

    private int activeMarkerIndex(long position) {
        if (markers.isEmpty() || !prepared) return -1;
        int best = 0;
        long bestDiff = Long.MAX_VALUE;
        for (int i = 0; i < markers.size(); i++) {
            long diff = Math.abs(markers.get(i).timestampMs - position);
            if (diff < bestDiff) {
                bestDiff = diff;
                best = i;
            }
        }
        return best;
    }

    private void rebuildSheetContent() {
        if (sheetList == null) return;
        sheetList.removeAllViews();
        sheetRows.clear();
        if (sheetCountView != null) {
            sheetCountView.setText(getString(R.string.marker_badge_count, markers.size()));
        }
        long position = prepared && videoView != null ? videoView.getCurrentPosition() : 0L;
        sheetActiveIndex = activeMarkerIndex(position);

        for (int i = 0; i < markers.size(); i++) {
            final int index = i;
            final Highlights.Marker marker = markers.get(i);
            final LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(4), dp(2), dp(4));
            row.setClickable(true);
            row.setFocusable(true);

            TextView line = new TextView(this);
            line.setText(getString(R.string.player_marker_line,
                    Highlights.formatTime(marker.timestampMs), marker.label));
            line.setTextColor(SHEET_INK);
            line.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            line.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            line.setFontFeatureSettings("tnum");
            line.setSingleLine(true);
            line.setEllipsize(TextUtils.TruncateAt.END);
            line.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(line, new LinearLayout.LayoutParams(0, dp(44), 1f));

            ImageView rename = new ImageView(this);
            rename.setImageResource(R.drawable.ic_pen);
            rename.setColorFilter(SHEET_MUTED);
            rename.setPadding(dp(8), dp(8), dp(8), dp(8));
            rename.setContentDescription(getString(R.string.player_marker_rename));
            rename.setOnClickListener(v -> showRenameMarkerDialog(marker));
            pressEffect(rename, 0.9f);
            row.addView(rename, new LinearLayout.LayoutParams(dp(36), dp(36)));

            ImageView delete = new ImageView(this);
            delete.setImageResource(R.drawable.ic_trash);
            delete.setColorFilter(Color.parseColor("#EF4444"));
            delete.setPadding(dp(8), dp(8), dp(8), dp(8));
            delete.setContentDescription(getString(R.string.player_marker_delete));
            delete.setOnClickListener(v -> confirmDeleteMarker(marker));
            pressEffect(delete, 0.9f);
            row.addView(delete, new LinearLayout.LayoutParams(dp(36), dp(36)));

            row.setOnClickListener(v -> {
                closeMarkerSheet();
                jumpToMarker(index);
            });

            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(MATCH, WRAP);
            rowParams.setMargins(0, 0, 0, dp(4));
            sheetList.addView(row, rowParams);
            sheetRows.add(row);
            styleSheetRow(i, i == sheetActiveIndex);
        }

        if (sheetScroll != null) {
            ViewGroup.LayoutParams params = sheetScroll.getLayoutParams();
            params.height = markers.size() > 5 ? dp(280) : ViewGroup.LayoutParams.WRAP_CONTENT;
            sheetScroll.setLayoutParams(params);
        }
    }

    private void styleSheetRow(int index, boolean active) {
        if (index < 0 || index >= sheetRows.size()) return;
        sheetRows.get(index).setBackground(active
                ? round(SHEET_ACTIVE, 12, Color.parseColor("#FDE68A"))
                : round(0x00000000, 12, 0));
    }

    /** Follows playback while the sheet is open: the nearest marker is lit. */
    private void updateSheetActive() {
        if (!sheetOpen || sheetRows.isEmpty() || !prepared || videoView == null) return;
        int active = activeMarkerIndex(videoView.getCurrentPosition());
        if (active == sheetActiveIndex) return;
        sheetActiveIndex = active;
        for (int i = 0; i < sheetRows.size(); i++) {
            styleSheetRow(i, i == active);
        }
    }

    private void openMarkerSheet() {
        if (sheetScrim == null || sheetPanel == null) return;
        sheetOpen = true;
        refreshMarkers();
        if (markers.isEmpty() && sheetRows.isEmpty()) {
            sheetOpen = false;
            return;
        }
        cancelHide();
        sheetPanel.animate().cancel();
        sheetScrim.animate().cancel();
        sheetScrim.setVisibility(View.VISIBLE);
        sheetScrim.setAlpha(0f);
        sheetScrim.animate().alpha(1f).setDuration(160).start();
        sheetPanel.setTranslationY(sheetHeight());
        sheetPanel.animate()
                .translationY(0f)
                .setDuration(220)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private int sheetHeight() {
        int height = root != null ? root.getHeight() : 0;
        return height > 0 ? height : dp(480);
    }

    private void closeMarkerSheet() {
        if (sheetScrim == null || sheetPanel == null || !sheetOpen) return;
        sheetOpen = false;
        sheetPanel.animate().cancel();
        sheetScrim.animate().cancel();
        sheetPanel.animate()
                .translationY(sheetHeight())
                .setDuration(180)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> {
                    if (!sheetOpen && sheetScrim != null) {
                        sheetScrim.setVisibility(View.GONE);
                    }
                })
                .start();
        sheetScrim.animate().alpha(0f).setDuration(150).start();
        if (videoView != null && videoView.isPlaying()) scheduleHide();
    }

    private void showRenameMarkerDialog(final Highlights.Marker marker) {
        final EditText input = new EditText(this);
        input.setText(marker.label);
        input.setHint(getString(R.string.player_marker_rename_hint));
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setTextColor(SHEET_INK);
        input.setHintTextColor(SHEET_MUTED);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        input.setPadding(dp(12), dp(12), dp(12), dp(12));
        input.setBackground(round(SHEET_SOFT, 10, SHEET_BORDER));
        input.setSelection(input.getText().length());
        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(dp(20), dp(8), dp(20), 0);
        wrap.addView(input, new FrameLayout.LayoutParams(MATCH, WRAP));
        try {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.player_marker_rename_title)
                    .setView(wrap)
                    .setNegativeButton(R.string.dialog_cancel, null)
                    .setPositiveButton(R.string.dialog_save, (dialog, which) -> {
                        String value = input.getText().toString().trim();
                        if (value.isEmpty()) return;
                        if (Highlights.renameMarker(PlayerActivity.this,
                                videoKey, marker.id, value)) {
                            refreshMarkers();
                            showHint(getString(R.string.player_marker_rename_done));
                        }
                    })
                    .show();
        } catch (Exception ignored) { }
    }

    private void confirmDeleteMarker(final Highlights.Marker marker) {
        try {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.player_marker_delete_title)
                    .setMessage(getString(R.string.player_marker_delete_body,
                            marker.label, Highlights.formatTime(marker.timestampMs)))
                    .setNegativeButton(R.string.dialog_cancel, null)
                    .setPositiveButton(R.string.dialog_delete, (dialog, which) -> {
                        if (Highlights.deleteMarker(PlayerActivity.this,
                                videoKey, marker.id)) {
                            refreshMarkers();
                            showHint(getString(R.string.player_marker_deleted));
                            if (markers.isEmpty()) closeMarkerSheet();
                        }
                    })
                    .show();
        } catch (Exception ignored) { }
    }

    /**
     * Flips between portrait and landscape. setRequestedOrientation is used on
     * purpose: it is not affected by the phone's own rotation lock.
     */
    private void toggleOrientation() {
        try {
            boolean landscape = getResources().getConfiguration().orientation
                    == Configuration.ORIENTATION_LANDSCAPE;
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
        showHint(getString(delta < 0
                ? R.string.player_seek_back : R.string.player_seek_forward));
        if (videoView.isPlaying()) {
            scheduleHide();
        }
    }

    /** A short pill so a seek, marker jump or marker edit is visible. */
    private void showHint(String text) {
        if (seekHint == null) return;
        seekHint.animate().cancel();
        seekHint.setText(text);
        seekHint.setAlpha(1f);
        seekHint.animate().alpha(0f).setStartDelay(800).setDuration(400).start();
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
        if (sheetOpen) return;
        hidePending = true;
        handler.postDelayed(hideControls, 3000);
    }

    private void cancelHide() {
        hidePending = false;
        handler.removeCallbacks(hideControls);
    }

    private void setControlsVisible(boolean visible) {
        if (!visible && sheetOpen) return;
        controlsVisible = visible;
        cancelHide();
        if (visible) {
            // Armed even if the player has not flipped to playing yet: the
            // tick below re-arms it, and hideControls only folds while playing.
            if (!sheetOpen) {
                hidePending = true;
                handler.postDelayed(hideControls, 3000);
            }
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
        seekBar.setDuration(Math.max(0, duration));
        if (!dragging) seekBar.setProgress(Math.max(0, Math.min(position, seekBar.getMax())));
        currentTimeView.setText(length(position));
        totalTimeView.setText(length(Math.max(0, duration)));
        boolean playing = videoView.isPlaying();
        if (!dragging) setPlayingIcon(playing);
        updateSheetActive();
        if (playing && controlsVisible && !dragging && !finished && !hidePending
                && !sheetOpen) {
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
        if (Build.VERSION.SDK_INT >= 33 && backCallback != null) {
            try {
                getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backCallback);
            } catch (Exception ignored) { }
            backCallback = null;
        }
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

    /**
     * SeekBar with highlight ticks painted over the track. A tap within 12dp
     * of a tick jumps straight to that marker; every other touch works as the
     * normal slider. Ticks are clamped inside the track so markers at 0 and at
     * the very end stay visible.
     */
    static final class MarkerSeekBar extends SeekBar {

        interface OnMarkerTapListener {
            void onMarkerTap(int index, long timestampMs);
        }

        private long[] markers = new long[0];
        private long durationMs;
        private OnMarkerTapListener listener;
        private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density;

        MarkerSeekBar(Context context) {
            super(context);
            density = context.getResources().getDisplayMetrics().density;
            tickPaint.setColor(MARKER_AMBER);
            tickPaint.setStyle(Paint.Style.FILL);
            outlinePaint.setColor(Color.parseColor("#99000000"));
            outlinePaint.setStyle(Paint.Style.FILL);
            setWillNotDraw(false);
        }

        void setMarkerTapListener(OnMarkerTapListener listener) {
            this.listener = listener;
        }

        void setMarkers(long[] timestamps, long duration) {
            markers = timestamps == null ? new long[0] : timestamps.clone();
            durationMs = Math.max(0L, duration);
            invalidate();
        }

        void setDuration(long duration) {
            long safe = Math.max(0L, duration);
            if (durationMs == safe) return;
            durationMs = safe;
            invalidate();
        }

        private float dp(float value) {
            return value * density;
        }

        private float thumbHalf() {
            Drawable thumb = getThumb();
            if (thumb != null) {
                int width = thumb.getIntrinsicWidth();
                if (width > 0) return width / 2f;
            }
            return dp(8);
        }

        private float trackLeft() {
            return getPaddingLeft() + thumbHalf();
        }

        private float trackRight() {
            return getWidth() - getPaddingRight() - thumbHalf();
        }

        @Override
        protected synchronized void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (durationMs <= 0 || markers.length == 0) return;
            float left = trackLeft();
            float right = trackRight();
            if (right <= left) return;
            float top = getPaddingTop() + dp(3);
            float bottom = getHeight() - getPaddingBottom() - dp(3);
            if (bottom <= top) return;
            float half = dp(1.5f);
            float corner = dp(3f);
            for (long timestamp : markers) {
                long clamped = Math.max(0L, Math.min(durationMs, timestamp));
                float x = left + (right - left) * ((float) clamped / (float) durationMs);
                // Markers right at 0 or at the end stay wholly inside the track.
                float cx = Math.max(left + half + dp(0.5f),
                        Math.min(right - half - dp(0.5f), x));
                float outline = dp(1f);
                canvas.drawRoundRect(cx - half - outline, top - outline,
                        cx + half + outline, bottom + outline,
                        corner, corner, outlinePaint);
                canvas.drawRoundRect(cx - half, top, cx + half, bottom,
                        half, half, tickPaint);
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            invalidate();
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN
                    && durationMs > 0 && markers.length > 0) {
                float left = trackLeft();
                float right = trackRight();
                if (right > left) {
                    float threshold = dp(12);
                    int best = -1;
                    float bestDistance = threshold + 1f;
                    float half = dp(1.5f);
                    float margin = half + dp(0.5f);
                    for (int i = 0; i < markers.length; i++) {
                        long clamped = Math.max(0L, Math.min(durationMs, markers[i]));
                        float x = left + (right - left)
                                * ((float) clamped / (float) durationMs);
                        // Match the clamped tick position used when drawing.
                        float cx = Math.max(left + margin, Math.min(right - margin, x));
                        float distance = Math.abs(event.getX() - cx);
                        if (distance <= threshold && distance < bestDistance) {
                            bestDistance = distance;
                            best = i;
                        }
                    }
                    if (best >= 0 && listener != null) {
                        listener.onMarkerTap(best, markers[best]);
                        return true;
                    }
                }
            }
            return super.onTouchEvent(event);
        }
    }
}
