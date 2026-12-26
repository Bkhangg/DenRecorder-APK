package com.bkggds.denrecorder;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * The little floating button that shows while recording: it draws a pencil
 * stroke, a rectangle or a circle straight onto the screen (so they end up in
 * the video) and holds pause and stop for the recording.
 *
 * It lives in the recorder's process, so the recording's foreground service
 * keeps it alive; drawing is only possible after the "display over other apps"
 * permission was given.
 */
public class DrawOverlayService extends Service {

    public static final String ACTION_START = "com.bkggds.denrecorder.overlay.START";
    public static final String ACTION_STOP = "com.bkggds.denrecorder.overlay.STOP";

    /** Sizes of the floating button, picked in settings. */
    public static final int[] BUBBLE_DP = {44, 58, 74, 92};
    public static final int[] TOOL_DP = {42, 50, 60, 72};

    /** The ink colors the settings can offer, in the palette's order. */
    public static final int[] PALETTE = {
            Color.parseColor("#F43F5E"),   // rose
            Color.parseColor("#EF4444"),   // red
            Color.parseColor("#F97316"),   // orange
            Color.parseColor("#FBBF24"),   // amber
            Color.parseColor("#22C55E"),   // green
            Color.parseColor("#14B8A6"),   // teal
            Color.parseColor("#0EA5E9"),   // sky
            Color.parseColor("#3B82F6"),   // blue
            Color.parseColor("#A855F7"),   // purple
            Color.parseColor("#EC4899"),   // pink
            Color.parseColor("#FFFFFF"),   // white
            Color.parseColor("#111111")    // black
    };

    public static final int DEFAULT_INK = PALETTE[0];

    /** The compact row of dots in the drawing tray, in the design's order. */
    private static final int[] TRAY = {
            Color.parseColor("#F43F5E"),   // red
            Color.parseColor("#F97316"),   // orange
            Color.parseColor("#FBBF24"),   // yellow
            Color.parseColor("#22C55E"),   // green
            Color.parseColor("#14B8A6"),   // teal
            Color.parseColor("#3B82F6"),   // blue
            Color.parseColor("#A855F7"),   // purple
            Color.parseColor("#EC4899"),   // pink
            Color.parseColor("#FFFFFF"),   // white
            Color.parseColor("#111111")    // black
    };
    private static final int[] TRAY_NAMES = {
            R.string.draw_color_red, R.string.draw_color_orange,
            R.string.draw_color_amber, R.string.draw_color_green,
            R.string.draw_color_teal, R.string.draw_color_blue,
            R.string.draw_color_purple, R.string.draw_color_pink,
            R.string.draw_color_white, R.string.draw_color_black
    };

    /** Three stroke weights: thin, medium and thick. */
    private static final float[] STROKE_DP = {2.5f, 5f, 8f};
    private static final int[] STROKE_NAMES = {
            R.string.overlay_stroke_thin,
            R.string.overlay_stroke_medium,
            R.string.overlay_stroke_thick
    };

    private static final int PANEL = Color.parseColor("#F21C1D20");
    private static final int BORDER = Color.parseColor("#33FFFFFF");
    private static final int DIVIDER = Color.parseColor("#3F3F46");
    private static final int TEXT = Color.parseColor("#FAFAFA");
    private static final int MUTED = Color.parseColor("#A1A1AA");
    private static final int ACTIVE = Color.parseColor("#F43F5E");
    private static final int STOP_RED = Color.parseColor("#EF4444");
    private static final int MARKER = Color.parseColor("#F59E0B");
    private static final int CHIP = Color.parseColor("#2E2F34");

    private static final int MATCH = LinearLayout.LayoutParams.MATCH_PARENT;
    private static final int WRAP = LinearLayout.LayoutParams.WRAP_CONTENT;

    private static volatile DrawOverlayService instance;

    public static boolean canDraw(Context context) {
        if (Build.VERSION.SDK_INT < 23) return true;
        try {
            return Settings.canDrawOverlays(context);
        } catch (Exception e) {
            return false;
        }
    }

    public static int sizeIndex(Context context) {
        int size = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .getInt("drawSize", 1);
        return Math.max(0, Math.min(BUBBLE_DP.length - 1, size));
    }

    public static void start(Context context) {
        if (!canDraw(context)) return;
        try {
            context.startService(new Intent(context, DrawOverlayService.class)
                    .setAction(ACTION_START));
        } catch (Exception ignored) { }
    }

    public static void stop(Context context) {
        try {
            context.stopService(new Intent(context, DrawOverlayService.class));
        } catch (Exception ignored) { }
    }

    /** Keeps the pause/stop buttons in step with the recorder. */
    public static void refreshControls(Context context) {
        final DrawOverlayService service = instance;
        if (service == null) return;
        service.handler.post(new Runnable() {
            @Override
            public void run() {
                service.updatePauseButton();
                service.updateMarkerButton();
            }
        });
    }

    /** The marker button follows Settings → "Nút gắn mốc" (default on). */
    private static boolean markerButtonsEnabled(Context context) {
        return context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .getBoolean("markerButton", true);
    }

    /** The colour picked in settings; the drawing tools use it for new shapes. */
    public static int inkColor(Context context) {
        int color = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .getInt("drawColor", DEFAULT_INK);
        return color == 0 ? DEFAULT_INK : color;
    }

    /** Applies a new ink colour without waiting for the next recording. */
    public static void refreshColor(Context context) {
        final DrawOverlayService service = instance;
        if (service == null) return;
        service.handler.post(new Runnable() {
            @Override
            public void run() {
                if (service.layer != null) service.layer.setInk(inkColor(service));
                service.updatePalette();
            }
        });
    }

    /** Applies a new button size without waiting for the next recording. */
    public static void refreshSize(Context context) {
        final DrawOverlayService service = instance;
        if (service == null) return;
        service.handler.post(new Runnable() {
            @Override
            public void run() {
                service.applySize();
            }
        });
    }

    /** "Always visible" or "fade when idle" can be switched mid-recording. */
    public static void refreshMode(Context context) {
        final DrawOverlayService service = instance;
        if (service == null) return;
        final boolean fade = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .getBoolean("drawAutoHide", false);
        service.handler.post(new Runnable() {
            @Override
            public void run() {
                service.autoHide = fade;
                if (!fade) {
                    service.handler.removeCallbacks(service.hideBubbleTask);
                    service.showBubble();
                }
            }
        });
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private WindowManager windowManager;
    private DrawLayer layer;
    private boolean layerAttached;
    private ImageView bubble;
    private LinearLayout panel;
    private LinearLayout toolbar;
    private FrameLayout penHolder;
    private ImageView penIcon;
    private View penBadge;
    private ImageView shapeButton;
    private ImageView pauseButton;
    private ImageView markerButton;
    private ImageView overflowButton;
    private LinearLayout paletteToggle;
    private LinearLayout palettePanel;
    private ImageView paletteChevron;
    private LinearLayout overflowPanel;
    private LinearLayout pickerPanel;
    private HsvPickerView picker;
    private View pickerPreview;
    private boolean paletteExpanded;
    private boolean menuOpen;
    private boolean pickerOpen;
    private int strokeIndex = 1;
    private final List<Swatch> swatches = new ArrayList<>();
    private final List<View> strokeDots = new ArrayList<>();
    private final List<View> strokeRings = new ArrayList<>();
    private WindowManager.LayoutParams layerParams;
    private WindowManager.LayoutParams bubbleParams;
    private WindowManager.LayoutParams panelParams;
    private WindowManager.LayoutParams menuParams;
    private WindowManager.LayoutParams pickerParams;
    private boolean panelOpen;
    private int bubbleX;
    private int bubbleY;
    /** Settings: fade the button away while nobody uses it, or keep it in sight. */
    private boolean autoHide;
    /** True while a finger is moving the button. */
    private boolean dragging;

    /** How long the floating button stays in sight while nobody touches it. */
    private static final long BUBBLE_IDLE_MS = 2000;
    private static final long PANEL_IDLE_MS = 5000;
    private static final long BUBBLE_RETURN_MS = 1200;

    private final Runnable hideBubbleTask = new Runnable() {
        @Override
        public void run() {
            if (bubble == null || panelOpen || dragging) return;
            // Still there, just faint.
            bubble.animate().alpha(0.2f).setDuration(220).start();
        }
    };
    private final Runnable hidePanelTask = new Runnable() {
        @Override
        public void run() {
            if (panelOpen) closePanel();
        }
    };

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!canDraw(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (layer == null) show();
        return START_STICKY;
    }

    private void show() {
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        int size = BUBBLE_DP[sizeIndex(this)];
        // Kept in sight by default: the user wants to see the button while the
        // recording runs. Fading is the option for a whole-screen video.
        autoHide = getSharedPreferences("settings", MODE_PRIVATE)
                .getBoolean("drawAutoHide", false);
        strokeIndex = Math.max(0, Math.min(STROKE_DP.length - 1,
                getSharedPreferences("settings", MODE_PRIVATE).getInt("drawStroke", 1)));

        layer = new DrawLayer(this);
        layer.setInk(inkColor(this));
        layer.setStrokeDp(STROKE_DP[strokeIndex]);
        layerParams = overlayParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT);
        layerParams.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        layerParams.format = PixelFormat.TRANSLUCENT;

        bubble = new ImageView(this);
        bubble.setImageResource(R.drawable.ic_pen);
        bubble.setColorFilter(TEXT);
        bubble.setContentDescription(getString(R.string.overlay_button));
        styleBubble(size);

        bubbleX = screenWidth - dp(size + 18);
        bubbleY = screenHeight - dp(260);
        // An area recording saves only the area: stepping outside it keeps the
        // button on screen without putting it in the video.
        placeOutsideRegion(size);
        bubbleParams = overlayParams(dp(size), dp(size));
        bubbleParams.x = bubbleX;
        bubbleParams.y = bubbleY;

        panel = buildPanel();
        panel.setVisibility(View.GONE);
        // Using the bar keeps it in sight; leaving it alone folds it away, so
        // it does not sit in the recording either.
        panel.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent event) {
                if (panelOpen && event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    handler.removeCallbacks(hidePanelTask);
                    if (autoHide) handler.postDelayed(hidePanelTask, PANEL_IDLE_MS);
                }
                return false;
            }
        });
        panelParams = overlayParams(1, 1);
        measurePanel();
        panelParams.x = bubbleX;
        panelParams.y = bubbleY;

        try {
            // Avoid a full-screen transparent window while the user is playing.
            // The drawing layer is added only when the drawing tools are used.
            windowManager.addView(bubble, bubbleParams);
            windowManager.addView(panel, panelParams);
        } catch (Exception e) {
            stopSelf();
            return;
        }

        bubble.setOnTouchListener(new DragListener());

        // Picking a colour or a tool then touching the screen itself should hide
        // the bar and draw right away, without a second tap.
        layer.setOnTouchListener(new View.OnTouchListener() {
            private boolean swallow;

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    swallow = false;
                    if (pickerOpen) {
                        closePicker();
                        swallow = true;
                        return true;
                    }
                    if (menuOpen) {
                        closeOverflow();
                        swallow = true;
                        return true;
                    }
                    if (panelOpen) closePanel();
                }
                return swallow;
            }
        });

        // A soft pop-in instead of the button just being there.
        bubble.setScaleX(0.5f);
        bubble.setScaleY(0.5f);
        bubble.setAlpha(0f);
        bubble.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(220)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.5f))
                .start();
        // It is a reminder that recording started; then it gets out of the way
        // so the video only shows the app itself. A tap brings it back.
        if (autoHide) handler.postDelayed(hideBubbleTask, BUBBLE_IDLE_MS);
    }

    /**
     * Android records the screen exactly as it is, so a button lying over the
     * saved area ends up in the video. While an area is recorded the button is
     * placed just outside it: still in sight for the user, out of the video.
     */
    private void placeOutsideRegion(int size) {
        android.content.SharedPreferences prefs =
                getSharedPreferences("settings", MODE_PRIVATE);
        if (!prefs.getBoolean("regionOn", false)) return;
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        int left = Math.round(prefs.getFloat("regionX", 0f) * screenWidth);
        int top = Math.round(prefs.getFloat("regionY", 0f) * screenHeight);
        int right = left + Math.round(prefs.getFloat("regionW", 1f) * screenWidth);
        int bottom = top + Math.round(prefs.getFloat("regionH", 1f) * screenHeight);

        int sizePx = dp(size);
        int margin = dp(10);
        int x = bubbleX;
        int y = bubbleY;
        // Already clear of the area: leave it where the user put it.
        if (x + sizePx <= left || x >= right || y + sizePx <= top || y >= bottom) return;

        int nx = x;
        int ny = y;
        if (screenHeight - bottom >= sizePx + margin) {
            ny = bottom + margin;              // under the area
        } else if (top >= sizePx + margin) {
            ny = top - margin - sizePx;        // over it
        } else if (screenWidth - right >= sizePx + margin) {
            nx = right + margin;               // beside it
        } else if (left >= sizePx + margin) {
            nx = left - margin - sizePx;
        } else {
            // The area covers the whole screen: nothing is left to stand on.
            return;
        }
        bubbleX = Math.max(0, Math.min(nx, screenWidth - sizePx));
        bubbleY = Math.max(0, Math.min(ny, screenHeight - sizePx));
    }

    private void styleBubble(int size) {
        int pad = Math.round(size * 0.25f);
        bubble.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
        // A red ring says the layer is taking touches right now.
        boolean drawing = layer != null && layer.getTool() != DrawLayer.TOOL_NONE;
        bubble.setBackground(circle(PANEL, size / 2, drawing ? ACTIVE : BORDER));
    }

    /**
     * The charcoal glass pill: pen (with the current ink as a badge), the shape
     * tool, pause, the red stop square, clear, overflow and close. The colour
     * tray hangs under it on the chevron, so the bar stays one compact row.
     */
    private LinearLayout buildPanel() {
        int button = toolButtonDp();
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackground(round(PANEL, 24, BORDER));
        container.setPadding(dp(4), dp(4), dp(4), dp(4));
        container.setElevation(dp(10));

        toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        container.addView(toolbar);

        // Pen, with the picked colour as a small dot on its corner.
        penHolder = new FrameLayout(this);
        penHolder.setBackground(round(0x00000000, 15, 0));
        penHolder.setClickable(true);
        penHolder.setFocusable(true);
        penHolder.setContentDescription(getString(R.string.overlay_pen));
        penIcon = new ImageView(this);
        penIcon.setImageResource(R.drawable.ic_pen);
        penIcon.setColorFilter(TEXT);
        int penPad = Math.round(button * 0.24f);
        penIcon.setPadding(dp(penPad), dp(penPad), dp(penPad), dp(penPad));
        penHolder.addView(penIcon, new FrameLayout.LayoutParams(MATCH, MATCH));
        penBadge = new View(this);
        FrameLayout.LayoutParams badgeParams = new FrameLayout.LayoutParams(
                dp(12), dp(12), Gravity.END | Gravity.BOTTOM);
        badgeParams.setMargins(0, 0, dp(4), dp(4));
        penHolder.addView(penBadge, badgeParams);
        penHolder.setOnClickListener(v -> pickTool(DrawLayer.TOOL_PEN));
        toolbar.addView(penHolder, buttonParams(button));

        // One shape slot that swaps between the rectangle and the circle.
        shapeButton = toolButton(R.drawable.ic_rect, R.string.overlay_rect, button,
                v -> cycleShape());
        toolbar.addView(shapeButton);
        toolbar.addView(divider());

        pauseButton = toolButton(R.drawable.ic_pause, R.string.action_pause, button, v -> {
            RecorderService.requestPause(this);
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    updatePauseButton();
                }
            }, 150);
        });
        toolbar.addView(pauseButton);

        // Small outlined flag: pins a highlight marker without touching the
        // recording; hidden from Settings when the user turns the button off.
        markerButton = toolButton(R.drawable.ic_flag, R.string.action_marker, button,
                v -> RecorderService.requestAddMarker(this));
        markerButton.setColorFilter(MARKER);
        markerButton.setVisibility(markerButtonsEnabled(this) ? View.VISIBLE : View.GONE);
        toolbar.addView(markerButton);

        // The red square is the stop/save action.
        FrameLayout stopHolder = new FrameLayout(this);
        stopHolder.setClickable(true);
        stopHolder.setFocusable(true);
        stopHolder.setContentDescription(getString(R.string.overlay_stop));
        View square = new View(this);
        square.setBackground(round(TEXT, 6, 0));
        stopHolder.addView(square,
                new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        stopHolder.setOnClickListener(v -> {
            RecorderService.requestStop(this);
            stopSelf();
        });
        toolbar.addView(stopHolder, buttonParams(button));

        toolbar.addView(toolButton(R.drawable.ic_trash, R.string.overlay_clear, button, v -> {
            layer.clear();
            updateToolHighlight();
            updateLayerTouchable();
        }));
        toolbar.addView(divider());

        overflowButton = toolButton(R.drawable.ic_more, R.string.overlay_more, button,
                v -> toggleOverflow());
        toolbar.addView(overflowButton);
        toolbar.addView(toolButton(R.drawable.ic_close, R.string.overlay_stop_draw, button,
                v -> stopDrawing()));

        // The colour tray stays folded: one chevron under the bar opens it.
        paletteToggle = new LinearLayout(this);
        paletteToggle.setOrientation(LinearLayout.HORIZONTAL);
        paletteToggle.setGravity(Gravity.CENTER);
        paletteToggle.setClickable(true);
        paletteToggle.setFocusable(true);
        paletteToggle.setBackground(round(0x00000000, 10, 0));
        paletteToggle.setContentDescription(getString(R.string.overlay_show_colors));
        paletteToggle.setMinimumHeight(dp(44));
        paletteToggle.setPadding(dp(2), dp(4), dp(2), dp(4));
        paletteToggle.setOnClickListener(v -> setPaletteExpanded(!paletteExpanded));

        // A visible chip with a big arrow, so the hit is easy to see and tap.
        FrameLayout chevronChip = new FrameLayout(this);
        chevronChip.setBackground(round(CHIP, 17, 0x38FFFFFF));
        paletteChevron = new ImageView(this);
        paletteChevron.setImageResource(R.drawable.ic_chevron_up);
        paletteChevron.setColorFilter(TEXT);
        chevronChip.addView(paletteChevron,
                new FrameLayout.LayoutParams(dp(25), dp(25), Gravity.CENTER));
        LinearLayout.LayoutParams chipParams =
                new LinearLayout.LayoutParams(dp(64), dp(29));
        paletteToggle.addView(chevronChip, chipParams);
        container.addView(paletteToggle,
                new LinearLayout.LayoutParams(MATCH, WRAP));

        palettePanel = buildPalette();
        palettePanel.setVisibility(View.GONE);
        container.addView(palettePanel);
        paletteChevron.setRotation(180f);
        updatePalette();
        updateToolHighlight();
        return container;
    }

    /** One row: ten dots, a rainbow picker, a divider and three stroke sizes. */
    private LinearLayout buildPalette() {
        LinearLayout palette = new LinearLayout(this);
        palette.setOrientation(LinearLayout.VERTICAL);
        palette.setPadding(dp(2), 0, dp(2), dp(2));

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFillViewport(false);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(2), dp(2), dp(2), dp(2));

        for (int i = 0; i < TRAY.length; i++) {
            row.addView(swatchView(TRAY[i], TRAY_NAMES[i]));
        }
        row.addView(rainbowView());
        row.addView(paletteDivider());
        for (int i = 0; i < STROKE_DP.length; i++) {
            row.addView(strokeCell(i));
        }

        scroll.addView(row, new HorizontalScrollView.LayoutParams(WRAP, WRAP));
        palette.addView(scroll, new LinearLayout.LayoutParams(MATCH, WRAP));
        return palette;
    }

    private FrameLayout swatchView(final int color, int nameRes) {
        FrameLayout cell = new FrameLayout(this);
        cell.setContentDescription(getString(nameRes));
        cell.setClickable(true);
        cell.setFocusable(true);
        LinearLayout.LayoutParams cellParams =
                new LinearLayout.LayoutParams(swatchSizePx(), swatchSizePx());
        cellParams.setMargins(dp(1), 0, dp(1), 0);
        cell.setLayoutParams(cellParams);

        View dot = new View(this);
        int inner = swatchSizePx() - dp(8);
        cell.addView(dot, new FrameLayout.LayoutParams(inner, inner, Gravity.CENTER));

        View ring = new View(this);
        cell.addView(ring, new FrameLayout.LayoutParams(MATCH, MATCH));

        cell.setOnClickListener(v -> {
            getSharedPreferences("settings", MODE_PRIVATE)
                    .edit().putInt("drawColor", color).apply();
            if (layer != null) layer.setInk(color);
            ensurePenTool();
            updatePalette();
            if (paletteExpanded) setPaletteExpanded(false);
        });
        swatches.add(new Swatch(cell, ring, dot, color));
        return cell;
    }

    private FrameLayout rainbowView() {
        FrameLayout cell = new FrameLayout(this);
        cell.setContentDescription(getString(R.string.overlay_custom_color));
        cell.setClickable(true);
        cell.setFocusable(true);
        LinearLayout.LayoutParams cellParams =
                new LinearLayout.LayoutParams(swatchSizePx(), swatchSizePx());
        cellParams.setMargins(dp(1), 0, dp(1), 0);
        cell.setLayoutParams(cellParams);

        View dot = new View(this);
        GradientDrawable rainbow = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFF43F5E, 0xFFF59E0B, 0xFF22C55E, 0xFF3B82F6, 0xFFA855F7});
        rainbow.setShape(GradientDrawable.OVAL);
        dot.setBackground(rainbow);
        int inner = swatchSizePx() - dp(8);
        cell.addView(dot, new FrameLayout.LayoutParams(inner, inner, Gravity.CENTER));

        View ring = new View(this);
        GradientDrawable outline = new GradientDrawable();
        outline.setShape(GradientDrawable.OVAL);
        outline.setColor(Color.TRANSPARENT);
        outline.setStroke(dp(1), 0x33FFFFFF);
        ring.setBackground(outline);
        cell.addView(ring, new FrameLayout.LayoutParams(MATCH, MATCH));

        cell.setOnClickListener(v -> openPicker());
        return cell;
    }

    private FrameLayout strokeCell(final int index) {
        FrameLayout cell = new FrameLayout(this);
        cell.setContentDescription(getString(STROKE_NAMES[index]));
        cell.setClickable(true);
        cell.setFocusable(true);
        LinearLayout.LayoutParams cellParams =
                new LinearLayout.LayoutParams(swatchSizePx(), swatchSizePx());
        cellParams.setMargins(dp(1), 0, dp(1), 0);
        cell.setLayoutParams(cellParams);

        View ring = new View(this);
        cell.addView(ring, new FrameLayout.LayoutParams(MATCH, MATCH));

        View dot = new View(this);
        int dotSize = dp(index == 0 ? 5 : index == 1 ? 8 : 11);
        cell.addView(dot, new FrameLayout.LayoutParams(dotSize, dotSize, Gravity.CENTER));

        cell.setOnClickListener(v -> {
            strokeIndex = index;
            getSharedPreferences("settings", MODE_PRIVATE)
                    .edit().putInt("drawStroke", index).apply();
            if (layer != null) layer.setStrokeDp(STROKE_DP[index]);
            updateStrokeDots();
        });
        strokeRings.add(ring);
        strokeDots.add(dot);
        return cell;
    }

    private View paletteDivider() {
        View divider = new View(this);
        divider.setBackgroundColor(DIVIDER);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(1), dp(22));
        params.setMargins(dp(5), 0, dp(5), 0);
        divider.setLayoutParams(params);
        return divider;
    }

    private void updatePalette() {
        int ink = inkColor(this);
        if (penBadge != null) penBadge.setBackground(circle(ink, 5, 0));
        for (Swatch swatch : swatches) {
            boolean picked = swatch.color == ink;
            swatch.dot.setBackground(circle(swatch.color, 12, 0));
            GradientDrawable ring = new GradientDrawable();
            ring.setShape(GradientDrawable.OVAL);
            ring.setColor(Color.TRANSPARENT);
            if (picked) {
                ring.setStroke(dp(2), TEXT);
            } else {
                ring.setStroke(dp(1),
                        swatch.color == 0xFFFFFFFF ? BORDER : 0x33FFFFFF);
            }
            swatch.ring.setBackground(ring);
        }
        updateStrokeDots();
    }

    private void updateStrokeDots() {
        for (int i = 0; i < strokeDots.size(); i++) {
            boolean picked = i == strokeIndex;
            strokeDots.get(i).setBackground(circle(picked ? TEXT : MUTED, 8, 0));
            GradientDrawable outline = new GradientDrawable();
            outline.setShape(GradientDrawable.OVAL);
            outline.setColor(Color.TRANSPARENT);
            if (picked) outline.setStroke(dp(1), 0x66FFFFFF);
            strokeRings.get(i).setBackground(outline);
        }
    }

    /** Opened or folded, the bar is measured again so it fits the tray. */
    private void setPaletteExpanded(boolean expanded) {
        if (palettePanel == null || paletteExpanded == expanded) return;
        paletteExpanded = expanded;
        palettePanel.setVisibility(expanded ? View.VISIBLE : View.GONE);
        if (paletteChevron != null) {
            paletteChevron.animate().cancel();
            paletteChevron.animate()
                    .rotation(expanded ? 0f : 180f)
                    .setDuration(160)
                    .start();
        }
        if (paletteToggle != null) {
            paletteToggle.setContentDescription(getString(
                    expanded ? R.string.overlay_hide_colors : R.string.overlay_show_colors));
        }
        updatePalette();
        if (panel != null && panelOpen) {
            measurePanel();
            movePanel();
        }
    }

    /** Forgets the open tray when the bar itself folds away. */
    private void collapsePalette() {
        if (!paletteExpanded) return;
        paletteExpanded = false;
        if (palettePanel != null) palettePanel.setVisibility(View.GONE);
        if (paletteChevron != null) {
            paletteChevron.animate().cancel();
            paletteChevron.setRotation(180f);
        }
        if (paletteToggle != null) {
            paletteToggle.setContentDescription(getString(R.string.overlay_show_colors));
        }
    }

    /** The tray stays compact: it does not grow with the floating button. */
    private int swatchSizePx() {
        return dp(24);
    }

    private int toolButtonDp() {
        int nominal = Math.min(44, Math.max(38, TOOL_DP[sizeIndex(this)]));
        // The toolbar stays one row even with the extra flag button: on a
        // narrow screen the buttons shrink a little instead of clipping.
        int count = markerButtonsEnabled(this) ? 8 : 7;
        int overhead = dp(8 + count * 2 + 18); // panel padding + margins + dividers
        int width = getResources().getDisplayMetrics().widthPixels;
        float density = getResources().getDisplayMetrics().density;
        int fits = (int) Math.floor((width - overhead) / (density * count));
        return Math.max(32, Math.min(nominal, fits));
    }

    private LinearLayout.LayoutParams buttonParams(int sizeDp) {
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp));
        params.setMargins(dp(1), 0, dp(1), 0);
        return params;
    }

    private View divider() {
        View divider = new View(this);
        divider.setBackgroundColor(DIVIDER);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(1), dp(22));
        params.setMargins(dp(4), 0, dp(4), 0);
        divider.setLayoutParams(params);
        return divider;
    }

    private ImageView toolButton(int iconRes, int labelRes, int sizeDp,
                                 View.OnClickListener click) {
        ImageView button = new ImageView(this);
        button.setImageResource(iconRes);
        button.setColorFilter(TEXT);
        int pad = Math.round(sizeDp * 0.24f);
        button.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
        button.setBackground(round(0x00000000, 15, 0));
        button.setContentDescription(getString(labelRes));
        button.setClickable(true);
        button.setFocusable(true);
        button.setOnClickListener(click);
        button.setLayoutParams(buttonParams(sizeDp));
        return button;
    }

    /**
     * Picks a tool and keeps it. The bar stays open, so a colour can be picked
     * right after; tapping the screen beside the bar (or the chevron) hides it
     * and the touch draws straight away.
     */
    private void pickTool(int tool) {
        boolean same = layer.getTool() == tool;
        layer.setTool(same ? DrawLayer.TOOL_NONE : tool);
        updateLayerTouchable();
        updateToolHighlight();
        styleBubble(BUBBLE_DP[sizeIndex(this)]);
    }

    /**
     * Picking a colour should be enough to start drawing: if no tool was
     * active yet, arm the pen so the very next touch leaves ink.
     */
    private void ensurePenTool() {
        if (layer == null) return;
        if (layer.getTool() == DrawLayer.TOOL_NONE) {
            layer.setTool(DrawLayer.TOOL_PEN);
            updateLayerTouchable();
            updateToolHighlight();
            styleBubble(BUBBLE_DP[sizeIndex(this)]);
        }
    }

    /** The shape slot swaps between the rectangle and the circle. */
    private void cycleShape() {
        if (layer == null) return;
        layer.setTool(layer.getTool() == DrawLayer.TOOL_RECT
                ? DrawLayer.TOOL_CIRCLE : DrawLayer.TOOL_RECT);
        updateLayerTouchable();
        updateToolHighlight();
        styleBubble(BUBBLE_DP[sizeIndex(this)]);
    }

    /** Leaves drawing mode: shapes stay on screen, but taps reach the app again. */
    private void stopDrawing() {
        if (layer != null) layer.setTool(DrawLayer.TOOL_NONE);
        closePanel();
        updateLayerTouchable();
        updateToolHighlight();
        styleBubble(BUBBLE_DP[sizeIndex(this)]);
    }

    /** Brings the floating button back into sight when it is touched. */
    private void showBubble() {
        if (bubble == null) return;
        bubble.animate().cancel();
        if (bubble.getAlpha() >= 0.99f) {
            bubble.setAlpha(1f);
            return;
        }
        bubble.animate().alpha(1f).setDuration(150).start();
    }

    private void updateToolHighlight() {
        if (penHolder == null || shapeButton == null) return;
        int tool = layer == null ? DrawLayer.TOOL_NONE : layer.getTool();
        boolean pen = tool == DrawLayer.TOOL_PEN;
        penHolder.setBackground(pen ? round(CHIP, 15, 0) : round(0x00000000, 15, 0));
        boolean shape = tool == DrawLayer.TOOL_RECT || tool == DrawLayer.TOOL_CIRCLE;
        shapeButton.setBackground(shape ? round(CHIP, 15, 0) : round(0x00000000, 15, 0));
        shapeButton.setImageResource(tool == DrawLayer.TOOL_CIRCLE
                ? R.drawable.ic_circle : R.drawable.ic_rect);
        shapeButton.setContentDescription(getString(tool == DrawLayer.TOOL_CIRCLE
                ? R.string.overlay_circle : R.string.overlay_rect));
    }

    private void updateLayerTouchable() {
        if (layer == null || layerParams == null) return;
        // While the bar is open the layer takes the touches too: a tap beside
        // the bar closes it, and (with a tool picked) starts the stroke at once.
        boolean drawing = layer.getTool() != DrawLayer.TOOL_NONE || panelOpen;
        if (drawing && !layerAttached) {
            try {
                windowManager.addView(layer, layerParams);
                layerAttached = true;
                // A touchable full-screen layer is above windows added earlier.
                // Keep the tool bar and its bubble above it so selecting tools,
                // colors, pause and stop still receives their own touch events.
                raiseControlsAboveLayer();
            } catch (Exception e) {
                Log.w("DrawOverlayService", "Could not attach drawing layer", e);
                return;
            }
        }
        int flags = layerParams.flags;
        if (drawing) {
            flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        } else {
            flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        }
        if (flags != layerParams.flags) {
            layerParams.flags = flags;
            try {
                windowManager.updateViewLayout(layer, layerParams);
            } catch (Exception ignored) { }
        }
        if (!drawing && layerAttached && !layer.hasShapes()) {
            remove(layer);
            layerAttached = false;
        }
    }

    /** Reinsert the small control windows after the full-screen drawing window. */
    private void raiseControlsAboveLayer() {
        if (windowManager == null || layer == null || !layerAttached) return;
        reAdd(bubble, bubbleParams);
        reAdd(panel, panelParams);
        if (menuOpen) reAdd(overflowPanel, menuParams);
        if (pickerOpen) reAdd(pickerPanel, pickerParams);
    }

    private void reAdd(View view, WindowManager.LayoutParams params) {
        if (view == null || params == null || view.getParent() == null) return;
        try {
            windowManager.removeView(view);
            windowManager.addView(view, params);
        } catch (Exception e) {
            Log.w("DrawOverlayService", "Could not raise drawing controls", e);
        }
    }

    private void updatePauseButton() {
        if (pauseButton == null) return;
        boolean paused = RecorderService.isPaused;
        pauseButton.setImageResource(paused ? R.drawable.ic_play : R.drawable.ic_pause);
        pauseButton.setContentDescription(getString(
                paused ? R.string.action_resume : R.string.action_pause));
    }

    /** Shows or hides the flag button when the setting changes mid-recording. */
    private void updateMarkerButton() {
        if (markerButton == null) return;
        int want = markerButtonsEnabled(this) ? View.VISIBLE : View.GONE;
        if (markerButton.getVisibility() == want) return;
        markerButton.setVisibility(want);
        measurePanel();
        if (panelOpen) movePanel();
    }

    /** The button size can be changed in settings and applies right away. */
    private void applySize() {
        if (bubble == null || bubbleParams == null) return;
        int size = BUBBLE_DP[sizeIndex(this)];
        styleBubble(size);
        bubbleParams.width = dp(size);
        bubbleParams.height = dp(size);
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        bubbleX = Math.max(0, Math.min(bubbleX, screenWidth - bubbleParams.width));
        bubbleParams.x = bubbleX;
        try {
            windowManager.updateViewLayout(bubble, bubbleParams);
        } catch (Exception ignored) { }
    }

    /** The overflow menu: custom colour, clear, fold/unfold the tray, stop drawing. */
    private void toggleOverflow() {
        if (menuOpen) {
            closeOverflow();
            return;
        }
        if (panel == null) return;
        closePicker();
        overflowPanel = buildOverflow();
        int width = dp(200);
        overflowPanel.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int height = Math.max(1, overflowPanel.getMeasuredHeight());
        menuParams = overlayParams(width, height);
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        int x = panelParams.x + panelParams.width - width;
        x = Math.max(dp(8), Math.min(x, screenWidth - width - dp(8)));
        int y = panelParams.y + dp(56);
        if (y + height > screenHeight - dp(24)) {
            y = Math.max(dp(40), panelParams.y - height - dp(8));
        }
        menuParams.x = x;
        menuParams.y = y;
        try {
            windowManager.addView(overflowPanel, menuParams);
            menuOpen = true;
            updateOverflowHighlight();
        } catch (Exception e) {
            Log.w("DrawOverlayService", "Could not open the tools menu", e);
            overflowPanel = null;
            menuParams = null;
        }
    }

    private LinearLayout buildOverflow() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(PANEL, 16, BORDER));
        card.setPadding(dp(4), dp(4), dp(4), dp(4));
        card.setElevation(dp(10));

        card.addView(menuRow(R.string.overlay_custom_color, v -> {
            closeOverflow();
            openPicker();
        }));
        card.addView(menuRow(R.string.overlay_clear, v -> {
            if (layer != null) layer.clear();
            updateToolHighlight();
            updateLayerTouchable();
            closeOverflow();
        }));
        card.addView(menuRow(paletteExpanded
                ? R.string.overlay_hide_colors : R.string.overlay_show_colors, v -> {
            setPaletteExpanded(!paletteExpanded);
            closeOverflow();
        }));
        card.addView(menuRow(R.string.overlay_stop_draw, v -> {
            closeOverflow();
            stopDrawing();
        }));
        return card;
    }

    private TextView menuRow(int labelRes, View.OnClickListener click) {
        TextView row = new TextView(this);
        row.setText(labelRes);
        row.setTextColor(TEXT);
        row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(click);
        return row;
    }

    private void closeOverflow() {
        if (!menuOpen) return;
        menuOpen = false;
        remove(overflowPanel);
        overflowPanel = null;
        menuParams = null;
        updateOverflowHighlight();
    }

    private void updateOverflowHighlight() {
        if (overflowButton != null) {
            overflowButton.setColorFilter(menuOpen ? ACTIVE : TEXT);
        }
    }

    /** The rainbow dot opens a small HSV picker for any colour. */
    private void openPicker() {
        if (pickerOpen || panel == null) return;
        closeOverflow();
        pickerPanel = buildPicker();
        int width = dp(250);
        pickerPanel.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int height = Math.max(1, pickerPanel.getMeasuredHeight());
        pickerParams = overlayParams(width, height);
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        int x = Math.max(dp(8), (screenWidth - width) / 2);
        int y = panelParams.y + panelParams.height + dp(8);
        if (y + height > screenHeight - dp(24)) {
            y = Math.max(dp(40), panelParams.y - height - dp(8));
        }
        pickerParams.x = x;
        pickerParams.y = y;
        try {
            windowManager.addView(pickerPanel, pickerParams);
            pickerOpen = true;
        } catch (Exception e) {
            Log.w("DrawOverlayService", "Could not open the colour picker", e);
            pickerPanel = null;
            pickerParams = null;
        }
    }

    private LinearLayout buildPicker() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(PANEL, 18, BORDER));
        card.setPadding(dp(12), dp(10), dp(12), dp(12));
        card.setElevation(dp(12));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(R.string.overlay_color_title);
        title.setTextColor(TEXT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, WRAP, 1f));

        pickerPreview = new View(this);
        pickerPreview.setBackground(circle(inkColor(this), 11, 0));
        LinearLayout.LayoutParams previewParams =
                new LinearLayout.LayoutParams(dp(22), dp(22));
        previewParams.setMargins(0, 0, dp(8), 0);
        head.addView(pickerPreview, previewParams);

        ImageView close = new ImageView(this);
        close.setImageResource(R.drawable.ic_close);
        close.setColorFilter(MUTED);
        close.setPadding(dp(5), dp(5), dp(5), dp(5));
        close.setContentDescription(getString(R.string.player_close));
        close.setClickable(true);
        close.setFocusable(true);
        close.setOnClickListener(v -> closePicker());
        head.addView(close, new LinearLayout.LayoutParams(dp(28), dp(28)));
        card.addView(head, new LinearLayout.LayoutParams(MATCH, WRAP));

        picker = new HsvPickerView(this);
        picker.setColor(inkColor(this));
        picker.setListener(color -> {
            getSharedPreferences("settings", MODE_PRIVATE)
                    .edit().putInt("drawColor", color).apply();
            if (layer != null) layer.setInk(color);
            ensurePenTool();
            updatePalette();
            if (pickerPreview != null) {
                pickerPreview.setBackground(circle(color, 11, 0));
            }
        });
        LinearLayout.LayoutParams pickerLp =
                new LinearLayout.LayoutParams(MATCH, dp(168));
        pickerLp.setMargins(0, dp(10), 0, 0);
        card.addView(picker, pickerLp);
        return card;
    }

    private void closePicker() {
        if (!pickerOpen) return;
        pickerOpen = false;
        remove(pickerPanel);
        pickerPanel = null;
        picker = null;
        pickerPreview = null;
        pickerParams = null;
    }

    private void togglePanel() {
        if (panelOpen) {
            closePanel();
            return;
        }
        panelOpen = true;
        handler.removeCallbacks(hideBubbleTask);
        handler.removeCallbacks(hidePanelTask);
        if (autoHide) handler.postDelayed(hidePanelTask, PANEL_IDLE_MS);
        showBubble();
        updatePauseButton();
        updateMarkerButton();
        updateToolHighlight();
        updatePalette();
        measurePanel();
        movePanel();
        updateLayerTouchable();
        panel.setVisibility(View.VISIBLE);
        panel.setAlpha(0f);
        panel.setScaleX(0.9f);
        panel.setScaleY(0.9f);
        panel.setTranslationY(dp(8));
        panel.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .translationY(0f)
                .setDuration(170)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .start();
    }

    /** Hides the bar without touching the picked tool. */
    private void closePanel() {
        if (!panelOpen) return;
        panelOpen = false;
        closePicker();
        closeOverflow();
        if (panel != null) panel.setVisibility(View.GONE);
        collapsePalette();
        updateLayerTouchable();
        handler.removeCallbacks(hidePanelTask);
        handler.removeCallbacks(hideBubbleTask);
        if (autoHide) handler.postDelayed(hideBubbleTask, BUBBLE_RETURN_MS);
    }

    /**
     * The bar is a WRAP_CONTENT window, so its size is measured here and given
     * to the window as a number of pixels: a wrap window that grows (the colour
     * row) otherwise keeps a stale frame, and taps land off the buttons.
     */
    private void measurePanel() {
        if (panel == null || panelParams == null) return;
        int width = getResources().getDisplayMetrics().widthPixels;
        panel.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int measuredWidth = Math.max(1, panel.getMeasuredWidth());
        int measuredHeight = Math.max(1, panel.getMeasuredHeight());
        if (panelParams.width == measuredWidth && panelParams.height == measuredHeight) return;
        panelParams.width = measuredWidth;
        panelParams.height = measuredHeight;
        try {
            windowManager.updateViewLayout(panel, panelParams);
        } catch (Exception ignored) { }
    }

    private void movePanel() {
        if (panelParams == null) return;
        int width = getResources().getDisplayMetrics().widthPixels;
        int x = Math.max(dp(4), Math.min(bubbleX, width - panelParams.width - dp(4)));
        panelParams.x = x;
        panelParams.y = Math.max(dp(40), bubbleY - panelParams.height - dp(10));
        try {
            windowManager.updateViewLayout(panel, panelParams);
        } catch (Exception ignored) { }
    }

    private WindowManager.LayoutParams overlayParams(int width, int height) {
        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                width, height, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                        | WindowManager.LayoutParams.FLAG_LAYOUT_INSET_DECOR,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        return params;
    }

    /** Drags the bubble around; a simple tap opens the tools. */
    private final class DragListener implements View.OnTouchListener {
        private float downRawX;
        private float downRawY;
        private int startX;
        private int startY;
        private boolean moved;
        /** Coalesces a fast drag into one window move per frame. */
        private boolean pending;
        private int pendingX;
        private int pendingY;

        private final Runnable applyMove = new Runnable() {
            @Override
            public void run() {
                pending = false;
                if (bubble == null || bubbleParams == null) return;
                if (bubbleParams.x == pendingX && bubbleParams.y == pendingY) return;
                bubbleX = pendingX;
                bubbleY = pendingY;
                bubbleParams.x = pendingX;
                bubbleParams.y = pendingY;
                try {
                    windowManager.updateViewLayout(bubble, bubbleParams);
                } catch (Exception ignored) { }
            }
        };

        @Override
        public boolean onTouch(View view, MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downRawX = event.getRawX();
                    downRawY = event.getRawY();
                    startX = bubbleParams.x;
                    startY = bubbleParams.y;
                    moved = false;
                    dragging = false;
                    // A touch is the user's: bring the button (and its bar) back
                    // while it is being used, and start the idle count again.
                    handler.removeCallbacks(hideBubbleTask);
                    handler.removeCallbacks(hidePanelTask);
                    showBubble();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    int dx = Math.round(event.getRawX() - downRawX);
                    int dy = Math.round(event.getRawY() - downRawY);
                    if (!moved) {
                        // A small slop still keeps a tap from becoming a drag,
                        // but the button follows the finger at once.
                        if (Math.abs(dx) <= dp(3) && Math.abs(dy) <= dp(3)) return true;
                        moved = true;
                        dragging = true;
                        // The bar folds away while the finger moves the button:
                        // moving two overlay windows at the same time is what
                        // made a fast drag stutter.
                        if (panelOpen) closePanel();
                    }
                    int width = getResources().getDisplayMetrics().widthPixels;
                    int height = getResources().getDisplayMetrics().heightPixels;
                    pendingX = Math.max(0, Math.min(startX + dx, width - bubbleParams.width));
                    pendingY = Math.max(0, Math.min(startY + dy, height - bubbleParams.height));
                    if (!pending) {
                        pending = true;
                        handler.post(applyMove);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (moved) {
                        handler.removeCallbacks(applyMove);
                        applyMove.run();
                    }
                    if (!moved && event.getActionMasked() == MotionEvent.ACTION_UP) togglePanel();
                    dragging = false;
                    if (autoHide) handler.postDelayed(hideBubbleTask, BUBBLE_IDLE_MS);
                    return true;
                default:
                    return true;
            }
        }
    }

    @Override
    public void onDestroy() {
        instance = null;
        handler.removeCallbacksAndMessages(null);
        remove(bubble);
        remove(panel);
        remove(overflowPanel);
        remove(pickerPanel);
        remove(layer);
        bubble = null;
        panel = null;
        toolbar = null;
        penHolder = null;
        penIcon = null;
        penBadge = null;
        shapeButton = null;
        pauseButton = null;
        markerButton = null;
        overflowButton = null;
        palettePanel = null;
        paletteToggle = null;
        paletteChevron = null;
        overflowPanel = null;
        pickerPanel = null;
        picker = null;
        pickerPreview = null;
        paletteExpanded = false;
        menuOpen = false;
        pickerOpen = false;
        swatches.clear();
        strokeDots.clear();
        strokeRings.clear();
        layer = null;
        super.onDestroy();
    }

    private void remove(View view) {
        if (view == null) return;
        try {
            windowManager.removeView(view);
        } catch (Exception ignored) { }
    }

    private GradientDrawable circle(int color, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color);
        if (stroke != 0) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private GradientDrawable round(int color, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if (stroke != 0) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private static final class Swatch {
        final FrameLayout cell;
        final View ring;
        final View dot;
        final int color;

        Swatch(FrameLayout cell, View ring, View dot, int color) {
            this.cell = cell;
            this.ring = ring;
            this.dot = dot;
            this.color = color;
        }
    }

    /** A small HSV square with a hue bar, used for colours beyond the ten dots. */
    private static final class HsvPickerView extends View {

        interface Listener {
            void onColorChanged(int color);
        }

        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF sv = new RectF();
        private final RectF hueBar = new RectF();
        private Shader svShader;
        private Shader hueShader;
        private Listener listener;
        private float hue;
        private float sat = 1f;
        private float val = 1f;
        private int dragging = -1;

        HsvPickerView(Context context) {
            super(context);
            float density = context.getResources().getDisplayMetrics().density;
            outline.setStyle(Paint.Style.STROKE);
            outline.setStrokeWidth(1.6f * density);
            fill.setStyle(Paint.Style.FILL);
            setClickable(true);
        }

        void setListener(Listener listener) {
            this.listener = listener;
        }

        void setColor(int color) {
            float[] hsv = new float[3];
            Color.colorToHSV(color, hsv);
            hue = hsv[0];
            sat = hsv[1];
            val = hsv[2];
            rebuildShaders();
            invalidate();
        }

        int getColor() {
            return Color.HSVToColor(new float[]{hue, sat, val});
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            float left = dp(1);
            float right = w - dp(1);
            float hueHeight = dp(16);
            float gap = dp(10);
            sv.set(left, dp(1), right, Math.max(dp(40), h - dp(1) - hueHeight - gap));
            hueBar.set(left, sv.bottom + gap, right, h - dp(1));
            rebuildShaders();
        }

        private void rebuildShaders() {
            if (sv.width() <= 0 || sv.height() <= 0) return;
            int pure = Color.HSVToColor(new float[]{hue, 1f, 1f});
            LinearGradient across = new LinearGradient(sv.left, sv.top, sv.right, sv.top,
                    Color.WHITE, pure, Shader.TileMode.CLAMP);
            LinearGradient down = new LinearGradient(sv.left, sv.top, sv.left, sv.bottom,
                    Color.WHITE, Color.BLACK, Shader.TileMode.CLAMP);
            svShader = new ComposeShader(across, down, PorterDuff.Mode.MULTIPLY);
            int[] hues = {0xFFFF3B30, 0xFFFFCC00, 0xFF34C759, 0xFF32ADE6,
                    0xFF007AFF, 0xFFAF52DE, 0xFFFF3B30};
            hueShader = new LinearGradient(hueBar.left, hueBar.top, hueBar.right,
                    hueBar.top, hues, null, Shader.TileMode.CLAMP);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (svShader != null) {
                fill.setShader(svShader);
                canvas.drawRoundRect(sv, dp(10), dp(10), fill);
            }
            if (hueShader != null) {
                fill.setShader(hueShader);
                canvas.drawRoundRect(hueBar, dp(8), dp(8), fill);
            }
            fill.setShader(null);

            float mx = sv.left + sat * sv.width();
            float my = sv.top + (1f - val) * sv.height();
            outline.setColor(0x66000000);
            canvas.drawCircle(mx, my, dp(8), outline);
            outline.setColor(Color.WHITE);
            canvas.drawCircle(mx, my, dp(7), outline);

            float hx = hueBar.left + (hue / 360f) * hueBar.width();
            fill.setColor(Color.WHITE);
            canvas.drawRoundRect(hx - dp(3), hueBar.top - dp(2),
                    hx + dp(3), hueBar.bottom + dp(2), dp(3), dp(3), fill);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (sv.contains(event.getX(), event.getY())) {
                        dragging = 0;
                    } else if (hueBar.contains(event.getX(), event.getY())) {
                        dragging = 1;
                    } else {
                        dragging = -1;
                    }
                    if (dragging < 0) return false;
                    if (getParent() != null) {
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    apply(event.getX(), event.getY());
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (dragging >= 0) apply(event.getX(), event.getY());
                    return dragging >= 0;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = -1;
                    return true;
                default:
                    return dragging >= 0;
            }
        }

        private void apply(float x, float y) {
            if (dragging == 0) {
                sat = clamp01((x - sv.left) / sv.width());
                val = 1f - clamp01((y - sv.top) / sv.height());
            } else if (dragging == 1) {
                hue = clamp01((x - hueBar.left) / hueBar.width()) * 359.9f;
                rebuildShaders();
            }
            invalidate();
            if (listener != null) listener.onColorChanged(getColor());
        }

        private float dp(float value) {
            return value * getResources().getDisplayMetrics().density;
        }

        private static float clamp01(float value) {
            return value < 0f ? 0f : (value > 1f ? 1f : value);
        }
    }

    /**
     * The transparent canvas over the whole screen. Touches only reach it while
     * a tool is picked, so the phone stays usable the rest of the time.
     */
    public static class DrawLayer extends View {

        public static final int TOOL_NONE = 0;
        public static final int TOOL_RECT = 1;
        public static final int TOOL_CIRCLE = 2;
        public static final int TOOL_PEN = 3;

        private static final int MAX_SHAPES = 200;

        private static final class Shape {
            final int tool;
            final int color;
            final float width;
            final float startX;
            final float startY;
            float endX;
            float endY;
            final Path path;
            float lastX;
            float lastY;

            Shape(int tool, int color, float width, float startX, float startY,
                  float endX, float endY) {
                this.tool = tool;
                this.color = color;
                this.width = width;
                this.startX = startX;
                this.startY = startY;
                this.endX = endX;
                this.endY = endY;
                this.path = tool == TOOL_PEN ? new Path() : null;
                if (path != null) {
                    path.moveTo(startX, startY);
                    path.lineTo(startX + 0.5f, startY + 0.5f);
                    lastX = startX + 0.5f;
                    lastY = startY + 0.5f;
                }
            }

            void extendTo(float x, float y) {
                if (path != null) {
                    path.quadTo(lastX, lastY, (lastX + x) / 2f, (lastY + y) / 2f);
                    lastX = x;
                    lastY = y;
                }
                endX = x;
                endY = y;
            }
        }

        private final List<Shape> shapes = new ArrayList<>();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Shape current;
        private int tool = TOOL_NONE;
        private int ink = DEFAULT_INK;
        private float strokeDp = 4f;

        DrawLayer(Context context) {
            super(context);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(context.getResources().getDisplayMetrics().density * 4f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(ink);
            setBackgroundColor(Color.TRANSPARENT);
        }

        /** New strokes use this colour; what is already drawn keeps its own. */
        void setInk(int color) {
            ink = color;
        }

        /** The width of new strokes, in dp. */
        void setStrokeDp(float value) {
            strokeDp = Math.max(1f, value);
        }

        int getTool() {
            return tool;
        }

        boolean hasShapes() {
            return !shapes.isEmpty();
        }

        void setTool(int newTool) {
            tool = newTool;
            current = null;
            invalidate();
        }

        void clear() {
            shapes.clear();
            current = null;
            invalidate();
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (tool == TOOL_NONE) return false;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    current = new Shape(tool, ink, dp(strokeDp), event.getX(), event.getY(),
                            event.getX(), event.getY());
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (current != null) {
                        current.extendTo(event.getX(), event.getY());
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (current != null) {
                        current.extendTo(event.getX(), event.getY());
                        boolean big = Math.abs(current.endX - current.startX) > dp(6)
                                || Math.abs(current.endY - current.startY) > dp(6);
                        if (big) {
                            if (shapes.size() >= MAX_SHAPES) shapes.remove(0);
                            shapes.add(current);
                        }
                        current = null;
                        invalidate();
                        // The tool stays picked, so the next shape can be drawn
                        // right away without another tap on the button.
                    }
                    return true;
                default:
                    return false;
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            for (Shape shape : shapes) drawShape(canvas, shape);
            if (current != null) drawShape(canvas, current);
        }

        private void drawShape(Canvas canvas, Shape shape) {
            paint.setColor(shape.color);
            paint.setStrokeWidth(shape.width);
            if (shape.tool == TOOL_PEN) {
                if (shape.path != null) canvas.drawPath(shape.path, paint);
                return;
            }
            float left = Math.min(shape.startX, shape.endX);
            float top = Math.min(shape.startY, shape.endY);
            float right = Math.max(shape.startX, shape.endX);
            float bottom = Math.max(shape.startY, shape.endY);
            if (shape.tool == TOOL_CIRCLE) {
                canvas.drawOval(new RectF(left, top, right, bottom), paint);
            } else {
                canvas.drawRect(left, top, right, bottom, paint);
            }
        }

        private float dp(float value) {
            return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                    getResources().getDisplayMetrics());
        }
    }
}
