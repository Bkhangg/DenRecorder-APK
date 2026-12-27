package com.bkggds.denrecorder;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.app.NotificationManager;
import android.app.StatusBarManager;
import android.animation.ValueAnimator;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Icon;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.media.projection.MediaProjectionConfig;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.provider.Settings;
import android.service.quicksettings.TileService;
import android.util.DisplayMetrics;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    public static final String EXTRA_AUTO_START =
            "com.bkggds.denrecorder.extra.AUTO_START";

    private static final int REQ_PROJECTION = 1001;
    private static final int REQ_PERMISSIONS = 1002;
    private static final int REQ_MEDIA = 1003;
    private static final int REQ_WRITE_SETTINGS = 1003;
    private static final int REQ_OVERLAY = 1004;
    private static final int REQ_FOLDER = 1005;
    private static final int REQ_SHIZUKU = 1006;
    private static final int REQ_REGION_OVERLAY = 1012;
    private static final int REQ_ROW_PERMISSIONS = 1013;
    private static final int REQ_DELETE_MEDIA = 1014;

    /** Every file DenRecorder writes starts with this name. */
    private static final String SCREEN_RECORDING_PREFIX = "DenRecorder_";

    // Shadcn-style palette (zinc scale).
    // Shadcn palettes. The dark one is the original look; Settings → Theme
    // switches to the light one or follows the system.
    private int BG;
    private int CARD;
    private int BORDER;
    private int TEXT;
    private int MUTED;
    private int FAINT;
    private int PRIMARY;
    private int PRIMARY_FG;
    private int RED;
    private int GREEN;
    private int NAV;
    private int NAV_ACTIVE;
    /** The pill behind the picked bottom-bar item: a step stronger than cards. */
    private int NAV_SELECTED;
    private boolean lightTheme;

    private static final int MATCH = LinearLayout.LayoutParams.MATCH_PARENT;
    private static final int WRAP = LinearLayout.LayoutParams.WRAP_CONTENT;

    private SharedPreferences prefs;
    private Handler handler;

    private int screen = 0; // 0 = record, 1 = settings, 2 = recordings
    private FrameLayout rootView;
    private FrameLayout topDock;
    private LinearLayout topBar;
    private FrameLayout contentArea;
    private FrameLayout navDock;
    private FrameLayout navWrap;
    private View navShadow;
    private FrameLayout homeWrap;
    private FrameLayout settingsWrap;
    private FrameLayout recordingsWrap;
    private int insetLeft;
    private int insetTop;
    private int insetRight;
    private int insetBottom;
    private TextView screenTitle;
    private ImageView backButton;
    /** The Bản ghi title + subtitle and its Chọn/info actions, shown in the top bar. */
    private LinearLayout recordingsTitleBox;
    private LinearLayout recordingsHeaderActions;
    private ScrollView homeScroll;
    private ScrollView settingsScroll;
    private ScrollView recordingsScroll;
    private LinearLayout homeList;
    private LinearLayout settingsList;
    /** The tab of each settings part, and the card it shows. */
    private final List<TextView> settingsTabs = new ArrayList<>();
    private final List<View> settingsSections = new ArrayList<>();
    private HorizontalScrollView settingsTabScroll;
    /** One scrollable row of pill tabs, like the settings mock-up. */
    private LinearLayout settingsTabRow;
    /** The group container of the tab being built, for its heading + card. */
    private LinearLayout settingsGroupHost;
    private ValueAnimator permissionsAnim;
    /** Wrapper of the current group (heading + card), where hints go below. */
    private LinearLayout settingsGroupWrap;
    /** Which tab the rows being built belong to, for settings search. */
    private int settingsCurrentTab;
    /** Every setting row, so search can jump to it. */
    private final List<SettingsEntry> settingsEntries = new ArrayList<>();
    private LinearLayout settingsHeaderActions;
    private LinearLayout recordingsPageList;
    /** Floating hint shown while holding the Record nav item and sliding right. */
    private FrameLayout quickStartOverlay;
    private View quickStartFill;
    private TextView quickStartLabel;
    private ImageView quickStartIcon;
    private boolean quickOverlayArmed;
    private Runnable quickHoldRunnable;
    private boolean quickHoldActive;
    private boolean quickArmed;
    private float quickDownX;
    private float quickDownY;
    /** True for the next start when it came from the slide-to-record gesture. */
    private boolean quickStartPending;
    private boolean settingsRevealed;
    private boolean recordingsRevealed;
    /** The separate permissions section: collapsed by default when the app opens. */
    private LinearLayout permissionsCard;
    private LinearLayout permissionsBody;
    private ImageView permissionsArrow;
    private ImageView permissionsIcon;
    private TextView permissionsBadge;
    private boolean permissionsExpanded;
    /** Settings hint shown for each option row: tapping the row folds it in or out. */
    private final java.util.Map<View, Runnable> hintToggles =
            new java.util.WeakHashMap<>();

    private TextView heroTitle;
    private TextView heroBody;
    private LinearLayout heroCard;
    private LinearLayout heroTitleRow;
    private TextView statusView;
    private LinearLayout mainButton;
    private FrameLayout mainButtonHost;
    private View recordBurstRing;
    private View recordBurstRing2;
    private View recordSheen;
    private ImageView mainIcon;
    private TextView mainLabel;
    private ValueAnimator mainButtonAnim;
    private ValueAnimator mainIconAnim;
    private ValueAnimator mainLabelAnim;
    private ValueAnimator ringAnim1;
    private ValueAnimator ringAnim2;
    private ValueAnimator sheenAnim;
    private ValueAnimator mainButtonBlurAnim;
    private View mainButtonBlurView;

    private TextView resolutionValueView;
    private TextView aspectRatioValueView;
    /** Beta: record in a standard 16:9 / 9:16 frame at the picked size. */
    private boolean standardFrameBeta;
    private ShadcnSwitch standardFrameSwitch;
    private TextView regionValueView;
    /** Set when the area frame was asked for but the overlay permission is missing. */
    private boolean pendingRegionPick;
    private TextView bitrateValueView;
    /** Small "~225 MB/min" line under the bitrate value. */
    private TextView bitrateSubView;
    private TextView fpsValueView;
    private TextView codecValueView;
    private TextView audioValueView;
    private TextView sampleRateValueView;
    private TextView countdownValueView;
    private TextView batteryValueView;
    private TextView tileValueView;
    private TextView languageValueView;
    private TextView themeValueView;
    private TextView uiScaleValueView;
    private TextView micPermissionValueView;
    private TextView notificationsPermissionValueView;
    private TextView overlayPermissionValueView;
    private ShadcnSwitch islandSwitch;
    private TextView islandModeValueView;
    private TextView shizukuValueView;
    private TextView storageValueView;
    private TextView orientationValueView;
    private ShadcnSwitch drawSwitch;
    private ShadcnSwitch markerSwitch;
    private TextView drawNeedHint;
    private ShadcnSwitch performanceSwitch;
    private ShadcnSwitch cleanBgSwitch;
    private ShadcnSwitch autoDndSwitch;
    private TextView cleanModeValueView;
    private TextView cleanAppsValueView;
    private LinearLayout cleanSubGroup;
    /** Third-party app list for the cleaner picker, loaded in the background. */
    private List<GameCleaner.AppEntry> cleanAppsCache;
    private boolean cleanAppsLoading;
    private final List<Runnable> cleanAppsWaiters = new ArrayList<>();
    private final ExecutorService cleanAppsExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "clean-apps");
        thread.setDaemon(true);
        return thread;
    });
    private final List<CleanWarning> cleanWarnings = new ArrayList<>();
    private static final int AMBER = 0xFFF59E0B;
    private View recordingDot;
    private ValueAnimator dotAnimator;
    /** Record page header actions: the status pill and info button. */
    private LinearLayout homeHeaderActions;
    /** Record page summary card and quick controls. */
    private TextView homeConfigTitle;
    private TextView homeConfigSub;
    private TextView homeStorageText;
    private final List<TextView> homePresetChips = new ArrayList<>();
    private TextView homeAudioValue;
    private TextView homeSpeedValue;
    private TextView homeOrientationValue;
    private TextView homeCountdownValue;

    private LinearLayout recordingsList;
    /** Subtitle under "Bản ghi" in the top bar: count • total size. */
    private TextView recordingsSummary;
    private String recordingsSummaryText = " ";
    private LinearLayout recordingsSelectionRow;
    /** Search text, filter chip and order of the recordings list. */
    private String recSearch = "";
    private int recSort;
    private int recFilter;
    private EditText recordingsSearchField;
    private TextView recSortChip;
    private final List<TextView> recFilterChips = new ArrayList<>();
    private boolean recordingsSelectMode;
    /** What the rows on screen were built from, to skip needless rebuilds. */
    private String recordingsSignature = "";
    private boolean recordingsLoaded;
    /** The last list read, so changing the mode can redraw without a read. */
    private final List<Recording> recordingsCache = new ArrayList<>();
    /** How many rows "All" shows; "Show more" adds to it. */
    private int recordingsVisible = 20;
    /** Set when only the number of rows changed, so the list is drawn again. */
    private boolean recordingsRedraw;
    /** The videos permission is asked for once, the first time the tab opens. */
    private boolean askedMediaAccess;
    private static final int RECORDINGS_STEP = 40;
    private boolean recordingsQuerying;
    private boolean recordingsQueryAgain;
    private final java.util.LinkedHashSet<String> selectedRecordings =
            new java.util.LinkedHashSet<>();
    /** MediaStore items waiting for Android's delete confirmation. */
    private final List<Uri> pendingDeleteUris = new ArrayList<>();
    /** Marker keys whose videos wait for Android's delete confirmation. */
    private final List<String> pendingDeleteKeys = new ArrayList<>();
    private boolean pendingDeleteFromSelection;
    private String pendingDeleteToast;
    private TextView selectButton;
    /** "Select all" / "Clear" beside it while choosing videos to delete. */
    private TextView selectAllButton;
    private TextView deleteSelectedButton;

    private LinearLayout navRecord;
    private LinearLayout navRecordings;
    private LinearLayout navSettings;
    private ImageView navRecordIcon;
    private ImageView navRecordingsIcon;
    private ImageView navSettingsIcon;
    private TextView navRecordLabel;
    private TextView navRecordingsLabel;
    private TextView navSettingsLabel;
    private FrameLayout navBar;
    private View navIndicator;
    private ValueAnimator navIndicatorAnim;
    private boolean navIndicatorReady;
    /** Continuous pill position across the three tabs: 0 Record, 1 Recordings, 2 Settings. */
    private float navSlotPos;
    /** Horizontal page slide between the three screens, driven by taps and swipes. */
    private ValueAnimator pagerAnim;
    private boolean pagerSettling;
    private boolean pagerDragging;
    private float pagerDownX;
    private float pagerDownY;
    private boolean navTouchTracking;
    private boolean navTouchDragging;
    /** Dragging the pill itself across the bottom bar in the finger's direction. */
    private boolean navPillDragging;
    private boolean navPressed;
    private int navLastTickSlot = -1;
    private int navPillBaseSlot;
    private float navPillRawSlot;
    private float navPillTabWidth;
    private float navDownX;
    private float navDownY;
    private VelocityTracker navVelocity;
    private float pagerWidth;
    private int pagerDir;
    private int pagerNeighborScreen = -1;
    private int pagerTouchSlop;
    private VelocityTracker pagerVelocity;
    private View pagerDragView;
    private View pagerNeighborView;

    private Object backCallback;

    private int audioSource = ScreenRecorder.AUDIO_INTERNAL;
    private int sampleRate = 48000;
    private String aspectRatio = "original";
    private int countdownSec = 3;
    private int resWidth;          // 0 = native
    private int videoFps = 60;
    private int bitrateMbps = 32;
    private String codec = "avc";
    private String language = "en";
    private String theme = "auto";
    private String orientation = "auto";
    private boolean drawOverlay = true;
    private int drawSize = 1;
    private boolean drawAutoHide;
    private boolean markerButton = true;
    /** Interface scale: all spacing and text sizes use this percentage. */
    private int uiScalePercent = 100;
    private float uiScale = 1f;
    private TextView drawSizeValueView;
    private TextView drawModeValueView;
    /** What turning the display off does: "stop" or "resume" when it is back. */
    private String screenOffAction = "stop";
    private TextView screenOffValueView;
    /** The GitHub release, when it is newer than this build. */
    private UpdateChecker.Release pendingUpdate;
    private boolean updateChecking;
    private boolean updateDownloading;
    /** The APK waiting for the one-time "install apps" permission. */
    private java.io.File pendingInstall;
    /** True when the user allowed installs first and the download should carry on. */
    private boolean pendingUpdateDownload;
    private TextView updateValueView;
    /** What the updates row says; kept while Settings is not built yet. */
    private String updateState;
    private LinearLayout updateBanner;
    private TextView updateBannerText;
    private boolean perfMode = true;
    private boolean pendingStart;
    private final rikka.shizuku.Shizuku.OnRequestPermissionResultListener shizukuPermissionListener =
            (requestCode, grantResult) -> onShizukuPermissionResult(requestCode, grantResult);
    private boolean sawRecording;
    private boolean projectionRequested;
    private boolean uiRecording;
    /** Set between accepting Android's capture prompt and the service taking over. */
    private boolean uiStartPending;
    private long uiStartPendingAt;
    private boolean dialogShown;
    private long stopDetectedAt;

    private final ExecutorService thumbPool = Executors.newFixedThreadPool(2);
    private final LruCache<String, Bitmap> thumbCache = new LruCache<String, Bitmap>(48);

    /** The folder recordings are saved in, relative to shared storage. */
    /** Reads the theme choice and fills the palette that matches it. */
    private void applyTheme() {
        String mode = prefs == null ? "auto" : prefs.getString("theme", "auto");
        boolean light = "light".equals(mode) || ("auto".equals(mode) && systemIsLight());
        lightTheme = light;
        if (light) {
            BG = Color.parseColor("#FFFFFF");
            CARD = Color.parseColor("#FFFFFF");
            BORDER = Color.parseColor("#E4E4E7");
            TEXT = Color.parseColor("#09090B");
            MUTED = Color.parseColor("#52525B");
            FAINT = Color.parseColor("#71717A");
            PRIMARY = Color.parseColor("#18181B");
            PRIMARY_FG = Color.parseColor("#FAFAFA");
            RED = Color.parseColor("#DC2626");
            GREEN = Color.parseColor("#16A34A");
            NAV = Color.parseColor("#FFFFFF");
            NAV_ACTIVE = Color.parseColor("#F4F4F5");
            NAV_SELECTED = Color.parseColor("#F4F4F5");
        } else {
            BG = Color.parseColor("#09090B");
            CARD = Color.parseColor("#111113");
            BORDER = Color.parseColor("#27272A");
            TEXT = Color.parseColor("#FAFAFA");
            MUTED = Color.parseColor("#A1A1AA");
            FAINT = Color.parseColor("#71717A");
            PRIMARY = Color.parseColor("#FAFAFA");
            PRIMARY_FG = Color.parseColor("#09090B");
            RED = Color.parseColor("#EF4444");
            GREEN = Color.parseColor("#22C55E");
            NAV = Color.parseColor("#18181B");
            NAV_ACTIVE = Color.parseColor("#27272A");
            NAV_SELECTED = Color.parseColor("#3F3F46");
        }
    }

    /** Cards sit on a barely tinted surface in the light recordings page. */
    private int recordingsBackground() {
        return lightTheme ? Color.parseColor("#FAFAFA") : BG;
    }

    private GradientDrawable dotDrawable(int color) {
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(color);
        return dot;
    }

    /** Green dot for the idle status pill. */
    private int statusReadyColor() {
        return lightTheme ? Color.parseColor("#22C55E") : GREEN;
    }

    private static final int STATUS_BUSY_COLOR = 0xFFF59E0B;

    /** Avoids a new drawable when the dot already has this colour. */
    private int statusDotColor = 0;
    private void setStatusDotColor(int color) {
        if (recordingDot == null || statusDotColor == color) return;
        statusDotColor = color;
        recordingDot.setBackground(dotDrawable(color));
    }

    private boolean systemIsLight() {
        try {
            int mode = getResources().getConfiguration().uiMode
                    & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
            return mode != android.content.res.Configuration.UI_MODE_NIGHT_YES;
        } catch (Exception e) {
            return false;
        }
    }

    /** Status and navigation bars follow the theme, icons included. */
    private void styleSystemBars() {
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        int flags = 0;
        if (Build.VERSION.SDK_INT >= 23) {
            flags |= lightTheme ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            flags |= lightTheme ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    private String saveFolder() {
        String folder = prefs.getString("saveFolder", "Movies/Screen Recorder");
        if (folder == null) folder = "Movies/Screen Recorder";
        folder = folder.replaceAll("^/+", "").replaceAll("/+$", "");
        return folder.isEmpty() ? "Movies/Screen Recorder" : folder;
    }

    /** The area frame runs in another window; it says so when it was saved. */
    private final android.content.BroadcastReceiver regionSaved =
            new android.content.BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    updateRegionValue();
                }
            };

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            updateUi();
            // A second is only needed for the timer; with nothing recording the
            // screen is static and a slower check costs nothing.
            boolean active = RecorderService.isRecording || RecorderService.isStarting()
                    || uiRecording || uiStartPending || sawRecording;
            handler.postDelayed(this, active ? 1_000 : 2_500);
        }
    };

    /** Checks GitHub again every quarter hour while the app stays open. */
    private final Runnable updateCheckLoop = new Runnable() {
        @Override
        public void run() {
            if (isFinishing()) return;
            checkForUpdates(false);
            handler.postDelayed(this, 15L * 60 * 1000);
        }
    };

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(LocaleHelper.PREFS, MODE_PRIVATE);
        int savedScale = prefs.getInt("uiScalePercent", 100);
        uiScalePercent = Math.max(70, Math.min(120, savedScale));
        if (savedScale != uiScalePercent) {
            prefs.edit().putInt("uiScalePercent", uiScalePercent).apply();
        }
        uiScale = uiScalePercent / 100f;
        ShizukuBridge.addPermissionListener(shizukuPermissionListener);
        try {
            android.content.IntentFilter filter =
                    new android.content.IntentFilter(RegionPickerService.ACTION_SAVED);
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(regionSaved, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(regionSaved, filter);
            }
        } catch (Exception ignored) { }
        // A recording that was killed (update, force-stop, low memory) can leave
        // the screen rotation locked where it recorded; opening the app puts the
        // user's own setting back.
        RotationLock.restoreIfStale(this);
        applyTheme();
        styleSystemBars();

        audioSource = prefs.getInt("audio", ScreenRecorder.AUDIO_INTERNAL);
        sampleRate = prefs.getInt("sampleRate", 48000);
        aspectRatio = prefs.getString("aspectRatio", "original");
        standardFrameBeta = prefs.getBoolean("standardFrameBeta", false);
        countdownSec = prefs.getInt("countdownSec", 3);
        resWidth = prefs.getInt("resWidth", 0);
        videoFps = prefs.getInt("fps", 60);
        bitrateMbps = prefs.getInt("bitrateMbps", 32);
        codec = prefs.getString("codec", "avc");
        language = LocaleHelper.chosen(this);
        theme = prefs.getString("theme", "auto");
        orientation = prefs.getString("orientation", "auto");
        perfMode = prefs.getBoolean("perfMode", true);
        drawOverlay = prefs.getBoolean("drawOverlay", true);
        drawSize = prefs.getInt("drawSize", 1);
        drawAutoHide = prefs.getBoolean("drawAutoHide", false);
        markerButton = prefs.getBoolean("markerButton", true);
        screenOffAction = prefs.getString("screenOffAction", "stop");
        // Recent/all tabs and the "All videos" filter control were removed;
        // discard an old filter preference so upgrades always show the full list.
        prefs.edit().remove("recFilter").apply();
        recSort = prefs.getInt("recSort", 0);
        handler = new Handler(Looper.getMainLooper());
        buildUi();
        GameCleaner.setStateListener(this::onCleanerStateChanged);
        GameCleaner.recoverOnStartupAsync(this, () -> {
            if (!isFinishing()) refreshCleanupUi();
        });
        boolean openSettings = prefs.getBoolean("openSettingsNext", false);
        if (openSettings) prefs.edit().putBoolean("openSettingsNext", false).apply();
        showScreen(openSettings ? 1 : 0);
        updateQualityValues();
        updateAudioValue();
        updateSampleRateValue();
        updateBatteryValue();
        updateTileValue();
        updateLanguageValue();
        handleAutoStart(getIntent());
        maybeShowSetup();
        maybeCheckUpdates();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleAutoStart(intent);
    }

    /** Started from the Quick Settings tile: go straight to the capture prompt. */
    private void handleAutoStart(Intent intent) {
        if (intent == null || !intent.getBooleanExtra(EXTRA_AUTO_START, false)) return;
        intent.removeExtra(EXTRA_AUTO_START);
        if (RecorderService.isBusy()) return;
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!isFinishing() && !projectionRequested && !pendingStart
                        && !RecorderService.isBusy()) {
                    beginStart();
                }
            }
        }, 300);
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration configuration) {
        super.onConfigurationChanged(configuration);
        // Rotation can change the screen width, cutouts and where the
        // navigation bar sits; refresh the responsive spacing right away and
        // once more after the new layout pass.
        applyInsetSpacing();
        updateLayoutMetrics();
        if (rootView != null) {
            rootView.requestApplyInsets();
            rootView.post(() -> {
                applyInsetSpacing();
                updateLayoutMetrics();
                abortPagerMotion();
                if (navBar != null) updateNavIndicator(screen, false);
            });
        }
        if (!"auto".equals(prefs.getString("theme", "auto"))) return;
        boolean wasLight = lightTheme;
        if (wasLight != systemIsLight()) recreate();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Installed apps may have changed while the app was away.
        cleanAppsCache = null;
        handler.removeCallbacks(poll);
        handler.post(poll);
        updateBatteryValue();
        updateShizukuValue();
        updateAccessValues();
        refreshCleanupUi();
        // Pending suspended apps can be unlocked as soon as Shizuku returns.
        GameCleaner.recoverOnStartupAsync(this, () -> {
            if (!isFinishing()) refreshCleanupUi();
        });
        // Keep the phone's own rotation at hand, so a game that turns the
        // screen sideways can be undone when the recording ends.
        RotationLock.rememberUserLock(this);
        updateRegionValue();
        // The update was waiting for "install unknown apps": the user may have
        // just allowed it, so the install (or the download it was waiting on)
        // goes on without another tap.
        if (pendingInstall != null) {
            if (canInstallUpdates()) {
                java.io.File apk = pendingInstall;
                pendingInstall = null;
                pendingUpdateDownload = false;
                UpdateChecker.install(this, apk);
            } else {
                // Back from the setting without allowing installs: keep the
                // downloaded update aside until the user asks again.
                pendingInstall = null;
            }
        } else if (pendingUpdateDownload) {
            pendingUpdateDownload = false;
            if (canInstallUpdates() && pendingUpdate != null && !updateDownloading) {
                downloadUpdate();
            }
        }
        // Look for a newer release again when the app comes back to the front;
        // the check is throttled, so this costs nothing when nothing changed.
        maybeCheckUpdates();
        handler.removeCallbacks(updateCheckLoop);
        handler.postDelayed(updateCheckLoop, 15L * 60 * 1000);
        // A recording that went on while another app was in front: bring the
        // pulsing dot back now that this screen is the one in front again.
        if (uiRecording && RecorderService.isRecording) startDotAnimation();
        // Markers can be added, renamed or removed in the player, so the list
        // reads again when the app comes back to the front.
        if (recordingsLoaded && recordingsPageList != null) {
            recordingsSignature = "";
            recordingsRedraw = true;
            queryRecordings();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Nothing here has to run while another app is in front: the recording
        // carries on in the service, and the poll and the dot (a 60 fps
        // animation of its own) are put away so a game and the shade stay
        // smooth.
        handler.removeCallbacks(poll);
        handler.removeCallbacks(updateCheckLoop);
        dismissQuickGesture();
        stopDotAnimation();
    }

    /**
     * The notification shade, the capture dialog or a floating window takes the
     * focus away without pausing this screen. The pulsing dot is a redraw every
     * frame, so it is stopped for as long as something else is on top.
     */
    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus) {
            // The shade, the capture dialog or a floating window is on top:
            // nothing on this screen is visible, so neither the refresh nor the
            // pulsing dot (a redraw every frame) has to run.
            handler.removeCallbacks(poll);
            stopDotAnimation();
        } else {
            handler.removeCallbacks(poll);
            handler.post(poll);
            if (uiRecording && RecorderService.isRecording) startDotAnimation();
        }
    }

    @Override
    protected void onDestroy() {
        try {
            unregisterReceiver(regionSaved);
        } catch (Exception ignored) { }
        if (dotAnimator != null) {
            dotAnimator.cancel();
            dotAnimator = null;
        }
        handler.removeCallbacks(updateCheckLoop);
        dismissQuickGesture();
        ShizukuBridge.removePermissionListener(shizukuPermissionListener);
        GameCleaner.setStateListener(null);
        cleanAppsWaiters.clear();
        try { thumbPool.shutdownNow(); } catch (Exception ignored) { }
        try { cleanAppsExecutor.shutdownNow(); } catch (Exception ignored) { }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (screen != 0) {
            showScreen(0);
            return;
        }
        super.onBackPressed();
    }

    /** Back goes to the record screen first, it only leaves the app from there. */
    @SuppressWarnings("NewApi")
    private void updateBackCallback() {
        if (Build.VERSION.SDK_INT < 33) return;
        try {
            android.window.OnBackInvokedDispatcher dispatcher = getOnBackInvokedDispatcher();
            if (backCallback != null) {
                dispatcher.unregisterOnBackInvokedCallback(
                        (android.window.OnBackInvokedCallback) backCallback);
                backCallback = null;
            }
            if (screen != 0) {
                android.window.OnBackInvokedCallback callback = this::showRecordScreen;
                dispatcher.registerOnBackInvokedCallback(
                        android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback);
                backCallback = callback;
            }
        } catch (Exception ignored) { }
    }

    private void showRecordScreen() {
        showScreen(0);
    }

    // ---------- UI ----------

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        rootView = root;
        root.setBackgroundColor(BG);
        root.setClipChildren(false);
        setContentView(root);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        root.addView(column, new FrameLayout.LayoutParams(MATCH, MATCH));

        // Top bar lives in a dock that follows the system insets. The bar is
        // capped to the content width so it stays aligned in landscape.
        topDock = new FrameLayout(this);
        column.addView(topDock, new LinearLayout.LayoutParams(MATCH, WRAP));

        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(10), dp(8), dp(10), dp(6));
        topDock.addView(topBar, new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER_HORIZONTAL));

        backButton = iconButton(R.drawable.ic_back, FAINT);
        backButton.setOnClickListener(v -> showScreen(0));
        topBar.addView(backButton, new LinearLayout.LayoutParams(dp(40), dp(40)));
        backButton.setVisibility(View.GONE);

        screenTitle = label(getString(R.string.app_name), 24, TEXT, true);
        LinearLayout.LayoutParams titleParams =
                new LinearLayout.LayoutParams(0, WRAP, 1f);
        titleParams.setMargins(dp(8), 0, 0, 0);
        topBar.addView(screenTitle, titleParams);

        // The Bản ghi tab has its own two-line header (title + summary) and
        // Chọn/info actions, while keeping the same fixed top-bar height as
        // the other two screens so switching pages never makes them jump.
        recordingsTitleBox = new LinearLayout(this);
        recordingsTitleBox.setOrientation(LinearLayout.VERTICAL);
        recordingsTitleBox.setGravity(Gravity.CENTER_VERTICAL);
        recordingsTitleBox.setVisibility(View.GONE);
        TextView recordingsHeaderTitle = label(getString(R.string.nav_recordings), 21, TEXT, true);
        recordingsHeaderTitle.setIncludeFontPadding(false);
        recordingsTitleBox.addView(recordingsHeaderTitle, new LinearLayout.LayoutParams(WRAP, WRAP));
        recordingsSummary = label(recordingsSummaryText, 11, FAINT, false);
        recordingsSummary.setIncludeFontPadding(false);
        recordingsTitleBox.addView(recordingsSummary, lp(WRAP, WRAP, 0, 1, 0, 0));
        LinearLayout.LayoutParams recordingsTitleParams =
                new LinearLayout.LayoutParams(0, WRAP, 1f);
        recordingsTitleParams.setMargins(dp(8), 0, 0, 0);
        topBar.addView(recordingsTitleBox, recordingsTitleParams);

        recordingsHeaderActions = new LinearLayout(this);
        recordingsHeaderActions.setOrientation(LinearLayout.HORIZONTAL);
        recordingsHeaderActions.setGravity(Gravity.CENTER_VERTICAL);
        recordingsHeaderActions.setVisibility(View.GONE);
        selectButton = label(getString(R.string.select_recordings), 13, TEXT, true);
        selectButton.setPadding(dp(8), dp(10), dp(8), dp(10));
        selectButton.setClickable(true);
        selectButton.setFocusable(true);
        selectButton.setOnClickListener(v -> setSelectMode(!recordingsSelectMode));
        recordingsHeaderActions.addView(selectButton, new LinearLayout.LayoutParams(WRAP, WRAP));
        // Beside Chọn: select every video on screen in one tap (and clear them
        // again), shown only while choosing videos to delete.
        selectAllButton = label(getString(R.string.select_all), 13, TEXT, true);
        selectAllButton.setPadding(dp(8), dp(10), dp(8), dp(10));
        selectAllButton.setClickable(true);
        selectAllButton.setFocusable(true);
        selectAllButton.setVisibility(View.GONE);
        selectAllButton.setOnClickListener(v -> toggleSelectAll());
        recordingsHeaderActions.addView(selectAllButton,
                new LinearLayout.LayoutParams(WRAP, WRAP));
        ImageView recordingsInfoButton = iconButton(R.drawable.ic_info_outline, MUTED);
        recordingsInfoButton.setContentDescription(getString(R.string.recordings_info_title));
        recordingsInfoButton.setOnClickListener(v -> showRecordingsInfo());
        recordingsHeaderActions.addView(recordingsInfoButton,
                new LinearLayout.LayoutParams(dp(36), dp(36)));
        topBar.addView(recordingsHeaderActions, new LinearLayout.LayoutParams(WRAP, WRAP));

        // Record page header: a compact status pill (green dot + short state)
        // and the info button that explains the screen.
        homeHeaderActions = new LinearLayout(this);
        homeHeaderActions.setOrientation(LinearLayout.HORIZONTAL);
        homeHeaderActions.setGravity(Gravity.CENTER_VERTICAL);
        homeHeaderActions.setVisibility(View.VISIBLE);

        LinearLayout statusPill = new LinearLayout(this);
        statusPill.setOrientation(LinearLayout.HORIZONTAL);
        statusPill.setGravity(Gravity.CENTER_VERTICAL);
        statusPill.setBackground(round(NAV_ACTIVE, 18, 0));
        statusPill.setPadding(dp(10), dp(6), dp(11), dp(6));
        homeHeaderActions.addView(statusPill, new LinearLayout.LayoutParams(WRAP, WRAP));

        recordingDot = new View(this);
        recordingDot.setBackground(dotDrawable(statusReadyColor()));
        statusPill.addView(recordingDot, new LinearLayout.LayoutParams(dp(8), dp(8)));

        statusView = label(getString(R.string.home_status_ready), 12, TEXT, false);
        statusView.setSingleLine(true);
        statusView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        statusView.setMaxWidth(dp(132));
        LinearLayout.LayoutParams statusTextParams =
                new LinearLayout.LayoutParams(WRAP, WRAP);
        statusTextParams.setMargins(dp(6), 0, 0, 0);
        statusPill.addView(statusView, statusTextParams);

        ImageView homeInfoButton = iconButton(R.drawable.ic_info_outline, MUTED);
        homeInfoButton.setContentDescription(getString(R.string.home_info_title));
        homeInfoButton.setOnClickListener(v -> showCard(
                getString(R.string.home_info_title),
                getString(R.string.hint_home),
                getString(R.string.action_ok), null, null, null));
        LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(dp(36), dp(36));
        infoParams.setMargins(dp(6), 0, 0, 0);
        homeHeaderActions.addView(homeInfoButton, infoParams);
        topBar.addView(homeHeaderActions, new LinearLayout.LayoutParams(WRAP, WRAP));

        // Settings header: search jumps to any setting by name, the info
        // button says how the screen works.
        settingsHeaderActions = new LinearLayout(this);
        settingsHeaderActions.setOrientation(LinearLayout.HORIZONTAL);
        settingsHeaderActions.setGravity(Gravity.CENTER_VERTICAL);
        settingsHeaderActions.setVisibility(View.GONE);

        ImageView settingsSearchButton = iconButton(R.drawable.ic_search, MUTED);
        settingsSearchButton.setContentDescription(getString(R.string.settings_search));
        settingsSearchButton.setOnClickListener(v -> showSettingsSearch());
        settingsHeaderActions.addView(settingsSearchButton,
                new LinearLayout.LayoutParams(dp(36), dp(36)));

        ImageView settingsInfoButton = iconButton(R.drawable.ic_info_outline, MUTED);
        settingsInfoButton.setContentDescription(getString(R.string.settings_info_title));
        settingsInfoButton.setOnClickListener(v -> showCard(
                getString(R.string.settings_info_title),
                getString(R.string.settings_info_body),
                getString(R.string.action_ok), null, null, null));
        LinearLayout.LayoutParams settingsInfoParams =
                new LinearLayout.LayoutParams(dp(36), dp(36));
        settingsInfoParams.setMargins(dp(4), 0, 0, 0);
        settingsHeaderActions.addView(settingsInfoButton, settingsInfoParams);
        topBar.addView(settingsHeaderActions, new LinearLayout.LayoutParams(WRAP, WRAP));

        // Screens live in a pager that follows horizontal swipes.
        contentArea = new PagerArea(this);
        column.addView(contentArea, new LinearLayout.LayoutParams(MATCH, 0, 1f));

        // Every page has its own solid background: while two pages slide side
        // by side, the outgoing page's text must not show through the new one.
        contentArea.setBackgroundColor(BG);
        contentArea.setClipChildren(true);

        homeScroll = new FriendlyScrollView(this);
        homeScroll.setFillViewport(true);
        homeScroll.setClipToPadding(false);
        homeScroll.setBackgroundColor(recordingsBackground());
        contentArea.addView(homeScroll, new FrameLayout.LayoutParams(MATCH, MATCH));

        settingsScroll = new FriendlyScrollView(this);
        settingsScroll.setFillViewport(true);
        settingsScroll.setClipToPadding(false);
        settingsScroll.setBackgroundColor(recordingsBackground());
        contentArea.addView(settingsScroll, new FrameLayout.LayoutParams(MATCH, MATCH));
        settingsScroll.setVisibility(View.GONE);

        recordingsScroll = new FriendlyScrollView(this);
        recordingsScroll.setFillViewport(true);
        recordingsScroll.setClipToPadding(false);
        recordingsScroll.setBackgroundColor(recordingsBackground());
        contentArea.addView(recordingsScroll, new FrameLayout.LayoutParams(MATCH, MATCH));
        recordingsScroll.setVisibility(View.GONE);

        // Only the screen that opens first is built here. Settings and the
        // recordings are built the first time they are opened: building all
        // three made the app take a noticeable moment to show its window.
        buildHome();

        // Floating bottom navigation bar. The pill behind the picked item is
        // one view of its own, so it slides between the three items instead of
        // jumping from one background to the next. A soft shadow sits behind it.
        navDock = new FrameLayout(this);
        navDock.setClipChildren(false);
        root.addView(navDock, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM));

        navWrap = new FrameLayout(this);
        navWrap.setClipChildren(false);
        navDock.addView(navWrap, new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER_HORIZONTAL));

        navShadow = new View(this);
        navShadow.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        navShadow.setBackground(new PillShadowDrawable(
                getResources().getDisplayMetrics().density, 35f, NAV, BORDER, !lightTheme));
        navWrap.addView(navShadow,
                new FrameLayout.LayoutParams(dp(392), dp(102), Gravity.CENTER));

        navBar = new FrameLayout(this) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent ev) {
                int action = ev.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    setNavPressed(true);
                } else if (action == MotionEvent.ACTION_UP
                        || action == MotionEvent.ACTION_CANCEL) {
                    setNavPressed(false);
                }
                return super.dispatchTouchEvent(ev);
            }
            @Override
            public boolean onInterceptTouchEvent(MotionEvent ev) {
                return navTouchIntercept(ev) || super.onInterceptTouchEvent(ev);
            }
            @Override
            public boolean onTouchEvent(MotionEvent ev) {
                return navTouchEvent(ev) || super.onTouchEvent(ev);
            }
        };
        navBar.setClipChildren(false);
        navBar.setBackground(round(NAV, 35, BORDER));
        navWrap.addView(navBar, new FrameLayout.LayoutParams(dp(360), WRAP, Gravity.CENTER));

        navIndicator = new View(this);
        navIndicator.setBackground(round(NAV_SELECTED, 28, 0));
        navIndicator.setElevation(dp(1));
        FrameLayout.LayoutParams indicatorParams = new FrameLayout.LayoutParams(dp(116), dp(56));
        indicatorParams.gravity = Gravity.START | Gravity.TOP;
        indicatorParams.setMargins(0, dp(7), 0, 0);
        navBar.addView(navIndicator, indicatorParams);

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setPadding(dp(7), dp(7), dp(7), dp(7));
        // Keep the icons and labels above the raised pill's shadow/elevation.
        // The row itself has no background outline, so it casts no shadow.
        nav.setTranslationZ(dp(24));
        navBar.addView(nav, new FrameLayout.LayoutParams(MATCH, WRAP));

        navRecordings = navItem(R.drawable.ic_video_folder, getString(R.string.nav_recordings));
        navRecordingsIcon = (ImageView) navRecordings.getChildAt(0);
        navRecordingsLabel = (TextView) navRecordings.getChildAt(1);
        navRecordings.setOnClickListener(v -> showScreen(2));
        nav.addView(navRecordings, new LinearLayout.LayoutParams(0, dp(56), 1f));

        navRecord = navItem(R.drawable.ic_record, getString(R.string.nav_record));
        navRecordIcon = (ImageView) navRecord.getChildAt(0);
        navRecordLabel = (TextView) navRecord.getChildAt(1);
        navRecord.setOnClickListener(v -> showScreen(0));
        nav.addView(navRecord, new LinearLayout.LayoutParams(0, dp(56), 1f));

        navSettings = navItem(R.drawable.ic_settings, getString(R.string.nav_settings));
        navSettingsIcon = (ImageView) navSettings.getChildAt(0);
        navSettingsLabel = (TextView) navSettings.getChildAt(1);
        navSettings.setOnClickListener(v -> showScreen(1));
        nav.addView(navSettings, new LinearLayout.LayoutParams(0, dp(56), 1f));

        setupQuickRecordGesture();
        buildQuickStartOverlay();

        nav.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (navIndicator == null) return;
            // Never interrupt a running slide because a layout pass happened.
            boolean animating = (navIndicatorAnim != null && navIndicatorAnim.isRunning())
                    || (pagerAnim != null && pagerAnim.isRunning()) || pagerDragging
                    || navTouchDragging || navPillDragging || navPressed;
            if (!animating) {
                navSlotPos = slotForScreen(screen);
                placeNavIndicator(navSlotPos);
            }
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
            applyWindowInsets(l, t, r, b);
            return insets;
        });
        applyWindowInsets(0, barHeight("status_bar_height"), 0, barHeight("navigation_bar_height"));
        root.requestApplyInsets();
    }

    /** True when the app window is currently wider than it is tall. */
    private boolean isLandscapeNow() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        return dm.widthPixels > dm.heightPixels;
    }

    /** Applies system bar and cutout insets so both orientations stay balanced. */
    private void applyWindowInsets(int left, int top, int right, int bottom) {
        insetLeft = Math.max(0, left);
        insetTop = Math.max(0, top);
        insetRight = Math.max(0, right);
        insetBottom = Math.max(0, bottom);
        applyInsetSpacing();
        updateLayoutMetrics();
    }

    /** Re-applies spacing that depends on the orientation and system insets. */
    private void applyInsetSpacing() {
        boolean landscape = isLandscapeNow();
        if (topDock != null) topDock.setPadding(insetLeft, 0, insetRight, 0);
        if (topBar != null) {
            int padTop = landscape ? dp(4) : dp(8);
            int padBottom = landscape ? dp(4) : dp(6);
            topBar.setPadding(dp(10), padTop + insetTop, dp(10), padBottom);
            // Always leave room for the 40dp back button height, even on the
            // Record page where the button is gone, so pages never shift down.
            ViewGroup.LayoutParams tlp = topBar.getLayoutParams();
            if (tlp != null) {
                int h = dp(40) + padTop + insetTop + padBottom;
                if (tlp.height != h) {
                    tlp.height = h;
                    topBar.setLayoutParams(tlp);
                }
            }
        }
        if (contentArea != null) contentArea.setPadding(insetLeft, 0, insetRight, 0);
        int bottomPad = dp(landscape ? 100 : 140) + insetBottom;
        int topPad = dp(landscape ? 2 : 6);
        if (homeScroll != null) {
            homeScroll.setPadding(0, topPad, 0, bottomPad);
        }
        if (settingsScroll != null) {
            settingsScroll.setPadding(0, topPad, 0, bottomPad);
        }
        if (recordingsScroll != null) {
            recordingsScroll.setPadding(0, topPad, 0, bottomPad);
        }
        if (navDock != null) {
            // The wrap has 16dp of transparent shadow room under the pill, so
            // the dock leaves the rest of the gap (smaller in landscape).
            int gap = dp(landscape ? 16 : 30);
            navDock.setPadding(insetLeft, 0, insetRight, Math.max(0, gap + insetBottom - dp(16)));
            if (quickStartOverlay != null) {
                ViewGroup.LayoutParams raw = quickStartOverlay.getLayoutParams();
                if (raw instanceof FrameLayout.LayoutParams) {
                    FrameLayout.LayoutParams qlp = (FrameLayout.LayoutParams) raw;
                    int bottom = gap + insetBottom + dp(70) + dp(12);
                    if (qlp.bottomMargin != bottom) {
                        qlp.bottomMargin = bottom;
                        quickStartOverlay.setLayoutParams(qlp);
                    }
                }
            }
        }
    }

    /** Caps content to a comfortable column and widens it on landscape screens. */
    private void updateLayoutMetrics() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int screenWidth = dm.widthPixels;
        int screenHeight = dm.heightPixels;
        boolean landscape = screenWidth > screenHeight;
        int safeWidth = Math.max(dp(200), screenWidth - insetLeft - insetRight);
        int maxContent = dp(landscape ? 840 : 600);
        int sideMargin = dp(landscape ? 24 : 40);
        int contentWidth = Math.min(maxContent, Math.max(dp(200), safeWidth - sideMargin));
        int topWidth = Math.min(safeWidth, contentWidth + dp(landscape ? 0 : 20));
        if (topBar != null) {
            ViewGroup.LayoutParams raw = topBar.getLayoutParams();
            if (raw instanceof FrameLayout.LayoutParams) {
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) raw;
                if (lp.width != topWidth) {
                    lp.width = topWidth;
                    topBar.setLayoutParams(lp);
                }
            }
        }
        setCenteredWidth(homeWrap, contentWidth);
        setCenteredWidth(settingsWrap, contentWidth);
        setCenteredWidth(recordingsWrap, contentWidth);
        if (navBar != null) {
            int navWidth = Math.min(dp(landscape ? 420 : 360), Math.max(dp(220), safeWidth - dp(24)));
            ViewGroup.LayoutParams raw = navBar.getLayoutParams();
            if (raw instanceof FrameLayout.LayoutParams) {
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) raw;
                if (lp.width != navWidth) {
                    lp.width = navWidth;
                    navBar.setLayoutParams(lp);
                }
            }
            if (navShadow != null) {
                ViewGroup.LayoutParams sraw = navShadow.getLayoutParams();
                if (sraw instanceof FrameLayout.LayoutParams) {
                    FrameLayout.LayoutParams slp = (FrameLayout.LayoutParams) sraw;
                    int sw = navWidth + dp(32);
                    int sh = dp(70) + dp(32);
                    if (slp.width != sw || slp.height != sh) {
                        slp.width = sw;
                        slp.height = sh;
                        navShadow.setLayoutParams(slp);
                    }
                }
            }
        }
    }

    private void setCenteredWidth(View wrapper, int width) {
        if (wrapper == null) return;
        ViewGroup.LayoutParams raw = wrapper.getLayoutParams();
        if (!(raw instanceof FrameLayout.LayoutParams)) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) raw;
        if (lp.width != width) {
            lp.width = width;
            wrapper.setLayoutParams(lp);
        }
    }

    /** Adds a centered, width-capped list to one of the three scroll screens. */
    private LinearLayout addScrollList(ScrollView scroll, int slot) {
        FrameLayout wrap = new FrameLayout(this);
        wrap.setClipChildren(false);
        wrap.setClipToPadding(false);
        ScrollView.LayoutParams wrapParams = new ScrollView.LayoutParams(dp(360), WRAP);
        wrapParams.gravity = Gravity.CENTER_HORIZONTAL;
        scroll.addView(wrap, wrapParams);
        if (slot == 0) homeWrap = wrap;
        else if (slot == 1) settingsWrap = wrap;
        else recordingsWrap = wrap;

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setClipChildren(false);
        list.setClipToPadding(false);
        wrap.addView(list, new FrameLayout.LayoutParams(MATCH, WRAP));
        updateLayoutMetrics();
        return list;
    }

    private void buildHome() {
        LinearLayout list = addScrollList(homeScroll, 0);
        homeList = list;

        // Current setup card: eyebrow + "Đổi", the resolution/fps in large
        // type, codec/bitrate below, then free space and how long it records.
        LinearLayout configCard = new LinearLayout(this);
        configCard.setOrientation(LinearLayout.VERTICAL);
        configCard.setBackground(round(CARD, 16, BORDER));
        configCard.setPadding(dp(18), dp(16), dp(18), dp(16));
        configCard.setElevation(0);
        list.addView(configCard, lp(MATCH, WRAP, 0, 8, 0, 0));

        LinearLayout eyebrowRow = new LinearLayout(this);
        eyebrowRow.setOrientation(LinearLayout.HORIZONTAL);
        eyebrowRow.setGravity(Gravity.CENTER_VERTICAL);
        configCard.addView(eyebrowRow, lp(MATCH, WRAP, 0, 0, 0, 0));

        TextView eyebrow = label(getString(R.string.home_config_eyebrow), 11, FAINT, false);
        eyebrow.setLetterSpacing(0.06f);
        eyebrow.setSingleLine(true);
        eyebrowRow.addView(eyebrow, new LinearLayout.LayoutParams(0, WRAP, 1f));

        LinearLayout change = new LinearLayout(this);
        change.setOrientation(LinearLayout.HORIZONTAL);
        change.setGravity(Gravity.CENTER_VERTICAL);
        change.setClickable(true);
        change.setFocusable(true);
        change.setPadding(dp(4), dp(2), 0, dp(2));
        change.setOnClickListener(v -> openQualitySettings());
        pressEffect(change);
        change.addView(label(getString(R.string.home_change), 13, TEXT, true),
                new LinearLayout.LayoutParams(WRAP, WRAP));
        ImageView changeArrow = new ImageView(this);
        changeArrow.setImageResource(R.drawable.ic_chevron);
        changeArrow.setColorFilter(MUTED);
        LinearLayout.LayoutParams arrowParams = new LinearLayout.LayoutParams(dp(14), dp(14));
        arrowParams.setMargins(dp(2), 0, 0, 0);
        change.addView(changeArrow, arrowParams);
        eyebrowRow.addView(change, new LinearLayout.LayoutParams(WRAP, WRAP));

        homeConfigTitle = label("", 24, TEXT, true);
        homeConfigTitle.setSingleLine(true);
        homeConfigTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        configCard.addView(homeConfigTitle, lp(MATCH, WRAP, 0, 12, 0, 0));

        homeConfigSub = label("", 14, MUTED, false);
        homeConfigSub.setSingleLine(true);
        configCard.addView(homeConfigSub, lp(MATCH, WRAP, 0, 6, 0, 0));

        View hairline = new View(this);
        hairline.setBackgroundColor(BORDER);
        configCard.addView(hairline, lp(MATCH, 1, 0, 14, 0, 0));

        LinearLayout storageRow = new LinearLayout(this);
        storageRow.setOrientation(LinearLayout.HORIZONTAL);
        storageRow.setGravity(Gravity.CENTER_VERTICAL);
        configCard.addView(storageRow, lp(MATCH, WRAP, 0, 12, 0, 0));

        ImageView storageIcon = new ImageView(this);
        storageIcon.setImageResource(R.drawable.ic_storage);
        storageIcon.setColorFilter(MUTED);
        LinearLayout.LayoutParams storageIconParams =
                new LinearLayout.LayoutParams(dp(18), dp(18));
        storageIconParams.setMargins(0, 0, dp(8), 0);
        storageRow.addView(storageIcon, storageIconParams);

        homeStorageText = label("", 13, MUTED, false);
        homeStorageText.setSingleLine(true);
        homeStorageText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        storageRow.addView(homeStorageText, new LinearLayout.LayoutParams(0, WRAP, 1f));

        // Three one-tap presets for common recording situations.
        LinearLayout presets = new LinearLayout(this);
        presets.setOrientation(LinearLayout.HORIZONTAL);
        presets.setGravity(Gravity.CENTER_VERTICAL);
        list.addView(presets, lp(MATCH, WRAP, 0, 14, 0, 0));

        int[] presetLabels = {
                R.string.preset_light, R.string.preset_balanced, R.string.preset_game
        };
        homePresetChips.clear();
        for (int i = 0; i < presetLabels.length; i++) {
            final int which = i;
            TextView chip = label(getString(presetLabels[i]), 13, TEXT, false);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(17), 0, dp(17), 0);
            chip.setClickable(true);
            chip.setFocusable(true);
            chip.setOnClickListener(v -> applyPreset(which));
            LinearLayout.LayoutParams chipParams =
                    new LinearLayout.LayoutParams(WRAP, dp(38));
            if (i < presetLabels.length - 1) chipParams.setMargins(0, 0, dp(8), 0);
            presets.addView(chip, chipParams);
            homePresetChips.add(chip);
        }

        // Open space pushes the quick controls and record button towards the
        // bottom, like a one-handed camera screen.
        View spacer = new View(this);
        list.addView(spacer, new LinearLayout.LayoutParams(MATCH,
                dp(isLandscapeNow() ? 24 : 225)));

        // Quick controls: audio, speed, orientation, countdown.
        LinearLayout quickGrid = new LinearLayout(this);
        quickGrid.setOrientation(LinearLayout.VERTICAL);
        list.addView(quickGrid, lp(MATCH, WRAP, 0, 0, 0, 0));

        LinearLayout quickRow1 = new LinearLayout(this);
        quickRow1.setOrientation(LinearLayout.HORIZONTAL);
        quickGrid.addView(quickRow1, lp(MATCH, WRAP, 0, 0, 0, 0));
        homeAudioValue = addQuickCard(quickRow1, R.drawable.ic_speaker,
                R.string.home_audio, this::chooseAudioSource, true);
        homeSpeedValue = addQuickCard(quickRow1, R.drawable.ic_bolt,
                R.string.home_speed, this::chooseFps, false);

        LinearLayout quickRow2 = new LinearLayout(this);
        quickRow2.setOrientation(LinearLayout.HORIZONTAL);
        quickGrid.addView(quickRow2, lp(MATCH, WRAP, 0, 10, 0, 0));
        homeOrientationValue = addQuickCard(quickRow2, R.drawable.ic_rotate_device,
                R.string.home_orientation, this::chooseOrientation, true);
        homeCountdownValue = addQuickCard(quickRow2, R.drawable.ic_timer,
                R.string.home_countdown, this::chooseCountdown, false);

        // Icon and label sit together in the middle: a Button would push the
        // icon to its edge, far from the text.
        mainButton = new LinearLayout(this);
        mainButton.setOrientation(LinearLayout.HORIZONTAL);
        mainButton.setGravity(Gravity.CENTER);
        mainButton.setClickable(true);
        mainButton.setFocusable(true);
        mainButton.setElevation(dp(3));

        mainIcon = new ImageView(this);
        mainButton.addView(mainIcon, new LinearLayout.LayoutParams(dp(22), dp(22)));

        mainLabel = label("", 16, PRIMARY_FG, true);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        labelParams.setMargins(dp(10), 0, 0, 0);
        mainButton.addView(mainLabel, labelParams);

        setMainButton(false);
        mainButton.setOnClickListener(v -> onMainButton());
        mainButtonPressEffect(mainButton);

        // Effects (burst rings and a light sheen) sit over the button inside a
        // small host so they can spread past its bounds without moving it.
        mainButtonHost = new FrameLayout(this);
        mainButtonHost.setClipChildren(false);
        mainButtonHost.setClipToPadding(false);
        mainButtonHost.addView(mainButton,
                new FrameLayout.LayoutParams(MATCH, MATCH, Gravity.CENTER));

        recordBurstRing = new View(this);
        recordBurstRing.setAlpha(0f);
        recordBurstRing.setVisibility(View.INVISIBLE);
        mainButtonHost.addView(recordBurstRing,
                new FrameLayout.LayoutParams(MATCH, MATCH, Gravity.CENTER));

        recordBurstRing2 = new View(this);
        recordBurstRing2.setAlpha(0f);
        recordBurstRing2.setVisibility(View.INVISIBLE);
        mainButtonHost.addView(recordBurstRing2,
                new FrameLayout.LayoutParams(MATCH, MATCH, Gravity.CENTER));

        recordSheen = new View(this);
        GradientDrawable sheen = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x00FFFFFF, 0x59FFFFFF, 0x00FFFFFF});
        sheen.setCornerRadius(dp(16));
        recordSheen.setBackground(sheen);
        recordSheen.setAlpha(0f);
        recordSheen.setVisibility(View.INVISIBLE);
        mainButtonHost.addView(recordSheen,
                new FrameLayout.LayoutParams(dp(90), MATCH, Gravity.CENTER_VERTICAL));

        list.addView(mainButtonHost, lp(MATCH, dp(56), 0, 16, 0, 0));

        // A newer release is offered here, where the app opens: one tap and
        // the update is on its way.
        updateBanner = new LinearLayout(this);
        updateBanner.setOrientation(LinearLayout.HORIZONTAL);
        updateBanner.setGravity(Gravity.CENTER_VERTICAL);
        updateBanner.setBackground(round(CARD, 12, BORDER));
        updateBanner.setPadding(dp(14), dp(12), dp(14), dp(12));
        updateBanner.setClickable(true);
        updateBanner.setFocusable(true);
        updateBanner.setVisibility(View.GONE);
        updateBanner.setElevation(0);

        ImageView updateIcon = new ImageView(this);
        updateIcon.setImageResource(R.drawable.ic_update);
        updateIcon.setColorFilter(MUTED);
        updateBanner.addView(updateIcon, new LinearLayout.LayoutParams(dp(18), dp(18)));

        updateBannerText = label("", 13, TEXT, false);
        updateBannerText.setMaxLines(1);
        updateBannerText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams bannerTextParams =
                new LinearLayout.LayoutParams(0, WRAP, 1f);
        bannerTextParams.setMargins(dp(10), 0, dp(8), 0);
        updateBanner.addView(updateBannerText, bannerTextParams);

        ImageView bannerChevron = new ImageView(this);
        bannerChevron.setImageResource(R.drawable.ic_chevron);
        bannerChevron.setColorFilter(FAINT);
        updateBanner.addView(bannerChevron, new LinearLayout.LayoutParams(dp(16), dp(16)));
        updateBanner.setOnClickListener(v -> showUpdateCard());
        pressEffect(updateBanner);
        list.addView(updateBanner, lp(MATCH, WRAP, 0, 10, 0, 0));

        updateHomeUi();
        // The home screen is on show at start: let its parts rise in.
        revealChildren(list, 55);
    }

    /** One white quick-control card with an icon, small label and bold value. */
    private TextView addQuickCard(LinearLayout row, int iconRes, int titleRes,
                                  Runnable onClick, boolean left) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(round(CARD, 16, BORDER));
        card.setPadding(dp(13), dp(13), dp(10), dp(13));
        card.setClickable(true);
        card.setFocusable(true);
        card.setElevation(0);
        card.setOnClickListener(v -> onClick.run());
        pressEffect(card);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(MUTED);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(22), dp(22));
        iconParams.setMargins(0, 0, dp(10), 0);
        card.addView(icon, iconParams);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        card.addView(texts, new LinearLayout.LayoutParams(0, WRAP, 1f));
        TextView title = label(getString(titleRes), 11, FAINT, false);
        title.setSingleLine(true);
        texts.addView(title, new LinearLayout.LayoutParams(MATCH, WRAP));
        TextView value = label("", 15, TEXT, true);
        value.setSingleLine(true);
        value.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(value, lp(MATCH, WRAP, 0, 3, 0, 0));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(78), 1f);
        if (left) params.setMargins(0, 0, dp(5), 0);
        else params.setMargins(dp(5), 0, 0, 0);
        row.addView(card, params);
        return value;
    }

    /** Opens Settings on its capture/quality tab. */
    private void openQualitySettings() {
        showScreen(1);
        if (settingsList != null) selectSettingsTab(1);
    }

    /** Applies one of the three one-tap recording presets. */
    private void applyPreset(int which) {
        if (blockWhileRecording()) return;
        android.content.SharedPreferences.Editor edit = prefs.edit();
        edit.putBoolean("regionOn", false).putString("aspectRatio", "original");
        if (which == 0) {
            perfMode = false;
            resWidth = 720;
            videoFps = 30;
            bitrateMbps = 15;
            codec = "avc";
        } else if (which == 2) {
            perfMode = false;
            resWidth = 0;
            videoFps = 120;
            bitrateMbps = 50;
            codec = "avc";
        } else {
            perfMode = true;
            resWidth = 0;
            videoFps = 60;
            bitrateMbps = 32;
            codec = "avc";
        }
        edit.putBoolean("perfMode", perfMode)
                .putInt("resWidth", resWidth)
                .putInt("fps", videoFps)
                .putInt("bitrateMbps", bitrateMbps)
                .putString("codec", codec)
                .apply();
        updateQualityValues();
    }

    private int activePreset() {
        if (perfMode) return 1;
        if (videoFps >= 120 && resWidth == 0 && !prefs.getBoolean("regionOn", false)) return 2;
        if (videoFps <= 30 && resWidth > 0 && resWidth <= 720) return 0;
        return -1;
    }

    /** Refreshes every part of the Record page from the current preferences. */
    private void updateHomeUi() {
        if (homeConfigTitle != null) {
            String size = !force16x9() && !perfMode && prefs.getBoolean("regionOn", false)
                    ? regionSize()[0] + " × " + regionSize()[1]
                    : dims(shownResWidth());
            homeConfigTitle.setText(size + " · " + effectiveFps() + " fps");
        }
        if (homeConfigSub != null) {
            int effectiveBitrate = perfMode
                    ? Math.min(bitrateMbps, ScreenRecorder.GAMING_MAX_BITRATE_MBPS)
                    : bitrateMbps;
            homeConfigSub.setText((hevc() ? "H.265" : "H.264") + " · "
                    + getString(R.string.value_mbps, effectiveBitrate));
        }
        updateHomeStorage();
        if (homeAudioValue != null) {
            int res;
            if (audioSource == ScreenRecorder.AUDIO_MIC) res = R.string.home_audio_mic;
            else if (audioSource == ScreenRecorder.AUDIO_INTERNAL) res = R.string.home_audio_internal;
            else if (audioSource == ScreenRecorder.AUDIO_INTERNAL_MIC) res = R.string.home_audio_internal_mic;
            else res = R.string.home_audio_none;
            homeAudioValue.setText(res);
        }
        if (homeSpeedValue != null) {
            homeSpeedValue.setText(getString(R.string.value_fps, effectiveFps()));
        }
        if (homeOrientationValue != null) {
            int res = "portrait".equals(orientation) ? R.string.orientation_portrait
                    : "landscape".equals(orientation) ? R.string.orientation_landscape
                    : R.string.orientation_auto;
            homeOrientationValue.setText(res);
        }
        if (homeCountdownValue != null) {
            homeCountdownValue.setText(countdownSec <= 0
                    ? getString(R.string.value_countdown_off)
                    : getString(R.string.value_countdown_sec, countdownSec));
        }
        int active = activePreset();
        for (int i = 0; i < homePresetChips.size(); i++) {
            TextView chip = homePresetChips.get(i);
            boolean on = i == active;
            chip.setTextColor(on ? PRIMARY_FG : TEXT);
            chip.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            chip.setBackground(on ? round(PRIMARY, 19, 0)
                    : round(CARD, 19, BORDER));
        }
    }

    private void updateHomeStorage() {
        if (homeStorageText == null) return;
        try {
            android.os.StatFs stat = new android.os.StatFs(
                    android.os.Environment.getExternalStorageDirectory().getAbsolutePath());
            long free = stat.getAvailableBytes();
            double gb = free / (1024.0 * 1024.0 * 1024.0);
            int effectiveBitrate = perfMode
                    ? Math.min(bitrateMbps, ScreenRecorder.GAMING_MAX_BITRATE_MBPS)
                    : Math.max(1, bitrateMbps);
            double bytesPerSecond = effectiveBitrate * 1_000_000.0 / 8.0;
            long hours = Math.max(1, Math.round(free / bytesPerSecond / 3600.0));
            String gbText = String.format(Locale.getDefault(), "%.1f", gb);
            homeStorageText.setText(getString(R.string.home_storage_left, gbText, hours));
        } catch (Exception e) {
            homeStorageText.setText("");
        }
    }

    private void buildSettings() {
        LinearLayout list = addScrollList(settingsScroll, 1);
        settingsList = list;

        // One part of the settings at a time: these pill tabs pick it, so the
        // list stays short and a value is found without scrolling far. They
        // sit in one row that scrolls sideways when the labels need the room.
        settingsTabScroll = new HorizontalScrollView(this);
        settingsTabScroll.setHorizontalScrollBarEnabled(false);
        settingsTabScroll.setClipToPadding(false);
        settingsTabScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list.addView(settingsTabScroll, lp(MATCH, WRAP, 0, 8, 0, 0));

        settingsTabRow = new LinearLayout(this);
        settingsTabRow.setOrientation(LinearLayout.HORIZONTAL);
        settingsTabRow.setGravity(Gravity.CENTER_VERTICAL);
        settingsTabScroll.addView(settingsTabRow,
                new FrameLayout.LayoutParams(WRAP, WRAP));

        settingsTabs.clear();
        settingsSections.clear();
        settingsEntries.clear();

        // General comes first: the everyday parts, so they are one tap away.
        // Its rows are grouped like the mock-up: interface, storage, system.
        LinearLayout generalCard = settingsSection(list, R.string.tab_general,
                R.string.group_interface);
        languageValueView = addRow(generalCard, R.drawable.ic_language, R.string.row_language,
                "", true, this::chooseLanguage);
        divider(generalCard);
        themeValueView = addRow(generalCard, R.drawable.ic_theme, R.string.row_theme,
                "", true, this::chooseTheme);
        divider(generalCard);
        uiScaleValueView = addRow(generalCard, R.drawable.ic_rect, R.string.row_ui_scale,
                "", true, this::chooseUiScale);
        addHint(generalCard, R.string.hint_ui_scale);

        LinearLayout storageCard = settingsGroup(R.string.group_storage);
        storageValueView = addRow(storageCard, R.drawable.ic_folder, R.string.row_storage,
                saveFolder(), true, this::chooseSaveFolder);
        divider(storageCard);
        orientationValueView = addRow(storageCard, R.drawable.ic_rotate_device,
                R.string.row_orientation, "", true, this::chooseOrientation);
        addHint(storageCard, R.string.hint_orientation);
        divider(storageCard);
        screenOffValueView = addRow(storageCard, R.drawable.ic_power, R.string.row_screen_off,
                "", true, this::chooseScreenOff);
        addHint(storageCard, R.string.hint_screen_off);

        // Permissions live in a card of their own, folded away until tapped so
        // the everyday settings stay short.
        permissionsCard = settingsGroup(R.string.group_system);
        LinearLayout permissionHeader = new LinearLayout(this);
        permissionHeader.setOrientation(LinearLayout.HORIZONTAL);
        permissionHeader.setGravity(Gravity.CENTER_VERTICAL);
        permissionHeader.setPadding(0, dp(14), 0, dp(14));
        permissionHeader.setClickable(true);
        permissionHeader.setFocusable(true);
        permissionsIcon = new ImageView(this);
        permissionsIcon.setImageResource(R.drawable.ic_check);
        permissionsIcon.setColorFilter(MUTED);
        LinearLayout.LayoutParams permissionIconParams =
                new LinearLayout.LayoutParams(dp(18), dp(18));
        permissionIconParams.setMargins(0, 0, dp(12), 0);
        permissionHeader.addView(permissionsIcon, permissionIconParams);
        TextView permissionTitle = label(getString(R.string.section_permissions), 14, TEXT, true);
        permissionHeader.addView(permissionTitle, new LinearLayout.LayoutParams(0, WRAP, 1f));
        permissionsBadge = label("", 11, MUTED, false);
        permissionsBadge.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        badgeParams.setMargins(0, 0, dp(8), 0);
        permissionHeader.addView(permissionsBadge, badgeParams);
        permissionsArrow = new ImageView(this);
        permissionsArrow.setImageResource(R.drawable.ic_collapse);
        permissionsArrow.setColorFilter(FAINT);
        permissionHeader.addView(permissionsArrow,
                new LinearLayout.LayoutParams(dp(18), dp(18)));
        permissionHeader.setOnClickListener(v -> togglePermissions());
        permissionsCard.addView(permissionHeader, lp(MATCH, WRAP, 0, 0, 0, 0));

        permissionsBody = new LinearLayout(this);
        permissionsBody.setOrientation(LinearLayout.VERTICAL);
        permissionsBody.setVisibility(View.GONE);
        permissionsCard.addView(permissionsBody, lp(MATCH, WRAP, 0, 0, 0, 0));

        batteryValueView = addPermissionRow(permissionsBody, R.drawable.ic_battery,
                R.string.row_battery, this::requestBatteryExemption);
        divider(permissionsBody);
        tileValueView = addPermissionRow(permissionsBody, R.drawable.ic_tile,
                R.string.row_tile, this::requestTile);
        divider(permissionsBody);
        micPermissionValueView = addPermissionRow(permissionsBody, R.drawable.ic_mic,
                R.string.row_mic_permission, this::requestMicPermissionRow);
        divider(permissionsBody);
        notificationsPermissionValueView = addPermissionRow(permissionsBody, R.drawable.ic_info,
                R.string.row_notification_permission, this::requestNotificationPermissionRow);
        divider(permissionsBody);
        overlayPermissionValueView = addPermissionRow(permissionsBody, R.drawable.ic_pen,
                R.string.row_overlay_permission, this::requestOverlayPermissionFromRow);

        // Capture: frame shape first, then encoding/performance, then the
        // countdown that runs right before recording starts.
        LinearLayout qualityCard = settingsSection(list, R.string.tab_capture,
                R.string.group_frame);
        final LinearLayout captureHost = settingsGroupHost;
        resolutionValueView = addRow(qualityCard, R.drawable.ic_frame, R.string.row_resolution,
                "", true, this::chooseResolution);
        divider(qualityCard);
        aspectRatioValueView = addRow(qualityCard, R.drawable.ic_crop, R.string.row_aspect_ratio,
                "", true, this::chooseAspectRatio);
        addHint(qualityCard, R.string.hint_aspect_ratio);
        divider(qualityCard);
        regionValueView = addRow(qualityCard, R.drawable.ic_focus, R.string.row_region,
                "", true, this::chooseRegion);

        LinearLayout encodeCard = settingsGroup(R.string.group_encode);
        fpsValueView = addRow(encodeCard, R.drawable.ic_speed, R.string.row_fps,
                "", true, this::chooseFps);
        divider(encodeCard);
        bitrateValueView = addBitrateRow(encodeCard, R.drawable.ic_clapper,
                R.string.row_quality, this::chooseBitrate);
        divider(encodeCard);
        codecValueView = addRow(encodeCard, R.drawable.ic_chip, R.string.row_codec,
                "", true, this::chooseCodec);
        divider(encodeCard);
        performanceSwitch = addSwitchRow(encodeCard, R.drawable.ic_gamepad,
                R.string.row_performance, perfMode, this::onPerformanceSwitch);

        // Background-app cleaner lives directly under Game performance; when
        // the main switch is off the whole indented group folds away.
        cleanSubGroup = new LinearLayout(this);
        cleanSubGroup.setOrientation(LinearLayout.VERTICAL);
        cleanSubGroup.setPadding(dp(12), 0, 0, 0);
        encodeCard.addView(cleanSubGroup, lp(MATCH, WRAP, 0, 0, 0, 0));
        divider(cleanSubGroup);
        cleanBgSwitch = addSwitchRow(cleanSubGroup, R.drawable.ic_trash,
                R.string.row_clean_bg, GameCleaner.isCleanEnabled(this),
                this::onCleanBgSwitch);
        divider(cleanSubGroup);
        cleanModeValueView = addRow(cleanSubGroup, R.drawable.ic_power,
                R.string.row_clean_mode, "", true, this::chooseCleanMode);
        divider(cleanSubGroup);
        cleanAppsValueView = addRow(cleanSubGroup, R.drawable.ic_folder,
                R.string.row_clean_apps, "", true, this::openCleanAppPicker);
        divider(cleanSubGroup);
        autoDndSwitch = addSwitchRow(cleanSubGroup, R.drawable.ic_eye_off,
                R.string.row_auto_dnd, GameCleaner.isAutoDnd(this),
                this::onAutoDndSwitch);
        LinearLayout perfWarning = createCleanWarningCard();
        cleanSubGroup.addView(perfWarning, lp(MATCH, WRAP, 0, 10, 0, 12));
        cleanSubGroup.setVisibility(perfMode ? View.VISIBLE : View.GONE);
        addHint(encodeCard, R.string.hint_performance);

        LinearLayout beforeCard = settingsGroup(R.string.group_before);
        countdownValueView = addRow(beforeCard, R.drawable.ic_timer,
                R.string.row_countdown, "", true, this::chooseCountdown);
        addHint(beforeCard, R.string.hint_countdown);

        // Startup recovery warning sits at the very top of the Ghi hình tab.
        if (captureHost != null) {
            LinearLayout captureWarning = createCleanWarningCard();
            captureHost.addView(captureWarning, 0, lp(MATCH, WRAP, 0, 10, 0, 2));
        }

        LinearLayout audioCard = settingsSection(list, R.string.tab_audio,
                R.string.group_audio);
        audioValueView = addRow(audioCard, R.drawable.ic_mic, R.string.row_audio,
                "", true, this::chooseAudioSource);
        divider(audioCard);
        sampleRateValueView = addRow(audioCard, R.drawable.ic_wave, R.string.row_sample_rate,
                "", true, this::chooseSampleRate);
        addHint(audioCard, R.string.hint_sample_rate);

        // Drawing has a tab of its own: everything that puts something on the
        // screen belongs together, apart from the recording settings.
        LinearLayout drawCard = settingsSection(list, R.string.tab_draw,
                R.string.group_drawing);
        drawSwitch = addSwitchRow(drawCard, R.drawable.ic_pen, R.string.row_draw,
                drawOverlay, this::onDrawSwitch);
        divider(drawCard);
        drawNeedHint = label(getString(R.string.value_draw_need), 12, FAINT, false);
        drawNeedHint.setPadding(0, dp(10), 0, 0);
        drawNeedHint.setVisibility(View.GONE);
        drawCard.addView(drawNeedHint, lp(MATCH, WRAP, 0, 0, 0, 0));
        divider(drawCard);
        drawSizeValueView = addRow(drawCard, R.drawable.ic_focus, R.string.row_draw_size,
                "", true, this::chooseDrawSize);
        divider(drawCard);
        drawModeValueView = addRow(drawCard, R.drawable.ic_eye_off, R.string.row_draw_mode,
                "", true, this::chooseDrawMode);
        addHint(drawCard, R.string.hint_draw_mode);
        divider(drawCard);
        markerSwitch = addSwitchRow(drawCard, R.drawable.ic_flag,
                R.string.row_marker_button, markerButton, this::onMarkerSwitch);
        addHint(drawCard, R.string.hint_marker_button);

        // Everything that goes through Shizuku lives in one tab as well.
        LinearLayout shizukuCard = settingsSection(list, R.string.tab_shizuku,
                R.string.group_shizuku_service);
        final LinearLayout shizukuHost = settingsGroupHost;
        shizukuValueView = addStatusRow(shizukuCard, R.drawable.ic_terminal,
                R.string.row_shizuku, this::openShizukuStatus);
        if (shizukuHost != null) {
            LinearLayout shizukuWarning = createCleanWarningCard();
            shizukuHost.addView(shizukuWarning, 0, lp(MATCH, WRAP, 0, 10, 0, 2));
        }
        // Super Island is a Xiaomi feature, so the rows only exist there.
        if (Island.isXiaomi()) {
            LinearLayout islandCard = settingsGroup(R.string.group_island);
            islandSwitch = addSwitchRow(islandCard, R.drawable.ic_sparkle,
                    R.string.row_island, Island.enabled(this), this::onIslandSwitch);
            divider(islandCard);
            islandModeValueView = addRow(islandCard, R.drawable.ic_eye,
                    R.string.row_island_mode, "", true, this::chooseIslandMode);
            divider(islandCard);
            addRow(islandCard, R.drawable.ic_play, R.string.row_island_test,
                    getString(R.string.row_island_test_value), true, this::onIslandTest);
            addHint(islandCard, R.string.hint_island_beta);
        }

        // Beta features live together on their own tab, each behind a switch.
        LinearLayout betaCard = settingsSection(list, R.string.tab_beta,
                R.string.section_beta);
        standardFrameSwitch = addSwitchRow(betaCard, R.drawable.ic_sparkle,
                R.string.row_standard_frame, standardFrameBeta,
                this::onStandardFrameSwitch);
        addHint(betaCard, R.string.hint_standard_frame);

        LinearLayout aboutCard = settingsSection(list, R.string.tab_about,
                R.string.section_about);
        addRow(aboutCard, R.drawable.ic_info, R.string.row_version, versionName(), false, null);
        divider(aboutCard);
        // Settings is built on first opening, possibly after the check has
        // finished: the row takes the state that is already known.
        updateValueView = addRow(aboutCard, R.drawable.ic_update, R.string.row_updates,
                updateState == null ? "" : updateState, true, this::onUpdatesRow);
        addHint(aboutCard, R.string.hint_updates);
        divider(aboutCard);
        addRow(aboutCard, R.drawable.ic_link, R.string.row_github,
                getString(R.string.github_link), true, this::openGitHub);
        divider(aboutCard);
        addRow(aboutCard, R.drawable.ic_info, R.string.row_credit,
                getString(R.string.value_credit), false, null);

        refreshCleanupUi();
        selectSettingsTab(0);
    }

    /**
     * One settings part: its pill in the scrollable tab row, and the group
     * container that holds its heading + card pairs. Only the picked part is
     * visible, so nothing has to be scrolled past.
     */
    private LinearLayout settingsSection(LinearLayout list, int titleRes, int firstGroupRes) {
        final int index = settingsTabs.size();
        settingsCurrentTab = index;

        TextView tab = label(getString(titleRes), 12.5f, MUTED, true);
        tab.setGravity(Gravity.CENTER);
        tab.setPadding(dp(11), 0, dp(11), 0);
        tab.setMinHeight(dp(38));
        tab.setSingleLine(true);
        tab.setClickable(true);
        tab.setFocusable(true);
        tab.setSelected(false);
        tab.setBackground(round(CARD, 19, BORDER));
        tab.setOnClickListener(v -> selectSettingsTab(index));
        pressEffect(tab);
        // Shizuku wears a green dot, so the service is found at a glance.
        if (titleRes == R.string.tab_shizuku) {
            GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            dot.setColor(statusReadyColor());
            dot.setBounds(0, 0, dp(8), dp(8));
            tab.setCompoundDrawables(dot, null, null, null);
            tab.setCompoundDrawablePadding(dp(6));
        }
        settingsTabs.add(tab);
        LinearLayout.LayoutParams tabParams =
                new LinearLayout.LayoutParams(WRAP, dp(38));
        if (index > 0) tabParams.setMargins(dp(6), 0, 0, 0);
        settingsTabRow.addView(tab, tabParams);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        list.addView(container, lp(MATCH, WRAP, 0, 4, 0, 0));
        settingsSections.add(container);
        settingsGroupHost = container;
        return settingsGroup(firstGroupRes);
    }

    /**
     * A group inside the current tab: an uppercase heading and its white card,
     * the way the mock-up stacks GIAO DIỆN, LƯU TRỮ and HỆ THỐNG.
     */
    private LinearLayout settingsGroup(int titleRes) {
        LinearLayout container = settingsGroupHost;
        if (container == null) return card();
        boolean first = container.getChildCount() == 0;
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        container.addView(wrapper, new LinearLayout.LayoutParams(MATCH, WRAP));
        settingsGroupWrap = wrapper;

        TextView heading = label(getString(titleRes), 11, FAINT, false);
        heading.setLetterSpacing(0.08f);
        heading.setSingleLine(true);
        heading.setPadding(dp(4), dp(first ? 14 : 20), dp(4), dp(8));
        wrapper.addView(heading, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout section = card();
        wrapper.addView(section, new LinearLayout.LayoutParams(MATCH, WRAP));
        return section;
    }

    /** Remembers a row so the settings search can jump straight to it. */
    private void registerSettingsEntry(int nameRes, View row) {
        if (settingsEntries == null || settingsGroupHost == null) return;
        settingsEntries.add(new SettingsEntry(getString(nameRes), settingsCurrentTab, row));
    }

    /** A setting's name, tab and row, as the search dialog lists them. */
    private static final class SettingsEntry {
        final String title;
        final int tab;
        final View row;

        SettingsEntry(String title, int tab, View row) {
            this.title = title;
            this.tab = tab;
            this.row = row;
        }
    }

    private void selectSettingsTab(int index) {
        if (index < 0 || index >= settingsSections.size()) return;
        boolean animate = settingsRevealed;
        for (int i = 0; i < settingsSections.size(); i++) {
            boolean on = i == index;
            View section = settingsSections.get(i);
            boolean wasVisible = section.getVisibility() == View.VISIBLE;
            section.setVisibility(on ? View.VISIBLE : View.GONE);
            if (on && !wasVisible && animate) {
                section.setAlpha(0f);
                section.setTranslationY(dp(8));
                section.animate().alpha(1f).translationY(0f)
                        .setDuration(190)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator())
                        .withEndAction(() -> {
                            section.setAlpha(1f);
                            section.setTranslationY(0f);
                        }).start();
            } else if (on) {
                section.setAlpha(1f);
                section.setTranslationY(0f);
            }
            if (i < settingsTabs.size()) {
                TextView tab = settingsTabs.get(i);
                boolean changed = tab.isSelected() != on;
                tab.setSelected(on);
                tab.setBackground(on ? round(PRIMARY, 19, 0)
                        : round(CARD, 19, BORDER));
                tab.setTextColor(on ? PRIMARY_FG : MUTED);
                tab.setAlpha(1f);
                if (on && animate && changed) {
                    tab.animate().cancel();
                    tab.setScaleX(0.94f);
                    tab.setScaleY(0.94f);
                    tab.animate().scaleX(1f).scaleY(1f)
                            .setDuration(180)
                            .setInterpolator(new android.view.animation.OvershootInterpolator(1.5f))
                            .start();
                } else if (!on) {
                    tab.animate().cancel();
                    tab.setScaleX(1f);
                    tab.setScaleY(1f);
                }
            }
        }
        // The tab row is split down the middle: tapping a pill on the left
        // half scrolls the row all the way to the start, and tapping one on
        // the right half scrolls it all the way to the end.
        if (index < settingsTabs.size() && settingsTabScroll != null) {
            final TextView tab = settingsTabs.get(index);
            settingsTabScroll.post(() -> {
                if (settingsTabRow == null) return;
                int viewport = settingsTabScroll.getWidth()
                        - settingsTabScroll.getPaddingLeft()
                        - settingsTabScroll.getPaddingRight();
                int rowWidth = settingsTabRow.getWidth();
                int max = Math.max(0, rowWidth - viewport);
                int scrollX = settingsTabScroll.getScrollX();
                int tabCenter = (tab.getLeft() + tab.getRight()) / 2 - scrollX;
                int target = tabCenter < viewport / 2 ? 0 : max;
                settingsTabScroll.smoothScrollTo(target, 0);
            });
        }
        if (settingsScroll != null) settingsScroll.scrollTo(0, 0);
    }

    /**
     * Settings search: a field that filters every setting by name. Picking one
     * opens its tab, scrolls its row into view and flashes it once.
     */
    private void showSettingsSearch() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        final EditText field = new EditText(this);
        field.setHint(getString(R.string.settings_search_hint));
        field.setSingleLine(true);
        field.setTextColor(TEXT);
        field.setHintTextColor(FAINT);
        field.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(14));
        field.setBackground(round(NAV_ACTIVE, 12, 0));
        field.setPadding(dp(12), dp(10), dp(12), dp(10));
        content.addView(field, lp(MATCH, WRAP, 0, 0, 0, 0));

        final LinearLayout results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        content.addView(results, lp(MATCH, WRAP, 0, 8, 0, 0));

        final Dialog[] dialogRef = new Dialog[1];
        final Runnable[] render = new Runnable[1];
        render[0] = () -> {
            results.removeAllViews();
            String query = field.getText().toString().trim().toLowerCase(Locale.getDefault());
            int shown = 0;
            for (SettingsEntry entry : settingsEntries) {
                if (!query.isEmpty()
                        && !entry.title.toLowerCase(Locale.getDefault()).contains(query)) {
                    continue;
                }
                results.addView(settingsSearchRow(entry, dialogRef),
                        new LinearLayout.LayoutParams(MATCH, WRAP));
                View line = new View(this);
                line.setBackgroundColor(BORDER);
                results.addView(line, new LinearLayout.LayoutParams(MATCH, 1));
                shown++;
            }
            if (shown == 0) {
                TextView empty = label(getString(R.string.settings_search_empty),
                        13, FAINT, false);
                empty.setPadding(dp(4), dp(12), dp(4), dp(12));
                results.addView(empty, new LinearLayout.LayoutParams(MATCH, WRAP));
            }
        };
        field.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                render[0].run();
            }
            @Override public void afterTextChanged(android.text.Editable s) { }
        });
        render[0].run();

        Dialog dialog = showCustomCard(getString(R.string.settings_search), content,
                getString(R.string.settings_search_close), null, null, null);
        dialogRef[0] = dialog;
        field.requestFocus();
    }

    /** One result line in the settings search: the name and its tab. */
    private View settingsSearchRow(final SettingsEntry entry, final Dialog[] dialogRef) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(12), 0, dp(12));
        row.setClickable(true);
        row.setFocusable(true);

        TextView title = label(entry.title, 14, TEXT, false);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(title, new LinearLayout.LayoutParams(0, WRAP, 1f));

        String tabName = entry.tab >= 0 && entry.tab < settingsTabs.size()
                ? settingsTabs.get(entry.tab).getText().toString() : "";
        TextView tab = label(tabName, 11, FAINT, false);
        tab.setSingleLine(true);
        LinearLayout.LayoutParams tabParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        tabParams.setMargins(dp(10), 0, 0, 0);
        row.addView(tab, tabParams);

        row.setOnClickListener(v -> {
            if (dialogRef[0] != null) dialogRef[0].dismiss();
            openSetting(entry);
        });
        return row;
    }

    /** Opens the tab of a found setting and brings its row into view. */
    private void openSetting(final SettingsEntry entry) {
        selectSettingsTab(entry.tab);
        if (settingsScroll == null || entry.row == null) return;
        settingsScroll.postDelayed(() -> {
            entry.row.requestRectangleOnScreen(new android.graphics.Rect(
                    0, 0, entry.row.getWidth(), entry.row.getHeight()), true);
            entry.row.setAlpha(0.35f);
            entry.row.animate().alpha(1f).setDuration(450).start();
        }, 140);
    }

    /** Expands or folds the separate permissions card with a smooth height slide. */
    private void togglePermissions() {
        if (permissionsBody == null) return;
        permissionsExpanded = !permissionsExpanded;
        final boolean expand = permissionsExpanded;
        if (permissionsAnim != null) {
            permissionsAnim.cancel();
            permissionsAnim = null;
        }
        if (permissionsArrow != null) {
            permissionsArrow.animate().cancel();
            permissionsArrow.animate()
                    .rotation(expand ? 180f : 0f)
                    .setDuration(220)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .start();
        }

        // Measure the full body height without changing its layout yet.
        int cardWidth = permissionsCard.getWidth();
        if (cardWidth <= 0) {
            cardWidth = getResources().getDisplayMetrics().widthPixels - dp(64);
        }
        int innerWidth = Math.max(1, cardWidth - permissionsCard.getPaddingLeft()
                - permissionsCard.getPaddingRight());
        boolean wasVisible = permissionsBody.getVisibility() == View.VISIBLE;
        permissionsBody.setVisibility(View.VISIBLE);
        permissionsBody.measure(
                View.MeasureSpec.makeMeasureSpec(innerWidth, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        final int target = permissionsBody.getMeasuredHeight();
        int start = wasVisible ? permissionsBody.getHeight() : 0;
        if (start > target) start = target;
        if (start <= 0) start = 0;

        ViewGroup.LayoutParams params = permissionsBody.getLayoutParams();
        params.height = start;
        permissionsBody.setLayoutParams(params);

        if ((expand && start == target) || (!expand && start == 0)) {
            params.height = WRAP;
            permissionsBody.setLayoutParams(params);
            permissionsBody.setVisibility(expand ? View.VISIBLE : View.GONE);
            return;
        }

        final ValueAnimator anim = ValueAnimator.ofInt(start, expand ? target : 0);
        anim.setDuration(240L);
        anim.setInterpolator(new android.view.animation.PathInterpolator(
                0.22f, 0.82f, 0.26f, 1f));
        // Move the page by the height the card actually gained or lost once
        // that new height is laid out. Doing it here (instead of before the
        // layout pass) means the scroll range already matches the new card
        // height, so expanding and collapsing both track the animation frame
        // by frame without a clamped or delayed jump at the end.
        final View.OnLayoutChangeListener scrollFollower = new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                if (settingsScroll == null) return;
                int delta = (bottom - top) - (oldBottom - oldTop);
                if (delta != 0) settingsScroll.scrollBy(0, delta);
            }
        };
        permissionsBody.addOnLayoutChangeListener(scrollFollower);
        anim.addUpdateListener(a -> {
            int h = (int) a.getAnimatedValue();
            ViewGroup.LayoutParams lp = permissionsBody.getLayoutParams();
            lp.height = h;
            permissionsBody.setLayoutParams(lp);
        });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (permissionsAnim != animation) return;
                permissionsAnim = null;
                permissionsBody.removeOnLayoutChangeListener(scrollFollower);
                ViewGroup.LayoutParams lp = permissionsBody.getLayoutParams();
                lp.height = WRAP;
                permissionsBody.setLayoutParams(lp);
                permissionsBody.setVisibility(permissionsExpanded ? View.VISIBLE : View.GONE);
            }
            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                if (permissionsAnim == animation) {
                    permissionsAnim = null;
                    permissionsBody.removeOnLayoutChangeListener(scrollFollower);
                }
            }
        });
        permissionsAnim = anim;
        anim.start();
    }

    private void buildRecordings() {
        LinearLayout list = addScrollList(recordingsScroll, 2);
        recordingsPageList = list;

        // Search & filter bar: a rounded search field with the compact sort
        // control on its right, then a scrollable row of pill filters.
        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        list.addView(searchRow, lp(MATCH, WRAP, 0, 12, 0, 0));

        LinearLayout searchBox = new LinearLayout(this);
        searchBox.setOrientation(LinearLayout.HORIZONTAL);
        searchBox.setGravity(Gravity.CENTER_VERTICAL);
        searchBox.setBackground(round(NAV_ACTIVE, 12, 0));
        searchBox.setPadding(dp(12), 0, dp(12), 0);
        searchRow.addView(searchBox, new LinearLayout.LayoutParams(0, dp(44), 1f));

        ImageView searchIcon = new ImageView(this);
        searchIcon.setImageResource(R.drawable.ic_search);
        searchIcon.setColorFilter(FAINT);
        LinearLayout.LayoutParams searchIconParams =
                new LinearLayout.LayoutParams(dp(18), dp(18));
        searchIconParams.setMargins(0, 0, dp(8), 0);
        searchBox.addView(searchIcon, searchIconParams);

        recordingsSearchField = new EditText(this);
        recordingsSearchField.setHint(getString(R.string.recordings_search));
        recordingsSearchField.setText(recSearch);
        recordingsSearchField.setTextColor(TEXT);
        recordingsSearchField.setHintTextColor(FAINT);
        recordingsSearchField.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(14));
        recordingsSearchField.setSingleLine(true);
        recordingsSearchField.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        recordingsSearchField.setBackground(null);
        recordingsSearchField.setPadding(0, 0, 0, 0);
        searchBox.addView(recordingsSearchField, new LinearLayout.LayoutParams(0, MATCH, 1f));
        recordingsSearchField.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) { }
            @Override public void afterTextChanged(android.text.Editable text) {
                String value = text.toString().trim();
                if (value.equals(recSearch)) return;
                recSearch = value;
                recordingsVisible = 20;
                recordingsRedraw = true;
                if (recordingsLoaded) renderRecordings(recordingsCache, true);
            }
        });

        recSortChip = label("", 12, TEXT, true);
        recSortChip.setGravity(Gravity.CENTER);
        recSortChip.setPadding(dp(12), 0, dp(12), 0);
        recSortChip.setBackground(round(CARD, 12, BORDER));
        recSortChip.setClickable(true);
        recSortChip.setFocusable(true);
        recSortChip.setOnClickListener(v -> chooseRecordingSort());
        LinearLayout.LayoutParams sortParams = new LinearLayout.LayoutParams(WRAP, dp(44));
        sortParams.setMargins(dp(8), 0, 0, 0);
        searchRow.addView(recSortChip, sortParams);
        updateRecordingChips();

        HorizontalScrollView filterScroll = new HorizontalScrollView(this);
        filterScroll.setHorizontalScrollBarEnabled(false);
        filterScroll.setClipToPadding(false);
        filterScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout filterRow = new LinearLayout(this);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        filterScroll.addView(filterRow, new FrameLayout.LayoutParams(WRAP, WRAP));
        list.addView(filterScroll, lp(MATCH, WRAP, 0, 10, 0, 0));

        recFilterChips.clear();
        for (int i = 0; i < 6; i++) {
            final int which = i;
            TextView chip = label("", 12, MUTED, false);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(14), 0, dp(14), 0);
            chip.setClickable(true);
            chip.setFocusable(true);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(WRAP, dp(34));
            if (i > 0) chipParams.setMargins(dp(8), 0, 0, 0);
            chip.setOnClickListener(v -> {
                if (recFilter == which) return;
                recFilter = which;
                recordingsVisible = 20;
                recordingsRedraw = true;
                updateRecordingFilterChips(recordingsLoaded ? recordingsCache.size() : 0);
                scrollFilterChipIntoView(filterScroll, filterRow, chip, which);
                if (recordingsLoaded) renderRecordings(recordingsCache, true);
            });
            filterRow.addView(chip, chipParams);
            recFilterChips.add(chip);
        }
        updateRecordingFilterChips(recordingsLoaded ? recordingsCache.size() : 0);
        if (recFilter >= 0 && recFilter < recFilterChips.size()) {
            scrollFilterChipIntoView(filterScroll, filterRow,
                    recFilterChips.get(recFilter), recFilter);
        }

        // Only shown while deleting several videos is being chosen.
        recordingsSelectionRow = new LinearLayout(this);
        recordingsSelectionRow.setOrientation(LinearLayout.HORIZONTAL);
        recordingsSelectionRow.setGravity(Gravity.END);
        recordingsSelectionRow.setVisibility(View.GONE);
        list.addView(recordingsSelectionRow, lp(MATCH, WRAP, 0, 8, 0, 0));

        deleteSelectedButton = label("", 12, RED, true);
        deleteSelectedButton.setPadding(dp(12), dp(8), dp(4), dp(8));
        deleteSelectedButton.setVisibility(View.GONE);
        deleteSelectedButton.setOnClickListener(v -> confirmDeleteSelected());
        recordingsSelectionRow.addView(deleteSelectedButton, new LinearLayout.LayoutParams(WRAP, WRAP));

        recordingsList = new LinearLayout(this);
        recordingsList.setOrientation(LinearLayout.VERTICAL);
        list.addView(recordingsList, lp(MATCH, WRAP, 0, 2, 0, 0));
    }

    /**
     * Scrolls the filter row so the tapped pill is fully visible: the first
     * and last pills snap flush to the ends, the ones between scroll just far
     * enough to show the whole pill with a little breathing room.
     */
    private void scrollFilterChipIntoView(final HorizontalScrollView scroll,
                                          final LinearLayout row,
                                          final TextView chip, final int index) {
        if (scroll == null || row == null || chip == null) return;
        scroll.post(() -> {
            int viewport = scroll.getWidth()
                    - scroll.getPaddingLeft()
                    - scroll.getPaddingRight();
            int rowWidth = row.getWidth();
            int max = Math.max(0, rowWidth - viewport);
            int target;
            if (index == 0) {
                target = 0;
            } else if (index == recFilterChips.size() - 1) {
                target = max;
            } else {
                int margin = dp(14);
                target = chip.getLeft() - margin;
                if (chip.getRight() + margin > target + viewport) {
                    target = chip.getRight() + margin - viewport;
                }
                target = Math.max(0, Math.min(max, target));
            }
            scroll.smoothScrollTo(target, 0);
        });
    }

    /** Paints the filter pills; the active one is the dark solid capsule. */
    private void updateRecordingFilterChips(int totalCount) {
        if (recFilterChips.isEmpty()) return;
        String[] labels = {
                getString(R.string.filter_all_count, totalCount),
                getString(R.string.filter_today),
                getString(R.string.filter_landscape),
                getString(R.string.filter_portrait),
                getString(R.string.filter_short),
                getString(R.string.filter_marked)
        };
        for (int i = 0; i < recFilterChips.size(); i++) {
            TextView chip = recFilterChips.get(i);
            boolean active = recFilter == i;
            chip.setText(labels[i]);
            chip.setTextColor(active ? PRIMARY_FG : MUTED);
            chip.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            chip.setBackground(active ? round(PRIMARY, 17, 0)
                    : round(0x00000000, 17, BORDER));
        }
    }

    private void updateRecordingChips() {
        if (recSortChip == null) return;
        recSortChip.setText(shortSortName(recSort));
        android.graphics.drawable.Drawable icon =
                getResources().getDrawable(R.drawable.ic_sort, getTheme()).mutate();
        icon.setColorFilter(MUTED, android.graphics.PorterDuff.Mode.SRC_IN);
        icon.setBounds(0, 0, dp(14), dp(14));
        recSortChip.setCompoundDrawables(icon, null, null, null);
        recSortChip.setCompoundDrawablePadding(dp(6));
    }

    private String shortSortName(int which) {
        int res;
        switch (which) {
            case 1: res = R.string.sort_short_oldest; break;
            case 2: res = R.string.sort_short_largest; break;
            case 3: res = R.string.sort_short_smallest; break;
            case 4: res = R.string.sort_short_longest; break;
            case 5: res = R.string.sort_short_shortest; break;
            default: res = R.string.sort_short_newest; break;
        }
        return getString(res);
    }

    private void showRecordingsInfo() {
        showCard(getString(R.string.recordings_info_title),
                getString(R.string.hint_recordings, saveFolder()),
                getString(R.string.action_ok), null, null, null);
    }

    private String sortName(int which) {
        int res;
        switch (which) {
            case 1: res = R.string.sort_oldest; break;
            case 2: res = R.string.sort_largest; break;
            case 3: res = R.string.sort_smallest; break;
            case 4: res = R.string.sort_longest; break;
            case 5: res = R.string.sort_shortest; break;
            default: res = R.string.sort_newest; break;
        }
        return getString(res);
    }

    private void chooseRecordingSort() {
        String[] names = new String[6];
        for (int i = 0; i < names.length; i++) names[i] = sortName(i);
        showChoices(getString(R.string.sort_title), names, recSort, which -> {
            recSort = which;
            prefs.edit().putInt("recSort", recSort).apply();
            updateRecordingChips();
            recordingsVisible = 20;
            recordingsRedraw = true;
            renderRecordings(recordingsCache, true);
        });
    }

    /** The videos the search and order leave on screen. */
    private List<Recording> recordingsView(List<Recording> items) {
        List<Recording> out = new ArrayList<>();
        String query = recSearch == null ? "" : recSearch.toLowerCase(Locale.getDefault());
        for (Recording item : items) {
            if (!matchesFilter(item)) continue;
            if (!query.isEmpty() && !matchesSearch(item, query)) continue;
            out.add(item);
        }
        java.util.Comparator<Recording> order;
        switch (recSort) {
            case 1: order = (a, b) -> Long.compare(a.added, b.added); break;
            case 2: order = (a, b) -> Long.compare(b.size, a.size); break;
            case 3: order = (a, b) -> Long.compare(a.size, b.size); break;
            case 4: order = (a, b) -> Long.compare(b.duration, a.duration); break;
            case 5: order = (a, b) -> Long.compare(a.duration, b.duration); break;
            default: order = (a, b) -> Long.compare(b.added, a.added); break;
        }
        java.util.Collections.sort(out, order);
        return out;
    }

    /** The pill filters: all, today, landscape, portrait or a short clip. */
    private boolean matchesFilter(Recording item) {
        switch (recFilter) {
            case 1: return dayDifference(item.added) == 0;
            case 2: return item.width > 0 && item.height > 0 && item.width > item.height;
            case 3: return item.width > 0 && item.height > 0 && item.height > item.width;
            case 4: return item.duration > 0 && item.duration <= 30000L;
            case 5: return Highlights.hasMarkers(this, item.name);
            default: return true;
        }
    }

    private boolean matchesSearch(Recording item, String query) {
        if (item.name != null && item.name.toLowerCase(Locale.getDefault()).contains(query)) return true;
        if (item.folder != null && item.folder.toLowerCase(Locale.getDefault()).contains(query)) return true;
        if (dayLabel(item.added).toLowerCase(Locale.getDefault()).contains(query)) return true;
        return (item.width + "x" + item.height).contains(query.replace(" ", ""))
                || (item.width + "×" + item.height).contains(query.replace(" ", ""));
    }

    /**
     * Shows the recordings screen. Opening the tab never waits for MediaStore:
     * the list already read is drawn at once, and a background read only
     * rebuilds the rows when something really changed.
     */
    private void loadRecordings() {
        if (recordingsList == null) return;
        // Android 13 and later need this to see videos the app did not make;
        // without it the tab still lists the app's own recordings.
        if (Build.VERSION.SDK_INT >= 33 && !askedMediaAccess
                && !hasPermission(Manifest.permission.READ_MEDIA_VIDEO)) {
            askedMediaAccess = true;
            requestPermissions(new String[]{Manifest.permission.READ_MEDIA_VIDEO}, REQ_MEDIA);
        }
        if (!recordingsLoaded) {
            // First visit: the rows arrive with the read below in a moment, so
            // there is nothing to draw (and no "no recordings" flash).
            if (recordingsSummary != null) recordingsSummary.setText(recordingsSummaryText);
        }
        queryRecordings();
    }

    /** Reads the list off the UI thread; asking again while it runs reads once more. */
    private void queryRecordings() {
        if (recordingsQuerying) {
            recordingsQueryAgain = true;
            return;
        }
        recordingsQuerying = true;
        new Thread(() -> {
            final List<Recording> items = readAllRecordings();
            handler.post(() -> {
                recordingsQuerying = false;
                renderRecordings(items);
                if (recordingsQueryAgain) {
                    recordingsQueryAgain = false;
                    queryRecordings();
                }
            });
        }, "rec-query").start();
    }

    /** Every recording MediaStore knows about, newest first. */
    private List<Recording> readAllRecordings() {
        List<Recording> items = new ArrayList<>();
        // Recordings are found by their name, not by the folder, so the list
        // keeps showing everything after "Save to" was changed. "Download" goes
        // into MediaStore's downloads collection, everything else into videos.
        try {
            readRecordings(items, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, null);
            if (Build.VERSION.SDK_INT >= 29) {
                readRecordings(items, MediaStore.Downloads.EXTERNAL_CONTENT_URI, "video/mp4");
            }
        } catch (Exception ignored) { }
        // A video saved in Download shows up in both collections; keep it once.
        java.util.LinkedHashMap<String, Recording> unique = new java.util.LinkedHashMap<>();
        for (Recording item : items) {
            String key = item.name + "|" + item.size;
            if (!unique.containsKey(key)) unique.put(key, item);
        }
        items = new ArrayList<>(unique.values());
        java.util.Collections.sort(items, (a, b) -> Long.compare(b.added, a.added));
        if (items.size() > 500) items = new ArrayList<>(items.subList(0, 500));
        return items;
    }

    /** What a row shows, so an unchanged read does not touch the views at all. */
    private String signatureOf(List<Recording> items) {
        StringBuilder out = new StringBuilder(items.size() * 48);
        for (Recording item : items) {
            out.append(item.name).append('|').append(item.size).append('|')
                    .append(item.duration).append('|').append(item.added).append('|')
                    .append(item.width).append('x').append(item.height).append('|')
                    .append(Highlights.count(this, item.name)).append(';');
        }
        return out.toString();
    }

    /** Fills the list, unless the same videos are already on screen. */
    private void renderRecordings(List<Recording> items) {
        renderRecordings(items, false);
    }

    /**
     * Fills the list. "force" draws the very same videos again, which the
     * select mode needs: the rows show different things (selection circles)
     * without the list itself having changed.
     */
    private void renderRecordings(List<Recording> items, boolean force) {
        if (recordingsList == null) return;
        // The cached list is handed in again to redraw it; copying it onto
        // itself would empty it, so it is only replaced by another list.
        if (items != recordingsCache) {
            recordingsCache.clear();
            recordingsCache.addAll(items);
        }
        List<Recording> visible = recordingsView(items);
        String signature = signatureOf(visible) + "#" + recSort + "#" + recSearch
                + "#" + recFilter;
        if (!force && !recordingsRedraw && recordingsLoaded
                && signature.equals(recordingsSignature)) return;
        recordingsRedraw = false;
        recordingsSignature = signature;
        recordingsLoaded = true;
        updateRecordingFilterChips(items.size());

        recordingsList.removeAllViews();

        // A selection only lasts as long as the video exists.
        java.util.LinkedHashSet<String> alive = new java.util.LinkedHashSet<>();
        for (Recording item : visible) {
            if (selectedRecordings.contains(item.uri.toString())) {
                alive.add(item.uri.toString());
            }
        }
        selectedRecordings.retainAll(alive);

        long totalSize = 0;
        for (Recording item : visible) totalSize += item.size;
        recordingsSummaryText = videosCount(visible.size()) + " • " + formatSize(totalSize);
        if (recordingsSummary != null) recordingsSummary.setText(recordingsSummaryText);
        updateSelectBar();

        int shown = Math.min(recordingsVisible, visible.size());
        if (shown == 0) {
            boolean narrowed = !recSearch.isEmpty() || recFilter != 0;
            TextView empty = label(getString(narrowed
                    ? R.string.recordings_no_match : R.string.recordings_empty), 13, FAINT, false);
            empty.setLineSpacing(dp(3), 1f);
            recordingsList.addView(empty, lp(MATCH, WRAP, 0, 12, 0, 0));
            return;
        }

        // One card per day, with the day above it: an older video is found by
        // the day it was recorded, not by scrolling through one long list.
        // Another order (size, length) hides the days: a card with one of them
        // would repeat the same day over and over.
        java.util.LinkedHashMap<String, List<Recording>> days = new java.util.LinkedHashMap<>();
        if (recSort <= 1) {
            for (int i = 0; i < shown; i++) {
                Recording item = visible.get(i);
                String day = dayLabel(item.added);
                List<Recording> group = days.get(day);
                if (group == null) {
                    group = new ArrayList<>();
                    days.put(day, group);
                }
                group.add(item);
            }
        } else {
            days.put("", new ArrayList<>(visible.subList(0, shown)));
        }
        int index = 0;
        for (java.util.Map.Entry<String, List<Recording>> entry : days.entrySet()) {
            List<Recording> group = entry.getValue();
            long groupSize = 0;
            for (Recording item : group) groupSize += item.size;
            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            TextView day = label(entry.getKey().isEmpty()
                    ? getString(R.string.recordings_all) : entry.getKey(), 13, TEXT, true);
            header.addView(day, new LinearLayout.LayoutParams(0, WRAP, 1f));
            TextView size = label(formatSize(groupSize), 12, FAINT, false);
            size.setGravity(Gravity.END);
            header.addView(size, new LinearLayout.LayoutParams(WRAP, WRAP));
            recordingsList.addView(header, lp(MATCH, WRAP, 0, 16, 12, 4));

            LinearLayout card = recordingCard();
            recordingsList.addView(card, lp(MATCH, WRAP, 0, 0, 0, 0));
            for (int i = 0; i < group.size(); i++) {
                if (i > 0) divider(card);
                addRecordingRow(card, group.get(i), index++);
            }
        }

        if (visible.size() > shown) {
            final TextView more = label(getString(R.string.recordings_more, visible.size() - shown),
                    13, TEXT, true);
            more.setGravity(Gravity.CENTER);
            more.setPadding(0, dp(16), 0, dp(16));
            more.setBackground(round(CARD, 12, BORDER));
            more.setClickable(true);
            more.setOnClickListener(v -> {
                recordingsVisible += RECORDINGS_STEP;
                renderRecordings(recordingsCache, true);
            });
            recordingsList.addView(more, lp(MATCH, WRAP, 0, 12, 0, 0));
        }
    }

    /** "1 video", "5 videos": the count that follows a day or the summary. */
    private String videosCount(int count) {
        return getResources().getQuantityString(R.plurals.videos_count, count, count);
    }

    /** "Today", "Yesterday" or the day itself, for the list's day groups. */
    private String dayLabel(long seconds) {
        long days = dayDifference(seconds);
        if (days == 0) return getString(R.string.day_today);
        if (days == 1) return getString(R.string.day_yesterday);
        return new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                .format(new Date(seconds * 1000L));
    }

    /** How many days ago a video was added: 0 today, 1 yesterday, and so on. */
    private static long dayDifference(long seconds) {
        Calendar then = Calendar.getInstance();
        then.setTimeInMillis(seconds * 1000L);
        Calendar now = Calendar.getInstance();
        long today = now.get(Calendar.YEAR) * 1000L + now.get(Calendar.DAY_OF_YEAR);
        long that = then.get(Calendar.YEAR) * 1000L + then.get(Calendar.DAY_OF_YEAR);
        return today - that;
    }

    private void readRecordings(List<Recording> out, Uri collection, String mimeFilter) {
        boolean scoped = Build.VERSION.SDK_INT >= 29;
        Cursor cursor = null;
        try {
            String[] projection = new String[]{
                    MediaStore.MediaColumns._ID,
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.DURATION,
                    MediaStore.MediaColumns.SIZE,
                    MediaStore.MediaColumns.DATE_ADDED,
                    MediaStore.MediaColumns.WIDTH,
                    MediaStore.MediaColumns.HEIGHT,
                    scoped ? MediaStore.MediaColumns.RELATIVE_PATH : MediaStore.MediaColumns.DATA
            };
            String selection = MediaStore.MediaColumns.DISPLAY_NAME + " LIKE ?";
            if (mimeFilter != null) selection += " AND " + MediaStore.MediaColumns.MIME_TYPE + "=?";
            String[] args = mimeFilter == null
                    ? new String[]{SCREEN_RECORDING_PREFIX + "%"}
                    : new String[]{SCREEN_RECORDING_PREFIX + "%", mimeFilter};
            cursor = getContentResolver().query(collection, projection, selection, args,
                    MediaStore.MediaColumns.DATE_ADDED + " DESC");
            while (cursor != null && cursor.moveToNext()) {
                long id = cursor.getLong(0);
                long duration = cursor.getLong(2);
                long size = cursor.getLong(3);
                long added = cursor.getLong(4);
                int width = cursor.getInt(5);
                int height = cursor.getInt(6);
                String location = cursor.getString(7);
                out.add(new Recording(ContentUris.withAppendedId(collection, id),
                        cursor.getString(1), added, duration, size, width, height,
                        folderLabel(location, scoped)));
            }
        } catch (Exception ignored) {
        } finally {
            try { if (cursor != null) cursor.close(); } catch (Exception ignored) { }
        }
    }

    private void addRecordingRow(LinearLayout parent, final Recording item, int index) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(12), 0, dp(12));
        row.setClickable(true);
        row.setFocusable(true);

        final ImageView dot = new ImageView(this);
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(26), dp(26));
        dotParams.setMargins(0, 0, dp(12), 0);
        row.addView(dot, dotParams);
        dot.setVisibility(recordingsSelectMode ? View.VISIBLE : View.GONE);
        styleSelectDot(dot, selectedRecordings.contains(item.uri.toString()));

        // The first frame, with the length on it: the fastest way to tell two
        // recordings of the same day apart.
        FrameLayout thumbBox = new FrameLayout(this);
        LinearLayout.LayoutParams boxParams = new LinearLayout.LayoutParams(dp(84), dp(62));
        boxParams.setMargins(0, 0, dp(12), 0);
        row.addView(thumbBox, boxParams);

        final ImageView thumb = new ImageView(this);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.setBackground(round(NAV, 12, BORDER));
        thumbBox.addView(thumb, new FrameLayout.LayoutParams(MATCH, MATCH));
        showThumbnail(item, thumb);

        if (item.duration > 0) {
            TextView badge = label(formatLength(item.duration), 9, Color.WHITE, true);
            badge.setBackground(round(0xCC000000, 6, 0));
            badge.setPadding(dp(5), dp(2), dp(5), dp(2));
            FrameLayout.LayoutParams badgeParams = new FrameLayout.LayoutParams(WRAP, WRAP,
                    Gravity.BOTTOM | Gravity.END);
            badgeParams.setMargins(0, 0, dp(5), dp(5));
            thumbBox.addView(badge, badgeParams);
        }

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        row.addView(texts, new LinearLayout.LayoutParams(0, WRAP, 1f));
        TextView nameView = label(item.title(), 15, TEXT, true);
        nameView.setMaxLines(1);
        nameView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(nameView, new LinearLayout.LayoutParams(MATCH, WRAP));

        TextView meta = label(item.meta(), 12, MUTED, false);
        texts.addView(meta, lp(MATCH, WRAP, 0, 3, 0, 0));

        // The file name itself, so a recording is easy to find in a file
        // manager or another app.
        TextView fileName = label(item.name, 11, FAINT, false);
        fileName.setMaxLines(1);
        fileName.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        texts.addView(fileName, lp(MATCH, WRAP, 0, 2, 0, 0));

        // Compact pill with the flag and how many highlight markers the video has.
        int markerCount = Highlights.count(this, item.name);
        if (markerCount > 0) {
            TextView markBadge = label(
                    getString(R.string.marker_badge_count, markerCount), 11, 0xFF92400E, true);
            markBadge.setFontFeatureSettings("tnum");
            markBadge.setGravity(Gravity.CENTER_VERTICAL);
            markBadge.setBackground(round(0xFFFEF3C7, 10, 0xFFFDE68A));
            markBadge.setPadding(dp(7), dp(2), dp(8), dp(2));
            android.graphics.drawable.Drawable flag =
                    getResources().getDrawable(R.drawable.ic_flag, getTheme()).mutate();
            flag.setColorFilter(0xFFD97706, android.graphics.PorterDuff.Mode.SRC_IN);
            flag.setBounds(0, 0, dp(11), dp(11));
            markBadge.setCompoundDrawables(flag, null, null, null);
            markBadge.setCompoundDrawablePadding(dp(4));
            LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(WRAP, WRAP);
            badgeParams.setMargins(0, dp(5), 0, 0);
            texts.addView(markBadge, badgeParams);
        }

        // Where the video lives, but only when it is not the folder new
        // recordings go to: repeating that on every row is just noise.
        if (!item.folder.equals(saveFolder())) {
            TextView path = label(getString(R.string.recording_path, item.folder), 11, FAINT, false);
            path.setMaxLines(1);
            path.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            texts.addView(path, lp(MATCH, WRAP, 0, 2, 0, 0));
        }

        ImageView more = iconButton(R.drawable.ic_more_vert, FAINT);
        more.setContentDescription(getString(R.string.recording_more_actions));
        more.setVisibility(recordingsSelectMode ? View.GONE : View.VISIBLE);
        more.setOnClickListener(v -> showRecordingActions(item));
        pressEffect(more);
        row.addView(more, new LinearLayout.LayoutParams(dp(32), dp(32)));

        parent.addView(row, lp(MATCH, WRAP, 0, 0, 0, 0));
        if (index < 8) {
            row.setAlpha(0f);
            row.setTranslationY(dp(8));
            row.animate().alpha(1f).translationY(0f)
                    .setStartDelay(index * 45L)
                    .setDuration(220)
                    .start();
        }
        row.setOnClickListener(v -> {
            if (recordingsSelectMode) {
                toggleSelection(item, dot);
            } else {
                playRecording(item);
            }
        });
        row.setOnLongClickListener(v -> {
            if (recordingsSelectMode) {
                toggleSelection(item, dot);
            } else {
                showRecordingActions(item);
            }
            return true;
        });
    }

    /** First frame of the video, decoded off the UI thread and cached. */
    private void showThumbnail(final Recording item, final ImageView view) {
        final String key = item.uri.toString();
        Bitmap cached = thumbCache.get(key);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        view.setImageResource(R.drawable.ic_video);
        view.setColorFilter(FAINT);
        view.setPadding(dp(17), dp(17), dp(17), dp(17));

        thumbPool.execute(() -> {
            Bitmap frame = null;
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            try {
                retriever.setDataSource(MainActivity.this, item.uri);
                frame = retriever.getFrameAtTime(0,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                if (frame == null && item.duration > 0) {
                    frame = retriever.getFrameAtTime(item.duration * 500,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                }
            } catch (Exception ignored) {
            } finally {
                try { retriever.release(); } catch (Exception ignored) { }
            }
            final Bitmap rounded = frame == null ? null : roundBitmap(frame, dp(12));
            if (rounded == null) return;
            thumbCache.put(key, rounded);
            handler.post(() -> {
                if (isFinishing() || view.getParent() == null) return;
                view.clearColorFilter();
                view.setPadding(0, 0, 0, 0);
                view.setImageBitmap(rounded);
            });
        });
    }

    /** Scales a video frame down and rounds its corners. */
    private static Bitmap roundBitmap(Bitmap source, int radius) {
        try {
            int width = source.getWidth();
            int height = source.getHeight();
            if (width <= 0 || height <= 0) return null;
            int max = 256;
            if (width > max || height > max) {
                float scale = Math.min((float) max / width, (float) max / height);
                Bitmap scaled = Bitmap.createScaledBitmap(source,
                        Math.max(1, Math.round(width * scale)),
                        Math.max(1, Math.round(height * scale)), true);
                if (scaled != source) source.recycle();
                source = scaled;
                width = source.getWidth();
                height = source.getHeight();
            }
            Bitmap out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(out);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setShader(new BitmapShader(source,
                    Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(new RectF(0, 0, width, height), radius, radius, paint);
            source.recycle();
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    /** Choosing videos to remove: taps select instead of opening. */
    private void setSelectMode(boolean on) {
        recordingsSelectMode = on;
        selectedRecordings.clear();
        updateSelectBar();
        // The rows themselves change (selection circles appear or go), so the
        // list is drawn again right away from the videos already read instead
        // of waiting for the next read to notice something.
        if (recordingsLoaded) renderRecordings(recordingsCache, true);
        loadRecordings();
    }

    private void toggleSelection(Recording item, ImageView dot) {
        String key = item.uri.toString();
        if (!selectedRecordings.remove(key)) selectedRecordings.add(key);
        styleSelectDot(dot, selectedRecordings.contains(key));
        updateSelectBar();
    }

    private void styleSelectDot(ImageView dot, boolean selected) {
        if (selected) {
            dot.setImageResource(R.drawable.ic_check);
            dot.setColorFilter(Color.WHITE);
            dot.setPadding(dp(5), dp(5), dp(5), dp(5));
        } else {
            dot.setImageDrawable(null);
        }
        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        if (selected) {
            background.setColor(RED);
        } else {
            background.setColor(Color.TRANSPARENT);
            background.setStroke(dp(2), BORDER);
        }
        dot.setBackground(background);
    }

    /** Marks every video on screen, or clears them when all are marked. */
    private void toggleSelectAll() {
        List<Recording> visible = recordingsView(recordingsCache);
        int shown = Math.min(recordingsVisible, visible.size());
        boolean allSelected = shown > 0;
        for (int i = 0; i < shown; i++) {
            if (!selectedRecordings.contains(visible.get(i).uri.toString())) {
                allSelected = false;
                break;
            }
        }
        selectedRecordings.clear();
        if (!allSelected) {
            for (int i = 0; i < shown; i++) {
                selectedRecordings.add(visible.get(i).uri.toString());
            }
        }
        updateSelectBar();
        if (recordingsLoaded) renderRecordings(recordingsCache, true);
    }

    /** True when every video currently on screen is marked. */
    private boolean allVisibleSelected() {
        List<Recording> visible = recordingsView(recordingsCache);
        int shown = Math.min(recordingsVisible, visible.size());
        if (shown == 0) return false;
        for (int i = 0; i < shown; i++) {
            if (!selectedRecordings.contains(visible.get(i).uri.toString())) return false;
        }
        return true;
    }

    private void updateSelectBar() {
        if (selectButton == null) return;
        int count = selectedRecordings.size();
        selectButton.setText(getString(recordingsSelectMode
                ? R.string.dialog_cancel : R.string.select_recordings));
        if (selectAllButton != null) {
            selectAllButton.setVisibility(recordingsSelectMode ? View.VISIBLE : View.GONE);
            if (recordingsSelectMode) {
                selectAllButton.setText(getString(allVisibleSelected()
                        ? R.string.clear_selection : R.string.select_all));
            }
        }
        boolean showDelete = recordingsSelectMode && count > 0;
        if (recordingsSelectionRow != null) {
            recordingsSelectionRow.setVisibility(showDelete ? View.VISIBLE : View.GONE);
        }
        if (deleteSelectedButton != null) {
            deleteSelectedButton.setVisibility(showDelete ? View.VISIBLE : View.GONE);
            if (showDelete) {
                setButtonText(deleteSelectedButton,
                        getString(R.string.delete_selected, count), R.drawable.ic_trash, RED);
            }
        }
        if (recordingsSummary != null) {
            recordingsSummary.setText(recordingsSelectMode
                    ? getString(R.string.selected_count, count) : recordingsSummaryText);
        }
    }

    /** A small icon in front of a text button, tinted like its text. */
    private void setButtonText(TextView view, CharSequence text, int iconRes, int color) {
        view.setText(text);
        android.graphics.drawable.Drawable icon =
                getResources().getDrawable(iconRes, getTheme()).mutate();
        icon.setColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN);
        icon.setBounds(0, 0, dp(14), dp(14));
        view.setCompoundDrawables(icon, null, null, null);
        view.setCompoundDrawablePadding(dp(6));
    }

    private void confirmDeleteSelected() {
        final List<Uri> uris = new ArrayList<>();
        for (String key : selectedRecordings) uris.add(Uri.parse(key));
        if (uris.isEmpty()) return;
        showCard(getString(R.string.delete_selected_title, uris.size()),
                getString(R.string.delete_selected_body),
                getString(R.string.dialog_delete),
                () -> deleteVideos(uris, true),
                getString(R.string.dialog_cancel), null);
    }

    private void showRecordingActions(final Recording item) {
        String[] items = {
                getString(R.string.action_open),
                getString(R.string.action_share),
                getString(R.string.action_trim),
                getString(R.string.action_rename),
                getString(R.string.action_delete)
        };
        showChoices(item.displayName(), items, -1, which -> {
            if (which == 0) playRecording(item);
            else if (which == 1) shareRecording(item.uri);
            else if (which == 2) trimRecording(item);
            else if (which == 3) renameRecording(item);
            else confirmDelete(item);
        });
    }

    /** The GitHub page of the app, opened in whatever browser the phone has. */
    private void openGitHub() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/Bkhangg/DenRecorder-APK")));
        } catch (Exception e) {
            Toast.makeText(this, R.string.github_failed, Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * The cut screen: the whole video as a filmstrip with two handles. The piece
     * between them is saved as a new video, the original stays as it is. The
     * frame under the handle being dragged is shown above, and the piece can be
     * played back before it is saved, so the cut is chosen by what is in it.
     */
    private void trimRecording(final Recording item) {
        if (item.duration < 1500) {
            Toast.makeText(this, R.string.trim_short, Toast.LENGTH_SHORT).show();
            return;
        }
        final long durationMs = item.duration;
        final long[] range = {0L, durationMs};
        final long[] position = {0L};
        final boolean[] deleteOriginal = {false};
        final boolean[] playing = {false};

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        // The frame shown follows the handle being dragged; the same box plays
        // the piece back while it is being chosen. Pinch, double-tap or the
        // corner chip zoom the preview, so a narrow portrait frame can be
        // inspected closely just like a landscape one.
        final ZoomPreview stage = new ZoomPreview(this);
        stage.setBackground(round(0xFF000000, 12, BORDER));
        stage.setVideoAspect(item.width, item.height);
        int stageHeight = dp(200);
        int[] screen = nativeSize();
        int innerWidth = screen[0] - dp(22 * 2) - dp(20 * 2);
        if (item.width > 0 && item.height > 0 && innerWidth > 0) {
            stageHeight = (int) (innerWidth * (long) item.height / item.width);
        }
        stageHeight = Math.max(dp(140), Math.min(dp(280), stageHeight));
        content.addView(stage, lp(MATCH, stageHeight, 0, 0, 0, 0));

        final ImageView frameView = new ImageView(this);
        frameView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        stage.content().addView(frameView, new FrameLayout.LayoutParams(MATCH, MATCH));

        final VideoView player = new VideoView(this);
        player.setVisibility(View.GONE);
        stage.content().addView(player, new FrameLayout.LayoutParams(MATCH, MATCH));
        // The player is given exactly the video's shape and centred, otherwise
        // a portrait recording is drawn against the left edge of the box.
        stage.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            int boxWidth = r - l;
            int boxHeight = b - t;
            if (boxWidth <= 0 || boxHeight <= 0) return;
            int videoWidth = boxWidth;
            int videoHeight = boxHeight;
            if (item.width > 0 && item.height > 0) {
                float scale = Math.min(boxWidth / (float) item.width,
                        boxHeight / (float) item.height);
                videoWidth = Math.max(2, Math.round(item.width * scale));
                videoHeight = Math.max(2, Math.round(item.height * scale));
            }
            android.view.ViewGroup.LayoutParams current = player.getLayoutParams();
            if (current != null && current.width == videoWidth
                    && current.height == videoHeight) {
                return;
            }
            player.setLayoutParams(new FrameLayout.LayoutParams(
                    videoWidth, videoHeight, Gravity.CENTER));
        });

        final ImageView playButton = new ImageView(this);
        playButton.setImageResource(R.drawable.ic_play);
        playButton.setColorFilter(Color.WHITE);
        playButton.setBackground(round(0x88000000, 22, 0x44FFFFFF));
        playButton.setPadding(dp(11), dp(11), dp(11), dp(11));
        playButton.setElevation(dp(3));
        stage.addView(playButton, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));

        final TextView zoomChip = label("1×", 11, Color.WHITE, true);
        zoomChip.setGravity(Gravity.CENTER);
        zoomChip.setBackground(round(0x99000000, 11, 0x33FFFFFF));
        zoomChip.setPadding(dp(8), dp(4), dp(8), dp(4));
        zoomChip.setContentDescription(getString(R.string.trim_zoom));
        zoomChip.setClickable(true);
        zoomChip.setFocusable(true);
        zoomChip.setOnClickListener(v -> stage.toggleZoom());
        FrameLayout.LayoutParams zoomParams = new FrameLayout.LayoutParams(
                WRAP, WRAP, Gravity.BOTTOM | Gravity.END);
        zoomParams.setMargins(dp(8), 0, dp(8), dp(8));
        stage.addView(zoomChip, zoomParams);
        stage.setOnZoomChangeListener(zoom -> {
            String text = Math.abs(zoom - Math.rint(zoom)) < 0.05f
                    ? Math.round(zoom) + "×"
                    : String.format(Locale.US, "%.1f×", zoom);
            if (!text.contentEquals(zoomChip.getText())) zoomChip.setText(text);
        });

        final TextView fromLabel = label(
                getString(R.string.trim_from, formatLength(0)), 12, MUTED, true);
        final TextView lengthLabel = label(formatLength(durationMs), 12, PRIMARY, true);
        lengthLabel.setGravity(Gravity.CENTER);
        final TextView toLabel = label(
                getString(R.string.trim_to, formatLength(durationMs)), 12, MUTED, true);
        toLabel.setGravity(Gravity.END);
        LinearLayout times = new LinearLayout(this);
        times.setOrientation(LinearLayout.HORIZONTAL);
        times.addView(fromLabel, new LinearLayout.LayoutParams(0, WRAP, 1f));
        times.addView(lengthLabel, new LinearLayout.LayoutParams(WRAP, WRAP));
        times.addView(toLabel, new LinearLayout.LayoutParams(0, WRAP, 1f));
        content.addView(times, lp(MATCH, WRAP, 0, 12, 0, 0));

        final TrimBar bar = new TrimBar(this);
        // The handles and the edge of the piece keep the app's red: it stands
        // out on a bright or a dark frame alike, which a grey accent does not.
        bar.setColors(RED, Color.WHITE, BORDER);
        bar.setDuration(durationMs);
        bar.setRange(0, durationMs);
        bar.setPlayhead(0);
        content.addView(bar, lp(MATCH, dp(64), 0, 8, 0, 0));

        // Frames come off one background thread with one retriever; a drag only
        // keeps the newest request, so the strip and the preview keep up.
        final TrimFrames frames = new TrimFrames(item);
        final Handler previewHandler = new Handler(Looper.getMainLooper());
        final Runnable[] tick = new Runnable[1];
        final Runnable[] stopPlayback = new Runnable[1];

        final Runnable updateLabels = () -> {
            fromLabel.setText(getString(R.string.trim_from, formatLength(range[0])));
            toLabel.setText(getString(R.string.trim_to, formatLength(range[1])));
            lengthLabel.setText(formatLength(range[1] - range[0]));
        };

        stopPlayback[0] = () -> {
            if (!playing[0]) return;
            playing[0] = false;
            previewHandler.removeCallbacks(tick[0]);
            try { player.pause(); } catch (Exception ignored) { }
            player.setVisibility(View.GONE);
            frameView.setVisibility(View.VISIBLE);
            playButton.setImageResource(R.drawable.ic_play);
            bar.setPlayhead(range[0]);
            position[0] = range[0];
            frames.frame(range[0], frameView);
        };

        tick[0] = () -> {
            if (!playing[0]) return;
            int now = 0;
            try { now = player.getCurrentPosition(); } catch (Exception ignored) { }
            bar.setPlayhead(now);
            if (now >= range[1]) {
                stopPlayback[0].run();
                return;
            }
            previewHandler.postDelayed(tick[0], 100);
        };

        bar.setListener(new TrimBar.Listener() {
            @Override public void onRangeChanged(long start, long end) {
                range[0] = start;
                range[1] = end;
                updateLabels.run();
                if (playing[0]) stopPlayback[0].run();
            }
            @Override public void onScrub(long ms) {
                position[0] = ms;
                if (!playing[0]) frames.frame(ms, frameView);
            }
        });

        playButton.setOnClickListener(v -> {
            if (playing[0]) {
                stopPlayback[0].run();
                return;
            }
            frameView.setVisibility(View.GONE);
            player.setVisibility(View.VISIBLE);
            playing[0] = true;
            playButton.setImageResource(R.drawable.ic_pause);
            try {
                player.setVideoURI(item.uri);
                player.setOnPreparedListener(mp -> {
                    if (!playing[0]) return;
                    player.seekTo((int) range[0]);
                    player.start();
                    previewHandler.removeCallbacks(tick[0]);
                    previewHandler.postDelayed(tick[0], 120);
                });
                player.setOnErrorListener((mp, what, extra) -> {
                    stopPlayback[0].run();
                    return true;
                });
            } catch (Exception e) {
                stopPlayback[0].run();
            }
        });

        final android.widget.CheckBox deleteBox = new android.widget.CheckBox(this);
        deleteBox.setText(getString(R.string.trim_delete_original));
        deleteBox.setTextColor(MUTED);
        deleteBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(13));
        deleteBox.setButtonTintList(android.content.res.ColorStateList.valueOf(PRIMARY));
        deleteBox.setOnCheckedChangeListener((button, checked) -> deleteOriginal[0] = checked);
        content.addView(deleteBox, lp(MATCH, WRAP, 0, 12, 0, 0));

        TextView hint = label(getString(R.string.trim_hint), 12, FAINT, false);
        hint.setLineSpacing(dp(3), 1f);
        content.addView(hint, lp(MATCH, WRAP, 0, 4, 0, 0));

        Dialog dialog = showCustomCard(getString(R.string.trim_title), content,
                getString(R.string.trim_save),
                () -> {
                    final long start = range[0];
                    final long end = range[1];
                    if (end - start < 1000L) {
                        Toast.makeText(this, R.string.trim_short, Toast.LENGTH_SHORT).show();
                        return false;
                    }
                    stopPlayback[0].run();
                    Toast.makeText(this, R.string.trim_working, Toast.LENGTH_SHORT).show();
                    VideoTrimmer.start(this, item.uri, item.name, item.folder, start, end,
                            new VideoTrimmer.OnTrim() {
                                @Override
                                public void done(String fileName, String error) {
                                    if (fileName == null) {
                                        Toast.makeText(MainActivity.this,
                                                R.string.trim_failed, Toast.LENGTH_LONG).show();
                                        return;
                                    }
                                    boolean deleted = deleteOriginal[0]
                                            && deleteRecordingFile(item, fileName);
                                    Toast.makeText(MainActivity.this,
                                            getString(deleted
                                                    ? R.string.trim_deleted_original
                                                    : R.string.trim_done, fileName),
                                            Toast.LENGTH_SHORT).show();
                                    loadRecordings();
                                }
                            });
                    return true;
                },
                getString(R.string.dialog_cancel), null);
        dialog.setOnDismissListener(d -> {
            previewHandler.removeCallbacksAndMessages(null);
            playing[0] = false;
            try { player.stopPlayback(); } catch (Exception ignored) { }
            bar.setFrames(null);
            frames.close();
        });

        frames.strip(bar);
        frames.frame(0, frameView);
    }

    /**
     * Frames for the trim screen, read on one background thread with a single
     * retriever (opening the video again for every frame is what makes an
     * editor feel slow). Only the newest request is read.
     */
    private final class TrimFrames {

        private final Recording item;
        private final HandlerThread thread;
        private final Handler worker;
        private final Handler main = new Handler(Looper.getMainLooper());
        private MediaMetadataRetriever retriever;
        private volatile long wanted;
        private volatile ImageView target;
        private volatile boolean closed;

        private final Runnable read = new Runnable() {
            @Override
            public void run() {
                final long at = wanted;
                final ImageView view = target;
                if (closed || view == null) return;
                Bitmap bitmap = null;
                try {
                    if (retriever == null) {
                        retriever = new MediaMetadataRetriever();
                        retriever.setDataSource(MainActivity.this, item.uri);
                    }
                    bitmap = frameAt(retriever, at, item.width, item.height, 720);
                } catch (Exception ignored) {
                }
                if (bitmap == null) return;
                final Bitmap frame = bitmap;
                main.post(() -> {
                    if (!closed && view.getParent() != null) view.setImageBitmap(frame);
                });
            }
        };

        TrimFrames(Recording item) {
            this.item = item;
            thread = new HandlerThread("trim-frames");
            thread.start();
            worker = new Handler(thread.getLooper());
        }

        /** The frame at a position, drawn in the preview box when it is ready. */
        void frame(long ms, ImageView view) {
            if (closed) return;
            wanted = ms;
            target = view;
            worker.removeCallbacks(read);
            worker.post(read);
        }

        /** The filmstrip: frames spread evenly over the whole video. */
        void strip(final TrimBar bar) {
            if (closed) return;
            worker.post(() -> {
                final List<Bitmap> loaded = new ArrayList<>();
                final int count = 14;
                try {
                    if (retriever == null) {
                        retriever = new MediaMetadataRetriever();
                        retriever.setDataSource(MainActivity.this, item.uri);
                    }
                    for (int i = 0; i < count; i++) {
                        long at = (long) ((item.duration - 1L) * (i + 0.5) / count);
                        Bitmap frame = frameAt(retriever, at, item.width, item.height, 260);
                        // A null keeps its cell, so the frames stay evenly spaced.
                        loaded.add(frame);
                    }
                } catch (Exception ignored) {
                    loaded.clear();
                }
                main.post(() -> {
                    if (!closed) bar.setFrames(loaded);
                });
            });
        }

        void close() {
            if (closed) return;
            closed = true;
            worker.removeCallbacks(read);
            worker.post(() -> {
                if (retriever != null) {
                    try { retriever.release(); } catch (Exception ignored) { }
                    retriever = null;
                }
            });
            thread.quitSafely();
        }
    }

    /** A frame scaled to about {@code longSide} px on its long side. */
    private static android.graphics.Bitmap frameAt(
            android.media.MediaMetadataRetriever retriever, long ms, int width, int height,
            int longSide) {
        int w = width > 0 ? width : 16;
        int h = height > 0 ? height : 9;
        int longest = Math.max(w, h);
        int targetW = Math.max(2, longSide * w / longest);
        int targetH = Math.max(2, longSide * h / longest);
        if (Build.VERSION.SDK_INT >= 27) {
            return retriever.getScaledFrameAtTime(ms * 1000L,
                    android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC, targetW, targetH);
        }
        return retriever.getFrameAtTime(ms * 1000L,
                android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
    }

    /**
     * Deletes the video a cut came from, once the cut is safely on the card.
     * Media the app cannot remove directly falls back to Android's delete
     * confirmation; in that case the success toast is shown after approval.
     */
    private boolean deleteRecordingFile(Recording item, String newFileName) {
        try {
            if (getContentResolver().delete(item.uri, null, null) > 0) {
                Highlights.delete(this, item.name);
                return true;
            }
        } catch (Exception ignored) { }
        if (!uriExists(item.uri)) {
            Highlights.delete(this, item.name);
            return true;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                android.app.PendingIntent request = MediaStore.createDeleteRequest(
                        getContentResolver(), java.util.Collections.singletonList(item.uri));
                pendingDeleteUris.clear();
                pendingDeleteUris.add(item.uri);
                pendingDeleteKeys.clear();
                pendingDeleteKeys.add(item.name);
                pendingDeleteFromSelection = false;
                pendingDeleteToast = getString(R.string.trim_deleted_original, newFileName);
                startIntentSenderForResult(request.getIntentSender(),
                        REQ_DELETE_MEDIA, null, 0, 0, 0);
                return false;
            } catch (Exception ignored) { }
        }
        Toast.makeText(this, R.string.delete_failed, Toast.LENGTH_SHORT).show();
        return false;
    }

    /** The sliders follow the app's colours instead of the system accent. */
    private void styleSeekBar(SeekBar bar) {
        android.content.res.ColorStateList tint =
                android.content.res.ColorStateList.valueOf(PRIMARY);
        bar.setProgressTintList(tint);
        bar.setThumbTintList(tint);
        bar.setProgressBackgroundTintList(
                android.content.res.ColorStateList.valueOf(BORDER));
    }

    /** Renaming keeps the "DenRecorder_" prefix, which is how the list finds videos. */
    private void renameRecording(final Recording item) {
        final EditText input = new EditText(this);
        input.setText(item.displayName());
        input.setHint(getString(R.string.rename_hint));
        input.setTextColor(TEXT);
        input.setHintTextColor(FAINT);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(15));
        input.setBackground(round(NAV_ACTIVE, 10, BORDER));
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        input.setSingleLine(true);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setSelection(input.getText().length());

        showCustomCard(getString(R.string.rename_title), input,
                getString(R.string.dialog_save),
                () -> {
                    String value = input.getText().toString().trim();
                    value = value.replace('/', '-').replace(':', '-').replace('\\', '-');
                    if (value.isEmpty() || value.contains("..")) {
                        Toast.makeText(this, R.string.rename_invalid, Toast.LENGTH_SHORT).show();
                        return false;
                    }
                    String fileName = value.startsWith(SCREEN_RECORDING_PREFIX)
                            ? value : SCREEN_RECORDING_PREFIX + value;
                    if (!fileName.toLowerCase(Locale.US).endsWith(".mp4")) fileName += ".mp4";
                    android.content.ContentValues values = new android.content.ContentValues();
                    values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
                    boolean ok = false;
                    try {
                        ok = getContentResolver().update(item.uri, values, null, null) > 0;
                    } catch (Exception ignored) { }
                    if (!ok) {
                        Toast.makeText(this, R.string.rename_failed, Toast.LENGTH_SHORT).show();
                    } else {
                        // The markers follow the file to its new name.
                        Highlights.rename(this, item.name, fileName);
                        Toast.makeText(this, R.string.rename_done, Toast.LENGTH_SHORT).show();
                    }
                    loadRecordings();
                    return true;
                },
                getString(R.string.dialog_cancel), null);
    }

    private void confirmDelete(final Recording item) {
        showCard(getString(R.string.delete_title),
                getString(R.string.delete_body, item.displayName()),
                getString(R.string.dialog_delete),
                () -> deleteVideos(java.util.Collections.singletonList(item.uri), false),
                getString(R.string.dialog_cancel), null);
    }

    /**
     * Deletes videos, using Android's own delete confirmation when MediaStore
     * will not let the app remove an item directly (Android 11+ media that the
     * app does not own, or a file the system has not assigned to it).
     */
    private void deleteVideos(final List<Uri> uris, final boolean fromSelection) {
        if (uris == null || uris.isEmpty()) return;
        final List<Uri> remaining = new ArrayList<>();
        final List<String> removedKeys = new ArrayList<>();
        for (Uri uri : uris) {
            String key = Highlights.resolveKey(this, uri);
            boolean gone = false;
            try {
                int deleted = getContentResolver().delete(uri, null, null);
                if (deleted > 0) gone = true;
                else if (!uriExists(uri)) gone = true;
            } catch (Exception e) {
                if (!uriExists(uri)) gone = true;
            }
            if (gone) {
                if (key != null && !key.isEmpty()) removedKeys.add(key);
            } else {
                remaining.add(uri);
            }
        }
        if (!removedKeys.isEmpty()) Highlights.deleteMany(this, removedKeys);
        if (remaining.isEmpty()) {
            finishVideoDelete(fromSelection);
            return;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                android.app.PendingIntent request = MediaStore.createDeleteRequest(
                        getContentResolver(), remaining);
                pendingDeleteUris.clear();
                pendingDeleteUris.addAll(remaining);
                pendingDeleteKeys.clear();
                for (Uri uri : remaining) {
                    String key = Highlights.resolveKey(this, uri);
                    if (key != null && !key.isEmpty()) pendingDeleteKeys.add(key);
                }
                pendingDeleteFromSelection = fromSelection;
                startIntentSenderForResult(request.getIntentSender(),
                        REQ_DELETE_MEDIA, null, 0, 0, 0);
                return;
            } catch (Exception ignored) { }
        }
        loadRecordings();
        Toast.makeText(this, R.string.delete_failed, Toast.LENGTH_SHORT).show();
    }

    private boolean uriExists(Uri uri) {
        Cursor cursor = null;
        try {
            cursor = getContentResolver().query(uri, new String[]{MediaStore.MediaColumns._ID},
                    null, null, null);
            return cursor != null && cursor.moveToFirst();
        } catch (Exception e) {
            return true;
        } finally {
            try { if (cursor != null) cursor.close(); } catch (Exception ignored) { }
        }
    }

    private void finishVideoDelete(boolean fromSelection) {
        if (fromSelection) {
            selectedRecordings.clear();
            recordingsSelectMode = false;
            updateSelectBar();
        }
        // The videos are gone, so the list has to be read again and drawn from
        // scratch rather than from the cached list.
        recordingsSignature = "";
        loadRecordings();
    }

    private void playRecording(Recording item) {
        try {
            PlayerActivity.open(this, item.uri, item.displayName());
        } catch (Exception e) {
            status(R.string.player_open_failed, RED);
        }
    }

    private void shareRecording(Uri uri) {
        try {
            startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND)
                    .setType("video/mp4")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                    getString(R.string.action_share)));
        } catch (Exception ignored) { }
    }

    /** "Download/DenRecorder" out of a RELATIVE_PATH or a full file path. */
    private static String folderLabel(String location, boolean scoped) {
        if (location == null) return "";
        String out = location;
        if (!scoped) {
            int slash = out.lastIndexOf('/');
            out = slash > 0 ? out.substring(0, slash) : out;
            int root = out.indexOf("0/"); // /storage/emulated/0/Download
            if (root >= 0) out = out.substring(root + 2);
        }
        while (out.endsWith("/")) out = out.substring(0, out.length() - 1);
        return out.isEmpty() ? "/" : out;
    }

    private static String formatSize(long bytes) {
        if (bytes <= 0) return "0 KB";
        if (bytes < 1024L * 1024L) return Math.max(1, bytes / 1024) + " KB";
        double mb = bytes / (1024.0 * 1024.0);
        if (mb < 1024) return Math.round(mb) + " MB";
        return String.format(Locale.getDefault(), "%.1f GB", mb / 1024.0);
    }

    private static String formatLength(long ms) {
        long total = Math.max(0, ms) / 1000L;
        long hours = total / 3600;
        long minutes = (total % 3600) / 60;
        long seconds = total % 60;
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }

    private static final class Recording {
        final Uri uri;
        final String name;
        final long added;
        final long duration;
        final long size;
        final int width;
        final int height;
        final String folder;

        Recording(Uri uri, String name, long added, long duration, long size,
                  int width, int height, String folder) {
            this.uri = uri;
            this.name = name == null ? "" : name;
            this.added = added;
            this.duration = duration;
            this.size = size;
            this.width = width;
            this.height = height;
            this.folder = folder == null ? "" : folder;
        }

        /** The file name the user sees and can rename, without prefix or ".mp4". */
        String displayName() {
            String out = name;
            if (out.toLowerCase(Locale.US).endsWith(".mp4")) {
                out = out.substring(0, out.length() - 4);
            }
            if (out.startsWith(SCREEN_RECORDING_PREFIX)) {
                out = out.substring(SCREEN_RECORDING_PREFIX.length());
            }
            return out.isEmpty() ? name : out;
        }

        /**
         * The time of a name the app made up ("20261120_124538" says nothing),
         * or the name itself once the user renamed the file.
         */
        String title() {
            String shown = displayName();
            if (shown.matches("\\d{8}_\\d{6}( \\(\\d+\\))?")) {
                return new SimpleDateFormat("HH:mm", Locale.getDefault())
                        .format(new Date(added * 1000L));
            }
            return shown;
        }

        String dateLabel() {
            return new SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.getDefault())
                    .format(new Date(added * 1000L));
        }

        String meta() {
            StringBuilder out = new StringBuilder();
            if (duration > 0) out.append(formatLength(duration)).append(" · ");
            out.append(formatSize(size));
            if (width > 0 && height > 0) {
                out.append(" · ").append(width).append(" × ").append(height);
            }
            return out.toString();
        }
    }

    private void showScreen(int index) {
        showScreen(index, true);
    }

    private void showScreen(int index, boolean haptic) {
        abortPagerMotion();
        int previousScreen = screen;
        if (index == previousScreen) {
            refreshScreenChrome(index);
            pulseNavIndicator();
            return;
        }
        ensureScreenBuilt(index);
        int previousSlot = slotForScreen(previousScreen);
        int targetSlot = slotForScreen(index);
        int dir = targetSlot > previousSlot ? 1 : -1;
        View oldView = screenView(previousScreen);
        View newView = screenView(index);
        int width = newView != null && newView.getWidth() > 0 ? newView.getWidth()
                : (oldView != null ? oldView.getWidth() : 0);
        screen = index;
        cancelNavAnim();
        resetScreenViews();
        if (haptic) lightHaptic();
        navLastTickSlot = -1;
        if (width <= 0 || oldView == null || newView == null) {
            showOnlyScreenView(index);
            refreshScreenChrome(index);
            navSlotPos = targetSlot;
            placeNavIndicator(targetSlot);
            return;
        }
        // Both pages are visible for the stacked slide: the new page comes
        // forward from the tab side over the old one, while the old page
        // recedes behind it (smaller, dimmer and shifted a little the other
        // way), like cards laid down in a cascade.
        oldView.setVisibility(View.VISIBLE);
        newView.setVisibility(View.VISIBLE);
        newView.bringToFront();
        oldView.setAlpha(1f);
        oldView.setTranslationX(0f);
        oldView.setTranslationY(0f);
        oldView.setScaleX(1f);
        oldView.setScaleY(1f);
        newView.setAlpha(1f);
        newView.setTranslationX(dir * width);
        newView.setTranslationY(0f);
        newView.setScaleX(0.94f);
        newView.setScaleY(0.94f);
        int oldHeight = oldView.getHeight() > 0 ? oldView.getHeight() : contentArea.getHeight();
        int newHeight = newView.getHeight() > 0 ? newView.getHeight() : contentArea.getHeight();
        oldView.setPivotX(width / 2f);
        oldView.setPivotY(oldHeight / 2f);
        newView.setPivotX(width / 2f);
        newView.setPivotY(newHeight / 2f);
        refreshScreenChrome(index);
        final View fOld = oldView;
        final View fNew = newView;
        // The pages settle while the pill springs to the new tab on its own
        // (response 0.32 s, damping 0.78), so the pill can bounce a touch.
        snapNavIndicator(targetSlot);
        final ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(380L);
        anim.setInterpolator(new android.view.animation.PathInterpolator(
                0.22f, 0.88f, 0.24f, 1f));
        final float blurInMax = dp(2.4f);
        final float blurOutMax = dp(1.2f);
        anim.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            float in = f * f * (3f - 2f * f);
            fNew.setTranslationX(dir * width * (1f - in));
            float newScale = 0.94f + 0.06f * in;
            fNew.setScaleX(newScale);
            fNew.setScaleY(newScale);
            float back = Math.min(1f, f * 1.12f);
            fOld.setTranslationX(-dir * width * 0.16f * back);
            float oldScale = 1f - 0.08f * back;
            fOld.setScaleX(oldScale);
            fOld.setScaleY(oldScale);
            fOld.setAlpha(1f - 0.45f * back);
            // A touch of motion blur that peaks mid-slide and is gone before
            // the page settles, so nothing stays soft after the switch.
            float peak = (float) Math.pow(Math.sin(Math.PI * f), 1.5);
            setScreenBlur(fNew, blurInMax * peak);
            setScreenBlur(fOld, blurOutMax * peak);
        });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (pagerAnim != animation) return;
                pagerAnim = null;
                pagerSettling = false;
                fOld.setVisibility(View.GONE);
                fOld.setAlpha(1f);
                fOld.setTranslationX(0f);
                fOld.setTranslationY(0f);
                fOld.setScaleX(1f);
                fOld.setScaleY(1f);
                fNew.setVisibility(View.VISIBLE);
                fNew.setAlpha(1f);
                fNew.setTranslationX(0f);
                fNew.setTranslationY(0f);
                fNew.setScaleX(1f);
                fNew.setScaleY(1f);
                setScreenBlur(fOld, 0f);
                setScreenBlur(fNew, 0f);
                if (navIndicatorAnim == null) placeNavIndicator(targetSlot);
            }
            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                if (pagerAnim == animation) pagerAnim = null;
                setScreenBlur(fOld, 0f);
                setScreenBlur(fNew, 0f);
            }
        });
        pagerAnim = anim;
        pagerSettling = true;
        anim.start();
    }

    /** Updates the title, tabs and data of a screen without animating it. */
    private void refreshScreenChrome(int index) {
        int title = index == 0 ? R.string.app_name : R.string.settings_title;
        boolean recordings = index == 2;
        if (screenTitle != null) {
            screenTitle.setText(title);
            screenTitle.setVisibility(recordings ? View.GONE : View.VISIBLE);
        }
        if (recordingsTitleBox != null) {
            recordingsTitleBox.setVisibility(recordings ? View.VISIBLE : View.GONE);
        }
        if (recordingsHeaderActions != null) {
            recordingsHeaderActions.setVisibility(recordings ? View.VISIBLE : View.GONE);
        }
        if (settingsHeaderActions != null) {
            settingsHeaderActions.setVisibility(index == 1 ? View.VISIBLE : View.GONE);
        }
        if (homeHeaderActions != null) {
            homeHeaderActions.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        }
        if (backButton != null) {
            // Bản ghi and Cài đặt have no back arrow: the nav bar reaches them.
            backButton.setVisibility(index == 0 || recordings || index == 1
                    ? View.GONE : View.VISIBLE);
        }
        if (rootView != null) {
            rootView.setBackgroundColor(index == 0 || recordings || index == 1
                    ? recordingsBackground() : BG);
        }
        styleNavItem(navRecord, navRecordIcon, navRecordLabel, index == 0);
        styleNavItem(navRecordings, navRecordingsIcon, navRecordingsLabel, index == 2);
        styleNavItem(navSettings, navSettingsIcon, navSettingsLabel, index == 1);
        // Pages are revealed by the horizontal slide itself; a vertical
        // stagger on top of it made lines of the incoming page jump while the
        // previous page slid away, since the pages hold different views.
        if (index == 1) settingsRevealed = true;
        else if (index == 2) recordingsRevealed = true;
        updateBackCallback();
        if (index == 1) {
            updateQualityValues();
            updateAudioValue();
            updateSampleRateValue();
            updateBatteryValue();
            updateTileValue();
            updateShizukuValue();
            updateLanguageValue();
            updateThemeValue();
            updateUiScaleValue();
            updateIslandValue();
            updateStorageValue();
            updateOrientationValue();
            updateDrawValue();
            updateDrawSizeValue();
            updateDrawModeValue();
            updateScreenOffValue();
            updateAccessValues();
            refreshCleanupUi();
        } else if (index == 0) {
            updateHomeUi();
        } else if (index == 2) {
            loadRecordings();
        }
    }

    private void ensureScreenBuilt(int index) {
        if (index == 1 && settingsList == null) buildSettings();
        else if (index == 2 && recordingsPageList == null) buildRecordings();
    }

    private View screenView(int index) {
        return index == 0 ? homeScroll : index == 1 ? settingsScroll : recordingsScroll;
    }

    /** Nav bar order left to right: Recordings, Record, Settings. */
    private int slotForScreen(int index) {
        return index == 2 ? 0 : index == 0 ? 1 : 2;
    }

    private int screenForSlot(int slot) {
        return slot == 0 ? 2 : slot == 1 ? 0 : 1;
    }

    private View navItemForSlot(int slot) {
        return slot == 0 ? navRecordings : slot == 1 ? navRecord : navSettings;
    }

    private void showOnlyScreenView(int index) {
        View current = screenView(index);
        if (homeScroll != null) {
            homeScroll.setVisibility(current == homeScroll ? View.VISIBLE : View.GONE);
        }
        if (settingsScroll != null) {
            settingsScroll.setVisibility(current == settingsScroll ? View.VISIBLE : View.GONE);
        }
        if (recordingsScroll != null) {
            recordingsScroll.setVisibility(current == recordingsScroll ? View.VISIBLE : View.GONE);
        }
    }

    private void resetScreenViews() {
        for (View view : new View[]{homeScroll, settingsScroll, recordingsScroll}) {
            if (view == null) continue;
            view.animate().cancel();
            view.setAlpha(1f);
            view.setTranslationX(0f);
            view.setTranslationY(0f);
            view.setScaleX(1f);
            view.setScaleY(1f);
            setScreenBlur(view, 0f);
        }
    }

    /** A brief GPU blur used only while a page is sliding, API 31+. */
    private static void setScreenBlur(View view, float radius) {
        if (view == null || Build.VERSION.SDK_INT < 31) return;
        if (radius < 0.35f) {
            view.setRenderEffect(null);
        } else {
            view.setRenderEffect(RenderEffect.createBlurEffect(
                    radius, radius, Shader.TileMode.CLAMP));
        }
    }

    private void cancelPagerAnim() {
        if (pagerAnim != null) {
            ValueAnimator old = pagerAnim;
            pagerAnim = null;
            old.cancel();
        }
        pagerSettling = false;
    }

    private void cancelNavAnim() {
        if (navIndicatorAnim != null) {
            ValueAnimator old = navIndicatorAnim;
            navIndicatorAnim = null;
            old.cancel();
        }
    }

    private void abortPagerMotion() {
        boolean hadMotion = pagerAnim != null || pagerSettling || pagerDragging
                || pagerDragView != null || pagerNeighborView != null;
        cancelPagerAnim();
        pagerDragging = false;
        pagerDragView = null;
        pagerNeighborView = null;
        pagerNeighborScreen = -1;
        if (pagerVelocity != null) {
            pagerVelocity.recycle();
            pagerVelocity = null;
        }
        if (navVelocity != null) {
            navVelocity.recycle();
            navVelocity = null;
        }
        navTouchTracking = false;
        navTouchDragging = false;
        navPillDragging = false;
        navLastTickSlot = -1;
        if (hadMotion) {
            cancelNavAnim();
            resetScreenViews();
            showOnlyScreenView(screen);
            navPressed = false;
            if (navIndicator != null) {
                navIndicator.animate().cancel();
                navIndicator.setScaleX(1f);
                navIndicator.setScaleY(1f);
                navIndicator.setTranslationZ(0f);
            }
            navSlotPos = slotForScreen(screen);
            placeNavIndicator(navSlotPos);
        }
    }

    /** Parts of a screen rise in one after another, like a short cascade. */
    private void revealChildren(LinearLayout list, int stepMs) {
        if (list == null) return;
        for (int i = 0; i < list.getChildCount(); i++) {
            View child = list.getChildAt(i);
            child.animate().cancel();
            child.setAlpha(0f);
            child.setTranslationY(dp(10));
            child.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(i * (long) stepMs)
                    .setDuration(260)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .withEndAction(() -> {
                        child.setAlpha(1f);
                        child.setTranslationY(0f);
                    })
                    .start();
        }
    }

    /** A settings value fades to its new text instead of switching abruptly. */
    private void setValue(TextView view, CharSequence text) {
        if (view == null || text == null) return;
        CharSequence current = view.getText();
        if (current != null && text.toString().contentEquals(current)) return;
        view.animate().cancel();
        final CharSequence next = text;
        view.animate().alpha(0f).setDuration(70).withEndAction(new Runnable() {
            @Override
            public void run() {
                view.setText(next);
                view.animate().alpha(1f).setDuration(150).start();
            }
        }).start();
    }

    /** Buttons shrink a little while pressed. */
    private void pressEffect(final View view) {
        if (view == null) return;
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start();
                    break;
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    /** Light tick like UIImpactFeedbackGenerator(style: .light). */
    private void lightHaptic() {
        View target = navBar != null ? navBar : rootView;
        if (target != null) target.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }

    private static float rubberBand(float excess, float limit) {
        if (excess <= 0f) return 0f;
        return limit * (1f - 1f / (excess / limit + 1f));
    }

    /** Pill slot past either end, resistant like pulling a rubber band. */
    private float rubberVisualSlot(float raw) {
        if (raw < 0f) return -rubberBand(-raw, 0.35f);
        if (raw > 2f) return 2f + rubberBand(raw - 2f, 0.35f);
        return raw;
    }

    /** Springy press lift: the pill grows a little and its shadow deepens. */
    private void setNavPressed(boolean pressed) {
        if (navIndicator == null || navPressed == pressed) return;
        navPressed = pressed;
        navIndicator.animate().cancel();
        if (pressed) {
            navIndicator.animate()
                    .scaleX(1.08f).scaleY(1.08f).translationZ(dp(8))
                    .setDuration(150)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        } else {
            navIndicator.animate()
                    .scaleX(1f).scaleY(1f).translationZ(0f)
                    .setDuration(230)
                    .setInterpolator(new OvershootInterpolator(1.5f))
                    .start();
        }
    }

    /**
     * Step response of an under-damped spring (like SwiftUI's
     * .spring(response: 0.32, dampingFraction: 0.78)). It settles with a
     * small overshoot instead of easing out flat.
     */
    private static final class SpringInterpolator implements Interpolator {
        private final double omega;
        private final double zeta;
        private final double omegaD;
        private final double durationSec;

        SpringInterpolator(float response, float damping, long durationMs) {
            omega = 2.0 * Math.PI / Math.max(0.05f, response);
            zeta = Math.max(0.0001f, damping);
            omegaD = omega * Math.sqrt(Math.max(0.0, 1.0 - zeta * zeta));
            durationSec = durationMs / 1000.0;
        }

        @Override
        public float getInterpolation(float input) {
            if (input >= 1f) return 1f;
            if (input <= 0f) return 0f;
            double t = input * durationSec;
            double decay = Math.exp(-zeta * omega * t);
            double wave = omegaD <= 0.0 ? 1.0
                    : Math.cos(omegaD * t) + (zeta * omega / omegaD) * Math.sin(omegaD * t);
            return (float) (1.0 - decay * wave);
        }
    }

    /** Snaps the pill to a tab with the iOS-style spring. */
    private void snapNavIndicator(float target) {
        if (navIndicator == null) return;
        cancelNavAnim();
        final float start = navSlotPos;
        if (Math.abs(start - target) < 0.0005f) {
            placeNavIndicator(target);
            return;
        }
        final ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(560L);
        anim.setInterpolator(new SpringInterpolator(0.32f, 0.78f, 560L));
        anim.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            placeNavIndicator(start + (target - start) * f);
        });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (navIndicatorAnim != animation) return;
                navIndicatorAnim = null;
                placeNavIndicator(target);
            }
            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                if (navIndicatorAnim == animation) navIndicatorAnim = null;
            }
        });
        navIndicatorAnim = anim;
        anim.start();
    }

    /** Places the pill at a continuous tab position so it follows a swipe. */
    private void placeNavIndicator(float slotPos) {
        if (navIndicator == null) return;
        // Rubber-band overshoot from the spring may pass the ends a touch.
        if (slotPos < -0.35f) slotPos = -0.35f;
        if (slotPos > 2.35f) slotPos = 2.35f;
        navSlotPos = slotPos;
        View first = navItemForSlot(0);
        View last = navItemForSlot(2);
        if (first == null || last == null || first.getWidth() <= 0
                || first.getHeight() <= 0 || last.getWidth() <= 0) {
            // Not measured yet: the nav layout listener places it after layout.
            return;
        }
        float x;
        float w;
        View topRef;
        if (slotPos <= 0f) {
            topRef = first;
            w = first.getWidth();
            x = first.getLeft() + slotPos * w;
        } else if (slotPos >= 2f) {
            topRef = last;
            w = last.getWidth();
            x = last.getLeft() + (slotPos - 2f) * w;
        } else {
            int s0 = (int) Math.floor(slotPos);
            int s1 = Math.min(2, s0 + 1);
            float f = Math.max(0f, Math.min(1f, slotPos - s0));
            View a = navItemForSlot(s0);
            View b = navItemForSlot(s1);
            if (a == null || b == null || a.getWidth() <= 0 || b.getWidth() <= 0) return;
            topRef = a;
            x = a.getLeft() + (b.getLeft() - a.getLeft()) * f;
            w = a.getWidth() + (b.getWidth() - a.getWidth()) * f;
        }
        // Fade while travelling: the pill softens and stretches slightly
        // halfway between two tabs, then sharpens again as it lands.
        float mid = Math.min(1f, Math.abs(slotPos - Math.round(slotPos)) * 2f);
        int extra = Math.round(dp(14) * mid);
        int iw = Math.max(1, Math.round(w)) + extra;
        int top = topRef.getTop();
        int ih = topRef.getHeight();
        ViewGroup.LayoutParams raw = navIndicator.getLayoutParams();
        if (!(raw instanceof FrameLayout.LayoutParams)) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) raw;
        boolean changed = false;
        if (lp.width != iw) { lp.width = iw; changed = true; }
        if (lp.height != ih) { lp.height = ih; changed = true; }
        if (lp.topMargin != top) { lp.topMargin = top; changed = true; }
        if (changed) navIndicator.setLayoutParams(lp);
        navIndicator.setTranslationX(x - extra / 2f);
        navIndicator.setAlpha(1f - 0.52f * mid);
        // Icons and labels crossfade between faint and active while the pill
        // passes them, so the switch follows the gesture instead of jumping.
        for (int s = 0; s <= 2; s++) {
            float act = 1f - Math.min(1f, Math.abs(slotPos - s));
            act = act * act * (3f - 2f * act);
            int color = blendNavigationColor(FAINT, TEXT, act);
            View item = navItemForSlot(s);
            if (item instanceof LinearLayout
                    && ((LinearLayout) item).getChildCount() >= 2) {
                LinearLayout row = (LinearLayout) item;
                if (row.getChildAt(0) instanceof ImageView) {
                    ((ImageView) row.getChildAt(0)).setColorFilter(color);
                }
                if (row.getChildAt(1) instanceof TextView) {
                    ((TextView) row.getChildAt(1)).setTextColor(color);
                }
            }
        }
        navIndicatorReady = true;
    }

    private static int blendNavigationColor(int from, int to, float t) {
        if (t <= 0f) return from;
        if (t >= 1f) return to;
        int a = (int) (Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * t);
        int r = (int) (Color.red(from) + (Color.red(to) - Color.red(from)) * t);
        int g = (int) (Color.green(from) + (Color.green(to) - Color.green(from)) * t);
        int b = (int) (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t);
        return Color.argb(a, r, g, b);
    }

    /** Slides the active pill behind the picked navigation item. */
    private void updateNavIndicator(int index, boolean animate) {
        if (navIndicator == null) return;
        float target = slotForScreen(index);
        cancelNavAnim();
        if (!animate || !navIndicatorReady) {
            placeNavIndicator(target);
            return;
        }
        if (Math.abs(navSlotPos - target) < 0.001f) {
            pulseNavIndicator();
            return;
        }
        snapNavIndicator(target);
    }

    private void pulseNavIndicator() {
        if (navIndicator == null) return;
        navIndicator.animate().cancel();
        navIndicator.setTranslationZ(0f);
        navIndicator.setScaleX(1f);
        navIndicator.setScaleY(1f);
        navIndicator.animate()
                .scaleX(1.05f).scaleY(1.05f).alpha(0.55f).setDuration(95)
                .withEndAction(() -> {
                    if (navIndicator != null) {
                        navIndicator.animate().scaleX(1f).scaleY(1f).alpha(1f)
                                .setDuration(190).start();
                    }
                })
                .start();
    }

    // ---------- Swipe between the three screens ----------

    /** Horizontal swipe started on the floating bottom bar itself. */
    private boolean navTouchIntercept(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (navVelocity != null) {
                    navVelocity.recycle();
                    navVelocity = null;
                }
                navDownX = ev.getX();
                navDownY = ev.getY();
                navTouchDragging = false;
                navPillDragging = false;
                navTouchTracking = true;
                navVelocity = VelocityTracker.obtain();
                navVelocity.addMovement(ev);
                return false;
            case MotionEvent.ACTION_MOVE: {
                if (navTouchDragging) return true;
                if (!navTouchTracking) return false;
                // Holding "Record" starts the quick-record overlay and its
                // slide; leave every move of that gesture to the nav item.
                if (quickHoldActive) return false;
                if (pagerAnim != null && pagerAnim.isRunning()) return false;
                if (navVelocity != null) navVelocity.addMovement(ev);
                float dx = ev.getX() - navDownX;
                float dy = ev.getY() - navDownY;
                if (pagerTouchSlop <= 0) {
                    pagerTouchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
                }
                if (Math.abs(dx) > pagerTouchSlop && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                    // Grab the pill itself: it moves in the direction of the
                    // finger (drag right = toward the tab on the right), with
                    // rubber-band resistance past the first or last tab. The
                    // page switches to the nearest tab when released.
                    cancelNavAnim();
                    navPillBaseSlot = slotForScreen(screen);
                    navPillTabWidth = navRecord != null && navRecord.getWidth() > 0
                            ? navRecord.getWidth() : dp(112);
                    navPillRawSlot = navPillBaseSlot + dx / navPillTabWidth;
                    navTouchDragging = true;
                    navPillDragging = true;
                    navLastTickSlot = navPillBaseSlot;
                    placeNavIndicator(rubberVisualSlot(navPillRawSlot));
                    return true;
                }
                return false;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (!navTouchDragging) {
                    navTouchTracking = false;
                    if (navVelocity != null) {
                        navVelocity.recycle();
                        navVelocity = null;
                    }
                }
                return false;
            default:
                return false;
        }
    }

    private boolean navTouchEvent(MotionEvent ev) {
        if (!navTouchDragging) return false;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_MOVE: {
                if (navVelocity != null) navVelocity.addMovement(ev);
                if (navPillDragging) {
                    float dx = ev.getX() - navDownX;
                    navPillRawSlot = navPillBaseSlot + dx / Math.max(1f, navPillTabWidth);
                    placeNavIndicator(rubberVisualSlot(navPillRawSlot));
                    float clamped = Math.max(0f, Math.min(2f, navPillRawSlot));
                    int nearest = Math.round(clamped);
                    if (nearest != navLastTickSlot) {
                        navLastTickSlot = nearest;
                        lightHaptic();
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                boolean cancelled = ev.getActionMasked() == MotionEvent.ACTION_CANCEL;
                if (navVelocity != null) {
                    navVelocity.recycle();
                    navVelocity = null;
                }
                navTouchDragging = false;
                navPillDragging = false;
                navTouchTracking = false;
                if (cancelled) {
                    navLastTickSlot = -1;
                    snapNavIndicator(slotForScreen(screen));
                    return true;
                }
                float clamped = Math.max(0f, Math.min(2f, navPillRawSlot));
                int nearest = Math.round(clamped);
                int targetScreen = screenForSlot(nearest);
                int baseSlot = slotForScreen(screen);
                boolean crossed = navLastTickSlot != nearest;
                navLastTickSlot = -1;
                if (targetScreen != screen) {
                    showScreen(targetScreen, crossed);
                } else {
                    snapNavIndicator(baseSlot);
                }
                return true;
            }
            default:
                return true;
        }
    }

    private boolean pagerInterceptTouch(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (pagerVelocity != null) {
                    pagerVelocity.recycle();
                    pagerVelocity = null;
                }
                pagerDownX = ev.getX();
                pagerDownY = ev.getY();
                pagerDragging = false;
                pagerVelocity = VelocityTracker.obtain();
                pagerVelocity.addMovement(ev);
                return false;
            case MotionEvent.ACTION_MOVE: {
                if (pagerDragging) return true;
                if (pagerAnim != null && pagerAnim.isRunning()) return false;
                float dx = ev.getX() - pagerDownX;
                float dy = ev.getY() - pagerDownY;
                if (pagerTouchSlop <= 0) {
                    pagerTouchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
                }
                if (Math.abs(dx) > pagerTouchSlop && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                    int curSlot = slotForScreen(screen);
                    int dir = dx < 0 ? 1 : -1;
                    int neighborSlot = curSlot + dir;
                    if (neighborSlot >= 0 && neighborSlot <= 2 && startPagerDrag(dir, dx)) {
                        pagerDragging = true;
                        if (pagerVelocity != null) pagerVelocity.addMovement(ev);
                        return true;
                    }
                }
                return false;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (pagerVelocity != null) {
                    pagerVelocity.recycle();
                    pagerVelocity = null;
                }
                return false;
            default:
                return false;
        }
    }

    private boolean startPagerDrag(int dir, float dx) {
        int curSlot = slotForScreen(screen);
        int neighborSlot = curSlot + dir;
        if (neighborSlot < 0 || neighborSlot > 2) return false;
        int targetScreen = screenForSlot(neighborSlot);
        ensureScreenBuilt(targetScreen);
        View cur = screenView(screen);
        View next = screenView(targetScreen);
        if (cur == null || next == null) return false;
        int width = cur.getWidth();
        if (width <= 0 && contentArea != null) width = contentArea.getWidth();
        if (width <= 0) return false;
        cancelPagerAnim();
        cancelNavAnim();
        resetScreenViews();
        for (View view : new View[]{homeScroll, settingsScroll, recordingsScroll}) {
            if (view != null && view != cur && view != next) view.setVisibility(View.GONE);
        }
        pagerDir = dir;
        pagerWidth = width;
        pagerNeighborScreen = targetScreen;
        pagerDragView = cur;
        pagerNeighborView = next;
        navLastTickSlot = curSlot;
        cur.setVisibility(View.VISIBLE);
        next.setVisibility(View.VISIBLE);
        next.bringToFront();
        cur.setTranslationX(0f);
        next.setTranslationX(dir * width);
        applyPagerDrag(dx);
        return true;
    }

    private void applyPagerDrag(float dx) {
        if (pagerDragView == null || pagerNeighborView == null || pagerWidth <= 0) return;
        float w = pagerWidth;
        if (pagerDir > 0) dx = Math.max(-w, Math.min(0f, dx));
        else dx = Math.max(0f, Math.min(w, dx));
        pagerDragView.setTranslationX(dx);
        pagerNeighborView.setTranslationX(dx + pagerDir * w);
        float slotPos = slotForScreen(screen) - dx / w;
        placeNavIndicator(slotPos);
    }

    private boolean pagerHandleTouch(MotionEvent ev) {
        if (!pagerDragging) return false;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (pagerVelocity != null) pagerVelocity.addMovement(ev);
                applyPagerDrag(ev.getX() - pagerDownX);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                boolean cancelled = ev.getActionMasked() == MotionEvent.ACTION_CANCEL;
                float dx = ev.getX() - pagerDownX;
                float vx = 0f;
                if (pagerVelocity != null) {
                    pagerVelocity.addMovement(ev);
                    pagerVelocity.computeCurrentVelocity(1000);
                    vx = pagerVelocity.getXVelocity();
                    pagerVelocity.recycle();
                    pagerVelocity = null;
                }
                settlePager(cancelled, dx, vx);
                return true;
            }
            default:
                return true;
        }
    }

    private void settlePager(boolean cancelled, float dx, float vx) {
        if (pagerDragView == null || pagerNeighborView == null || pagerWidth <= 0) {
            pagerDragging = false;
            pagerDragView = null;
            pagerNeighborView = null;
            pagerNeighborScreen = -1;
            navLastTickSlot = -1;
            return;
        }
        pagerDragging = false;
        final int curSlot = slotForScreen(screen);
        final float w = pagerWidth;
        float dxClamped;
        if (pagerDir > 0) dxClamped = Math.max(-w, Math.min(0f, dx));
        else dxClamped = Math.max(0f, Math.min(w, dx));
        float absDx = Math.abs(dxClamped);
        boolean fling = !cancelled && Math.abs(vx) > dp(360)
                && Math.signum(vx) == Math.signum(dxClamped)
                && absDx > w * 0.06f;
        final boolean commit = !cancelled && pagerNeighborScreen >= 0
                && (absDx > w * 0.27f || fling);
        final int targetScreen = commit ? pagerNeighborScreen : screen;
        final float startCur = pagerDragView.getTranslationX();
        final float startNext = pagerNeighborView.getTranslationX();
        final float finalCur = commit ? -pagerDir * w : 0f;
        final float finalNext = commit ? 0f : pagerDir * w;
        final float finalSlot = commit ? slotForScreen(targetScreen) : curSlot;
        final View curView = pagerDragView;
        final View nextView = pagerNeighborView;
        float remaining = Math.abs(finalCur - startCur) / w;
        long duration = (long) Math.max(170, Math.min(340, 170 + 190 * remaining));
        cancelPagerAnim();
        // The pill follows its own spring with the slight overshoot; the pages
        // keep their smooth ease so no gap opens up behind them.
        snapNavIndicator(finalSlot);
        if (commit && navLastTickSlot != finalSlot) lightHaptic();
        navLastTickSlot = -1;
        final ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(duration);
        anim.setInterpolator(new android.view.animation.PathInterpolator(0.2f, 0.85f, 0.25f, 1f));
        anim.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            curView.setTranslationX(startCur + (finalCur - startCur) * f);
            nextView.setTranslationX(startNext + (finalNext - startNext) * f);
        });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (pagerAnim != animation) return;
                pagerAnim = null;
                pagerSettling = false;
                curView.setAlpha(1f);
                curView.setTranslationX(0f);
                nextView.setAlpha(1f);
                nextView.setTranslationX(0f);
                if (navIndicatorAnim == null) placeNavIndicator(finalSlot);
                if (commit) {
                    curView.setVisibility(View.GONE);
                    nextView.setVisibility(View.VISIBLE);
                    screen = targetScreen;
                    refreshScreenChrome(targetScreen);
                } else {
                    nextView.setVisibility(View.GONE);
                    curView.setVisibility(View.VISIBLE);
                }
                pagerDragView = null;
                pagerNeighborView = null;
                pagerNeighborScreen = -1;
            }
            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                if (pagerAnim == animation) pagerAnim = null;
            }
        });
        pagerAnim = anim;
        pagerSettling = true;
        anim.start();
    }

    private final class PagerArea extends FrameLayout {
        private float downX;
        private float downY;
        private boolean absorbingSwipe;
        private boolean touchInHorizontalScroll;

        PagerArea(Context context) { super(context); }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            // Screens change only from the bottom bar. A horizontal drag on
            // the content is swallowed here (so it cannot end as a row click)
            // but it never moves the pages; sideways scrollers keep working.
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = ev.getX();
                    downY = ev.getY();
                    absorbingSwipe = false;
                    View hit = deepChildAt(this, ev.getX(), ev.getY());
                    touchInHorizontalScroll = hit != null && insideHorizontalScroll(hit);
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (!touchInHorizontalScroll && !absorbingSwipe) {
                        if (pagerTouchSlop <= 0) {
                            pagerTouchSlop = ViewConfiguration.get(getContext())
                                    .getScaledTouchSlop();
                        }
                        float dx = Math.abs(ev.getX() - downX);
                        float dy = Math.abs(ev.getY() - downY);
                        if (dx > pagerTouchSlop && dx > dy * 1.2f) {
                            absorbingSwipe = true;
                            return true;
                        }
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    absorbingSwipe = false;
                    touchInHorizontalScroll = false;
                    break;
            }
            return super.onInterceptTouchEvent(ev);
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            if (absorbingSwipe) {
                int action = ev.getActionMasked();
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    absorbingSwipe = false;
                }
                return true;
            }
            return super.onTouchEvent(ev);
        }

        private View deepChildAt(ViewGroup parent, float x, float y) {
            for (int i = parent.getChildCount() - 1; i >= 0; i--) {
                View child = parent.getChildAt(i);
                if (child.getVisibility() != View.VISIBLE) continue;
                float cx = x - child.getLeft() + parent.getScrollX();
                float cy = y - child.getTop() + parent.getScrollY();
                if (cx >= 0 && cx < child.getWidth() && cy >= 0 && cy < child.getHeight()) {
                    if (child instanceof ViewGroup) {
                        View deeper = deepChildAt((ViewGroup) child, cx, cy);
                        if (deeper != null) return deeper;
                    }
                    return child;
                }
            }
            return null;
        }

        private boolean insideHorizontalScroll(View view) {
            View current = view;
            while (current != null && current != this) {
                if (current instanceof HorizontalScrollView) return true;
                if (!(current.getParent() instanceof View)) break;
                current = (View) current.getParent();
            }
            return false;
        }
    }

    private void styleNavItem(LinearLayout item, ImageView icon, TextView label, boolean active) {
        // The sliding pill behind the item draws the active background.
        item.setBackground(null);
        int color = active ? TEXT : FAINT;
        icon.setColorFilter(color);
        label.setTextColor(color);
        label.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        icon.animate().cancel();
        label.animate().cancel();
        if (active) {
            // The picked tab's icon pops once, and its label fades in.
            icon.setScaleX(1.22f);
            icon.setScaleY(1.22f);
            icon.animate().scaleX(1f).scaleY(1f).setDuration(260)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(2.4f))
                    .start();
            label.setAlpha(0.35f);
            label.animate().alpha(1f).setDuration(190).start();
        } else {
            icon.setScaleX(1f);
            icon.setScaleY(1f);
            label.setAlpha(1f);
        }
    }

    /** Builds the floating "slide right to record" hint above the nav bar. */
    private void buildQuickStartOverlay() {
        if (rootView == null) return;
        quickStartOverlay = new FrameLayout(this);
        quickStartOverlay.setBackground(round(CARD, 26, BORDER));
        quickStartOverlay.setElevation(dp(10));
        quickStartOverlay.setVisibility(View.GONE);
        quickStartOverlay.setAlpha(0f);

        quickStartFill = new View(this);
        quickStartFill.setBackground(round(RED, 26, 0));
        quickStartFill.setAlpha(0.20f);
        quickStartOverlay.addView(quickStartFill,
                new FrameLayout.LayoutParams(0, MATCH, Gravity.START));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setGravity(Gravity.CENTER);
        content.setPadding(dp(18), 0, dp(18), 0);

        quickStartIcon = new ImageView(this);
        quickStartIcon.setImageResource(R.drawable.ic_record);
        quickStartIcon.setColorFilter(RED);
        content.addView(quickStartIcon, new LinearLayout.LayoutParams(dp(18), dp(18)));

        quickStartLabel = label(getString(R.string.quick_slide_hint), 14, TEXT, true);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        labelParams.setMargins(dp(10), 0, 0, 0);
        content.addView(quickStartLabel, labelParams);
        quickStartOverlay.addView(content, new FrameLayout.LayoutParams(MATCH, MATCH));

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                dp(264), dp(52), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        rootView.addView(quickStartOverlay, params);
    }

    /**
     * Hold the Record icon in the bottom bar and slide right: once the red
     * fill reaches the end and the finger lifts, recording starts right away
     * with the countdown skipped.
     */
    private void setupQuickRecordGesture() {
        if (navRecord == null) return;
        final int touchSlop = android.view.ViewConfiguration.get(this).getScaledTouchSlop();
        // Half the old drag: a short slide right is enough to arm quick record.
        final float threshold = Math.max(dp(48), dp(66));
        navRecord.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN: {
                    cancelQuickHold();
                    quickHoldActive = false;
                    quickArmed = false;
                    quickDownX = event.getRawX();
                    quickDownY = event.getRawY();
                    v.animate().cancel();
                    v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(80)
                            .setInterpolator(new android.view.animation.DecelerateInterpolator())
                            .start();
                    final View target = v;
                    quickHoldRunnable = () -> {
                        quickHoldRunnable = null;
                        if (RecorderService.isRecording || RecorderService.isStarting()
                                || uiStartPending || updateDownloading) return;
                        quickHoldActive = true;
                        quickArmed = false;
                        // The held tab pops up with a spring while the overlay
                        // lifts out above it and the pill keeps its deep shadow.
                        target.animate().cancel();
                        target.animate().scaleX(1.06f).scaleY(1.06f)
                                .setDuration(190)
                                .setInterpolator(new OvershootInterpolator(2.2f))
                                .start();
                        showQuickStartOverlay();
                        target.performHapticFeedback(
                                android.view.HapticFeedbackConstants.LONG_PRESS);
                    };
                    handler.postDelayed(quickHoldRunnable, 320);
                    return true;
                }
                case android.view.MotionEvent.ACTION_MOVE: {
                    float dx = event.getRawX() - quickDownX;
                    float dy = event.getRawY() - quickDownY;
                    if (!quickHoldActive) {
                        if (quickHoldRunnable != null && Math.hypot(dx, dy) > touchSlop) {
                            handler.removeCallbacks(quickHoldRunnable);
                            quickHoldRunnable = null;
                            v.animate().cancel();
                            v.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
                        }
                        return true;
                    }
                    float progress = Math.max(0f, Math.min(1f, dx / threshold));
                    updateQuickStartOverlay(progress);
                    boolean armed = progress >= 1f;
                    if (armed != quickArmed) {
                        quickArmed = armed;
                        int haptic = armed
                                ? (Build.VERSION.SDK_INT >= 30
                                ? android.view.HapticFeedbackConstants.CONFIRM
                                : android.view.HapticFeedbackConstants.LONG_PRESS)
                                : android.view.HapticFeedbackConstants.CLOCK_TICK;
                        v.performHapticFeedback(haptic);
                    }
                    return true;
                }
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL: {
                    boolean wasHold = quickHoldActive;
                    boolean wasArmed = quickArmed;
                    float dx = event.getRawX() - quickDownX;
                    boolean up = event.getActionMasked()
                            == android.view.MotionEvent.ACTION_UP;
                    cancelQuickHold();
                    quickHoldActive = false;
                    quickArmed = false;
                    v.setPressed(false);
                    v.animate().cancel();
                    v.animate().scaleX(1f).scaleY(1f).setDuration(170)
                            .setInterpolator(new android.view.animation.OvershootInterpolator(1.6f))
                            .start();
                    if (wasHold) {
                        hideQuickStartOverlay();
                        if (up && wasArmed) {
                            triggerQuickRecord();
                        } else if (up && dx > threshold * 0.25f) {
                            Toast.makeText(this, R.string.quick_slide_short,
                                    Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        hideQuickStartOverlay();
                        if (up) v.performClick();
                    }
                    return true;
                }
                default:
                    return true;
            }
        });
    }

    private void cancelQuickHold() {
        if (quickHoldRunnable != null) {
            handler.removeCallbacks(quickHoldRunnable);
            quickHoldRunnable = null;
        }
    }

    private void dismissQuickGesture() {
        cancelQuickHold();
        quickHoldActive = false;
        quickArmed = false;
        if (quickStartOverlay != null) {
            quickStartOverlay.animate().cancel();
            quickStartOverlay.setVisibility(View.GONE);
            quickStartOverlay.setAlpha(0f);
        }
        resetNavRecordVisual();
    }

    private void showQuickStartOverlay() {
        if (quickStartOverlay == null) return;
        quickOverlayArmed = false;
        quickStartOverlay.animate().cancel();
        quickStartOverlay.setVisibility(View.VISIBLE);
        quickStartOverlay.setAlpha(0f);
        quickStartOverlay.setTranslationY(dp(14));
        quickStartOverlay.setTranslationX(0f);
        quickStartOverlay.setTranslationZ(0f);
        quickStartOverlay.setScaleX(0.86f);
        quickStartOverlay.setScaleY(0.86f);
        updateQuickStartOverlay(0f);
        // Springs up out of the bar with a deeper shadow, like a held control.
        quickStartOverlay.animate()
                .alpha(1f).translationY(0f)
                .scaleX(1f).scaleY(1f)
                .setDuration(280)
                .setInterpolator(new OvershootInterpolator(2.0f))
                .start();
    }

    private void updateQuickStartOverlay(float progress) {
        if (quickStartOverlay == null || quickStartFill == null) return;
        int width = quickStartOverlay.getWidth();
        if (width <= 0) width = dp(264);
        ViewGroup.LayoutParams raw = quickStartFill.getLayoutParams();
        int fillWidth = Math.round(width * progress);
        if (raw.width != fillWidth) {
            raw.width = fillWidth;
            quickStartFill.setLayoutParams(raw);
        }
        quickStartFill.setAlpha(0.18f + 0.20f * progress);
        // The overlay itself leans toward the finger and lifts as it fills.
        quickStartOverlay.setTranslationX(dp(8) * progress);
        quickStartOverlay.setTranslationZ(dp(6) * progress);

        boolean armed = progress >= 1f;
        if (armed != quickOverlayArmed) {
            quickOverlayArmed = armed;
            quickStartOverlay.animate().cancel();
            quickStartOverlay.setAlpha(1f);
            quickStartOverlay.setTranslationY(0f);
            quickStartOverlay.animate()
                    .scaleX(armed ? 1.04f : 1f).scaleY(armed ? 1.04f : 1f)
                    .setDuration(armed ? 120 : 170)
                    .setInterpolator(armed ? new OvershootInterpolator(2.4f)
                            : new DecelerateInterpolator())
                    .start();
        }
        int textRes = armed ? R.string.quick_slide_armed : R.string.quick_slide_hint;
        String text = getString(textRes);
        if (quickStartLabel != null && !text.contentEquals(quickStartLabel.getText())) {
            quickStartLabel.setText(text);
            quickStartLabel.setTextColor(armed ? RED : TEXT);
            quickStartLabel.animate().cancel();
            quickStartLabel.setScaleX(1f);
            quickStartLabel.setScaleY(1f);
            if (armed) {
                quickStartLabel.animate().scaleX(1.05f).scaleY(1.05f).setDuration(120)
                        .withEndAction(() -> quickStartLabel.animate()
                                .scaleX(1f).scaleY(1f).setDuration(160).start())
                        .start();
            }
        }
        if (navRecordIcon != null) {
            int base = screen == 0 ? TEXT : FAINT;
            navRecordIcon.setColorFilter(blendColor(base, RED, progress));
            navRecordLabel.setTextColor(blendColor(base, RED, progress));
            navRecordIcon.setScaleX(1f + 0.22f * progress);
            navRecordIcon.setScaleY(1f + 0.22f * progress);
        }
    }

    private void hideQuickStartOverlay() {
        if (quickStartOverlay != null) {
            quickStartOverlay.animate().cancel();
            quickStartOverlay.animate().alpha(0f).translationY(dp(8)).setDuration(140)
                    .withEndAction(() -> {
                        if (quickStartOverlay != null && !quickHoldActive) {
                            quickStartOverlay.setVisibility(View.GONE);
                            quickStartOverlay.setTranslationX(0f);
                            quickStartOverlay.setTranslationZ(0f);
                            quickStartOverlay.setScaleX(1f);
                            quickStartOverlay.setScaleY(1f);
                        }
                    }).start();
        }
        quickOverlayArmed = false;
        if (quickStartFill != null) {
            ViewGroup.LayoutParams raw = quickStartFill.getLayoutParams();
            raw.width = 0;
            quickStartFill.setLayoutParams(raw);
        }
        resetNavRecordVisual();
    }

    private void resetNavRecordVisual() {
        if (navRecordIcon == null) return;
        int color = screen == 0 ? TEXT : FAINT;
        navRecordIcon.setColorFilter(color);
        if (navRecordLabel != null) navRecordLabel.setTextColor(color);
        navRecordIcon.setScaleX(1f);
        navRecordIcon.setScaleY(1f);
    }

    private void triggerQuickRecord() {
        if (RecorderService.isBusy() || uiStartPending) return;
        showScreen(0);
        quickStartPending = true;
        beginStart(true);
    }

    private static int blendColor(int from, int to, float fraction) {
        float f = Math.max(0f, Math.min(1f, fraction));
        int a = (int) (Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * f);
        int r = (int) (Color.red(from) + (Color.red(to) - Color.red(from)) * f);
        int g = (int) (Color.green(from) + (Color.green(to) - Color.green(from)) * f);
        int b = (int) (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * f);
        return Color.argb(a, r, g, b);
    }

    private LinearLayout navItem(int iconRes, String text) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.HORIZONTAL);
        item.setGravity(Gravity.CENTER);
        item.setClickable(true);
        item.setFocusable(true);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(FAINT);
        item.addView(icon, new LinearLayout.LayoutParams(dp(22), dp(22)));

        TextView label = label(text, 14, FAINT, false);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        labelParams.setMargins(dp(8), 0, 0, 0);
        item.addView(label, labelParams);
        pressEffect(item);
        return item;
    }

    private ImageView iconButton(int iconRes, int tint) {
        ImageView view = new ImageView(this);
        view.setImageResource(iconRes);
        view.setColorFilter(tint);
        view.setPadding(dp(9), dp(9), dp(9), dp(9));
        view.setClickable(true);
        view.setFocusable(true);
        view.setBackground(round(0x00000000, 20, 0));
        return view;
    }

    /** Flat white card for a day's recordings: 16dp corners, 1px border, no lift. */
    private LinearLayout recordingCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(CARD, 16, BORDER));
        card.setPadding(dp(14), dp(2), dp(8), dp(2));
        card.setElevation(0);
        return card;
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(CARD, 16, BORDER));
        card.setPadding(dp(16), dp(2), dp(16), dp(2));
        // Flat white card with a hairline border, like the settings mock-up.
        card.setElevation(0);
        return card;
    }

    /** A permission row with a small status badge on the right when granted. */
    private TextView addPermissionRow(LinearLayout parent, int iconRes, int nameRes,
                                      Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(14), 0, dp(14));

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(MUTED);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(18), dp(18));
        iconParams.setMargins(0, 0, dp(12), 0);
        row.addView(icon, iconParams);

        TextView nameView = label(getString(nameRes), 14, TEXT, false);
        row.addView(nameView, new LinearLayout.LayoutParams(0, WRAP, 1f));

        final TextView statusView = label("", 13, MUTED, false);
        statusView.setGravity(Gravity.END);
        statusView.setMaxLines(2);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        statusParams.setMargins(dp(10), 0, 0, 0);
        row.addView(statusView, statusParams);

        if (onClick != null) {
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> onClick.run());
        }
        parent.addView(row, lp(MATCH, WRAP, 0, 0, 0, 0));
        registerSettingsEntry(nameRes, row);
        return statusView;
    }

    /** Granted permissions show a small gray badge; otherwise a quiet status. */
    private void setPermissionValue(TextView view, boolean granted,
                                    int grantedRes, int notGrantedRes) {
        if (view == null) return;
        view.setText(granted ? grantedRes : notGrantedRes);
        if (granted) {
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
            view.setTextColor(MUTED);
            view.setBackground(round(NAV_ACTIVE, 6, 0));
            int padH = dp(8);
            int padV = dp(3);
            if (view.getPaddingLeft() != padH || view.getPaddingTop() != padV) {
                view.setPadding(padH, padV, padH, padV);
            }
        } else {
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(13));
            view.setTextColor(MUTED);
            view.setBackground(null);
            if (view.getPaddingLeft() != 0 || view.getPaddingTop() != 0) {
                view.setPadding(0, 0, 0, 0);
            }
        }
    }

    private TextView addRow(LinearLayout parent, int iconRes, int nameRes, String value,
                            boolean chevron, Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(14), 0, dp(14));

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(MUTED);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(18), dp(18));
        iconParams.setMargins(0, 0, dp(12), 0);
        row.addView(icon, iconParams);

        TextView nameView = label(getString(nameRes), 14, TEXT, false);
        row.addView(nameView, new LinearLayout.LayoutParams(WRAP, WRAP));

        TextView valueView = label(value, 14, MUTED, false);
        valueView.setGravity(Gravity.END);
        // Long values (Vietnamese "Mượt · giới hạn 60 fps", folder paths) wrap
        // instead of being cut off.
        valueView.setMaxLines(2);
        valueView.setEllipsize(null);
        LinearLayout.LayoutParams valueParams =
                new LinearLayout.LayoutParams(0, WRAP, 1f);
        valueParams.setMargins(dp(12), 0, 0, 0);
        row.addView(valueView, valueParams);

        if (chevron) {
            ImageView chevronView = new ImageView(this);
            chevronView.setImageResource(R.drawable.ic_chevron);
            chevronView.setColorFilter(FAINT);
            LinearLayout.LayoutParams chevronParams =
                    new LinearLayout.LayoutParams(dp(18), dp(18));
            chevronParams.setMargins(dp(4), 0, 0, 0);
            row.addView(chevronView, chevronParams);
        }

        if (onClick != null) {
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> {
                toggleHintForRow(v);
                onClick.run();
            });
        }

        parent.addView(row, lp(MATCH, WRAP, 0, 0, 0, 0));
        registerSettingsEntry(nameRes, row);
        return valueView;
    }

    /** Quality row with the estimated size per minute as a second line. */
    private TextView addBitrateRow(LinearLayout parent, int iconRes, int nameRes,
                                   Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(11), 0, dp(11));

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(MUTED);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(18), dp(18));
        iconParams.setMargins(0, 0, dp(12), 0);
        row.addView(icon, iconParams);

        TextView nameView = label(getString(nameRes), 14, TEXT, false);
        row.addView(nameView, new LinearLayout.LayoutParams(WRAP, WRAP));

        LinearLayout valueColumn = new LinearLayout(this);
        valueColumn.setOrientation(LinearLayout.VERTICAL);
        valueColumn.setGravity(Gravity.END);
        LinearLayout.LayoutParams columnParams = new LinearLayout.LayoutParams(0, WRAP, 1f);
        columnParams.setMargins(dp(12), 0, 0, 0);
        row.addView(valueColumn, columnParams);

        TextView valueView = label("", 14, MUTED, false);
        valueView.setGravity(Gravity.END);
        valueView.setMaxLines(1);
        valueColumn.addView(valueView, new LinearLayout.LayoutParams(WRAP, WRAP));

        bitrateSubView = label("", 11, FAINT, false);
        bitrateSubView.setGravity(Gravity.END);
        bitrateSubView.setMaxLines(1);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        subParams.setMargins(0, dp(2), 0, 0);
        valueColumn.addView(bitrateSubView, subParams);

        ImageView chevronView = new ImageView(this);
        chevronView.setImageResource(R.drawable.ic_chevron);
        chevronView.setColorFilter(FAINT);
        LinearLayout.LayoutParams chevronParams = new LinearLayout.LayoutParams(dp(18), dp(18));
        chevronParams.setMargins(dp(4), 0, 0, 0);
        row.addView(chevronView, chevronParams);

        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> {
            toggleHintForRow(v);
            onClick.run();
        });
        parent.addView(row, lp(MATCH, WRAP, 0, 0, 0, 0));
        registerSettingsEntry(nameRes, row);
        return valueView;
    }

    /** Row whose value is a status pill on the right (Shizuku connection). */
    private TextView addStatusRow(LinearLayout parent, int iconRes, int nameRes,
                                  Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(14), 0, dp(14));

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(MUTED);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(18), dp(18));
        iconParams.setMargins(0, 0, dp(12), 0);
        row.addView(icon, iconParams);

        TextView nameView = label(getString(nameRes), 14, TEXT, false);
        row.addView(nameView, new LinearLayout.LayoutParams(0, WRAP, 1f));

        TextView statusView = label("", 11, MUTED, false);
        statusView.setGravity(Gravity.CENTER);
        statusView.setSingleLine(true);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        statusParams.setMargins(dp(10), 0, 0, 0);
        row.addView(statusView, statusParams);

        ImageView chevronView = new ImageView(this);
        chevronView.setImageResource(R.drawable.ic_chevron);
        chevronView.setColorFilter(FAINT);
        LinearLayout.LayoutParams chevronParams = new LinearLayout.LayoutParams(dp(18), dp(18));
        chevronParams.setMargins(dp(4), 0, 0, 0);
        row.addView(chevronView, chevronParams);

        if (onClick != null) {
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> {
                toggleHintForRow(v);
                onClick.run();
            });
        }
        parent.addView(row, lp(MATCH, WRAP, 0, 0, 0, 0));
        registerSettingsEntry(nameRes, row);
        return statusView;
    }

    /** A row whose option is on/off, with an iOS-style shadcn switch. */
    private ShadcnSwitch addSwitchRow(LinearLayout parent, int iconRes, int nameRes,
                                      boolean checked,
                                      ShadcnSwitch.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(14), 0, dp(14));

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(MUTED);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(18), dp(18));
        iconParams.setMargins(0, 0, dp(12), 0);
        row.addView(icon, iconParams);

        TextView nameView = label(getString(nameRes), 14, TEXT, false);
        row.addView(nameView, new LinearLayout.LayoutParams(0, WRAP, 1f));

        ShadcnSwitch toggle = new ShadcnSwitch(this, lightTheme);
        toggle.setChecked(checked, false);
        toggle.setOnCheckedChangeListener(listener);
        LinearLayout.LayoutParams switchParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        switchParams.setMargins(dp(12), 0, 0, 0);
        row.addView(toggle, switchParams);

        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> {
            toggleHintForRow(v);
            toggle.performClick();
        });
        parent.addView(row, lp(MATCH, WRAP, 0, 0, 0, 0));
        registerSettingsEntry(nameRes, row);
        return toggle;
    }

    private void divider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(BORDER);
        parent.addView(line, lp(MATCH, 1, 0, 0, 0, 0));
    }

    /** Folds or unfolds the note that belongs to an option row. */
    private void toggleHintForRow(View row) {
        Runnable toggle = hintToggles.get(row);
        if (toggle != null) toggle.run();
    }

    /**
     * A muted note inside a card, under the option row it belongs to. Tapping
     * the option row or the note folds it away, and tapping the row again
     * brings it back.
     */
    private void addHint(LinearLayout parent, int textRes) {
        final TextView view = label(getString(textRes), 12, FAINT, false);
        view.setLineSpacing(dp(3), 1f);
        view.setPadding(dp(4), dp(8), dp(4), dp(2));
        view.setClickable(true);
        view.setFocusable(true);
        // The note sits below the card of its group and stays folded away
        // when the app opens; tapping the option row brings it up.
        final ViewGroup wrap = parent.getParent() instanceof LinearLayout
                ? (ViewGroup) parent.getParent() : null;
        if (wrap != null) {
            wrap.addView(view, new LinearLayout.LayoutParams(MATCH, WRAP));
        } else {
            parent.addView(view, lp(MATCH, WRAP, 0, 0, 0, 0));
        }

        LinearLayout owner = null;
        for (int i = parent.getChildCount() - 1; i >= 0; i--) {
            View child = parent.getChildAt(i);
            if (child instanceof LinearLayout) {
                owner = (LinearLayout) child;
                break;
            }
        }
        final boolean[] expanded = {false};
        view.setVisibility(View.GONE);
        final ViewGroup animParent = wrap != null ? wrap : parent;
        final Runnable toggle = () -> {
            expanded[0] = !expanded[0];
            try {
                android.transition.AutoTransition transition =
                        new android.transition.AutoTransition();
                transition.setDuration(180);
                android.transition.TransitionManager.beginDelayedTransition(animParent, transition);
            } catch (Exception ignored) { }
            view.setVisibility(expanded[0] ? View.VISIBLE : View.GONE);
        };
        view.setOnClickListener(v -> toggle.run());
        if (owner != null) hintToggles.put(owner, toggle);
    }

    private TextView sectionLabel(int textRes) {
        TextView view = label(getString(textRes), 11, FAINT, true);
        view.setLetterSpacing(0.12f);
        return view;
    }

    private TextView label(CharSequence text, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(size));
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        return view;
    }

    /** Start and stop keep the same button, with the icon that fits it. */
    private void setMainButton(boolean recording) {
        if (mainButton == null) return;
        // A reveal animation or a theme/rotation rebuild can leave the button
        // transparent; it is the main control and must always be visible.
        mainButton.setAlpha(1f);
        mainButton.setTranslationY(0f);
        mainButton.setVisibility(View.VISIBLE);
        boolean changed = mainButton.isSelected() != recording;
        mainButton.setSelected(recording);
        int background = recording ? RED : PRIMARY;
        int foreground = recording ? Color.WHITE : PRIMARY_FG;
        mainButton.setBackground(mainButtonBackground(background));
        mainLabel.setText(recording ? R.string.stop_recording : R.string.start_recording);
        mainLabel.setTextColor(foreground);
        mainIcon.setImageResource(recording ? R.drawable.ic_stop : R.drawable.ic_record);
        // The idle state shows a red record ring on the dark button.
        mainIcon.setColorFilter(recording ? Color.WHITE : RED);
        mainIcon.setAlpha(1f);
        if (!changed) return;
        animateRecordButton(recording);
    }

    private android.graphics.drawable.Drawable ringDrawable(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(16));
        g.setColor(0x00000000);
        g.setStroke(dp(2), color);
        return g;
    }

    private void clearMainButtonBlur() {
        if (mainButtonBlurAnim != null) {
            ValueAnimator a = mainButtonBlurAnim;
            mainButtonBlurAnim = null;
            a.removeAllUpdateListeners();
            a.removeAllListeners();
            a.cancel();
        }
        if (mainButtonBlurView != null) {
            if (Build.VERSION.SDK_INT >= 31) mainButtonBlurView.setRenderEffect(null);
            mainButtonBlurView = null;
        }
    }

    private static void stopAnimator(ValueAnimator a) {
        if (a == null) return;
        a.removeAllUpdateListeners();
        a.removeAllListeners();
        a.cancel();
    }

    /** Stops every running button effect and puts the button back at rest. */
    private void cancelMainButtonFx() {
        stopAnimator(mainButtonAnim);
        stopAnimator(mainIconAnim);
        stopAnimator(mainLabelAnim);
        stopAnimator(ringAnim1);
        stopAnimator(ringAnim2);
        stopAnimator(sheenAnim);
        mainButtonAnim = mainIconAnim = mainLabelAnim = null;
        ringAnim1 = ringAnim2 = sheenAnim = null;
        clearMainButtonBlur();
        if (mainButton != null) {
            mainButton.setScaleX(1f);
            mainButton.setScaleY(1f);
            mainButton.setTranslationY(0f);
            mainButton.setTranslationZ(0f);
        }
        if (mainIcon != null) {
            mainIcon.setScaleX(1f);
            mainIcon.setScaleY(1f);
            mainIcon.setAlpha(1f);
        }
        if (mainLabel != null) {
            mainLabel.setAlpha(1f);
            mainLabel.setTranslationX(0f);
        }
        if (recordBurstRing != null) {
            recordBurstRing.setVisibility(View.INVISIBLE);
            recordBurstRing.setAlpha(0f);
        }
        if (recordBurstRing2 != null) {
            recordBurstRing2.setVisibility(View.INVISIBLE);
            recordBurstRing2.setAlpha(0f);
        }
        if (recordSheen != null) {
            recordSheen.setVisibility(View.INVISIBLE);
            recordSheen.setAlpha(0f);
        }
    }

    /**
     * Record/stop transition: the button pops with a springy scale, lifts a
     * little, the icon pops and the label glides in, two rings burst outward
     * and a soft sheen sweeps across, with a brief hint of motion blur.
     */
    private void animateRecordButton(boolean recording) {
        if (mainButton == null) return;
        cancelMainButtonFx();
        mainButton.animate().cancel();
        mainIcon.animate().cancel();
        mainLabel.animate().cancel();
        int w = mainButtonHost != null ? mainButtonHost.getWidth() : 0;
        int h = mainButtonHost != null ? mainButtonHost.getHeight() : 0;
        if (w <= 0 || h <= 0 || !mainButton.isLaidOut()) return;

        final int accent = recording ? RED : PRIMARY;
        mainButton.setPivotX(mainButton.getWidth() / 2f);
        mainButton.setPivotY(mainButton.getHeight() / 2f);

        // Button spring pop with a slight lift.
        final android.view.animation.OvershootInterpolator spring =
                new android.view.animation.OvershootInterpolator(2.4f);
        final float lift = dp(6);
        mainButton.setScaleX(0.86f);
        mainButton.setScaleY(0.86f);
        mainButton.setTranslationY(lift);
        mainButtonAnim = ValueAnimator.ofFloat(0f, 1f);
        mainButtonAnim.setDuration(520);
        mainButtonAnim.addUpdateListener(a -> {
            float p = (float) a.getAnimatedValue();
            float v = spring.getInterpolation(p);
            float s = 0.86f + 0.14f * v;
            mainButton.setScaleX(s);
            mainButton.setScaleY(s);
            mainButton.setTranslationY(lift * (1f - v));
            mainButton.setTranslationZ(dp(8) * (float) Math.sin(Math.PI * p));
        });
        mainButtonAnim.start();

        // Icon pops in with its own spring; the label slides up to match.
        mainIcon.setScaleX(0.4f);
        mainIcon.setScaleY(0.4f);
        mainIcon.setAlpha(0f);
        mainIconAnim = ValueAnimator.ofFloat(0f, 1f);
        mainIconAnim.setDuration(460);
        mainIconAnim.setStartDelay(40);
        final android.view.animation.OvershootInterpolator iconSpring =
                new android.view.animation.OvershootInterpolator(3.2f);
        mainIconAnim.addUpdateListener(a -> {
            float p = (float) a.getAnimatedValue();
            float s = 0.4f + 0.6f * iconSpring.getInterpolation(p);
            mainIcon.setScaleX(s);
            mainIcon.setScaleY(s);
            mainIcon.setAlpha(Math.min(1f, p * 2.5f));
        });
        mainIconAnim.start();

        mainLabel.setAlpha(0f);
        mainLabel.setTranslationX(dp(14));
        mainLabelAnim = ValueAnimator.ofFloat(0f, 1f);
        mainLabelAnim.setDuration(300);
        mainLabelAnim.setStartDelay(40);
        mainLabelAnim.setInterpolator(new android.view.animation.DecelerateInterpolator(1.4f));
        mainLabelAnim.addUpdateListener(a -> {
            float p = (float) a.getAnimatedValue();
            mainLabel.setAlpha(p);
            mainLabel.setTranslationX(dp(14) * (1f - p));
        });
        mainLabelAnim.start();

        // Two staggered rings burst out of the button.
        if (recordBurstRing != null) {
            recordBurstRing.setBackground(ringDrawable(accent));
            recordBurstRing.setScaleX(0.94f);
            recordBurstRing.setScaleY(0.94f);
            recordBurstRing.setAlpha(0.9f);
            recordBurstRing.setVisibility(View.VISIBLE);
            ringAnim1 = ValueAnimator.ofFloat(0f, 1f);
            ringAnim1.setDuration(560);
            ringAnim1.setInterpolator(new android.view.animation.DecelerateInterpolator(1.8f));
            ringAnim1.addUpdateListener(a -> {
                float p = (float) a.getAnimatedValue();
                float s = 0.94f + 0.22f * p;
                recordBurstRing.setScaleX(s);
                recordBurstRing.setScaleY(s);
                recordBurstRing.setAlpha(0.9f * (1f - p));
                if (p >= 1f) recordBurstRing.setVisibility(View.INVISIBLE);
            });
            ringAnim1.start();
        }
        if (recordBurstRing2 != null) {
            recordBurstRing2.setBackground(ringDrawable(accent));
            recordBurstRing2.setScaleX(0.96f);
            recordBurstRing2.setScaleY(0.96f);
            recordBurstRing2.setAlpha(0f);
            recordBurstRing2.setVisibility(View.VISIBLE);
            ringAnim2 = ValueAnimator.ofFloat(0f, 1f);
            ringAnim2.setDuration(640);
            ringAnim2.setStartDelay(90);
            ringAnim2.setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f));
            ringAnim2.addUpdateListener(a -> {
                float p = (float) a.getAnimatedValue();
                float s = 0.96f + 0.34f * p;
                recordBurstRing2.setScaleX(s);
                recordBurstRing2.setScaleY(s);
                recordBurstRing2.setAlpha(0.45f * Math.min(1f, p * 4f) * (1f - p));
                if (p >= 1f) recordBurstRing2.setVisibility(View.INVISIBLE);
            });
            ringAnim2.start();
        }

        // A light sheen glides across the button.
        if (recordSheen != null) {
            int band = Math.max(dp(56), Math.round(w * 0.32f));
            FrameLayout.LayoutParams slp =
                    (FrameLayout.LayoutParams) recordSheen.getLayoutParams();
            if (slp.width != band) {
                slp.width = band;
                recordSheen.setLayoutParams(slp);
            }
            recordSheen.setTranslationX(-band);
            recordSheen.setAlpha(1f);
            recordSheen.setVisibility(View.VISIBLE);
            sheenAnim = ValueAnimator.ofFloat(0f, 1f);
            sheenAnim.setDuration(580);
            sheenAnim.setInterpolator(new android.view.animation.DecelerateInterpolator(1.15f));
            sheenAnim.addUpdateListener(a -> {
                float p = (float) a.getAnimatedValue();
                recordSheen.setTranslationX(-band + (w + band) * (0.12f + 0.88f * p));
                recordSheen.setAlpha(p > 0.72f
                        ? Math.max(0f, 1f - (p - 0.72f) / 0.28f) : 1f);
                if (p >= 1f) recordSheen.setVisibility(View.INVISIBLE);
            });
            sheenAnim.start();
        }

        // Subtle motion blur while the scale punch is fastest.
        if (Build.VERSION.SDK_INT >= 31) {
            final float maxBlur = dp(5);
            mainButtonBlurView = mainButton;
            mainButtonBlurAnim = ValueAnimator.ofFloat(1f, 0f);
            mainButtonBlurAnim.setDuration(240);
            mainButtonBlurAnim.setInterpolator(
                    new android.view.animation.DecelerateInterpolator(1.3f));
            mainButtonBlurAnim.addUpdateListener(a -> {
                if (mainButtonBlurView != mainButton) return;
                float t = (float) a.getAnimatedValue();
                float r = maxBlur * t * t;
                if (r < 0.35f) {
                    mainButton.setRenderEffect(null);
                } else {
                    mainButton.setRenderEffect(RenderEffect.createBlurEffect(
                            r, r, Shader.TileMode.CLAMP));
                }
            });
            mainButtonBlurAnim.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator a) {
                    if (mainButtonBlurView == mainButton) clearMainButtonBlur();
                }
                @Override public void onAnimationCancel(android.animation.Animator a) {
                    if (mainButtonBlurView == mainButton) clearMainButtonBlur();
                }
            });
            mainButtonBlurAnim.start();
        }
    }

    /** Rounded primary background with a soft ripple so a tap answers at once. */
    private android.graphics.drawable.Drawable mainButtonBackground(int color) {
        android.content.res.ColorStateList ripple = android.content.res.ColorStateList.valueOf(
                color == RED ? 0x40FFFFFF : 0x33FFFFFF);
        return new android.graphics.drawable.RippleDrawable(ripple, round(color, 16, 0), null);
    }

    /** Springy press feedback for the start/stop button without waiting. */
    private void mainButtonPressEffect(final View view) {
        if (view == null) return;
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    v.animate().cancel();
                    cancelMainButtonFx();
                    // A tap during the screen-in reveal cancels that animation;
                    // make sure the button itself never stays transparent.
                    v.setAlpha(1f);
                    v.setTranslationY(0f);
                    v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(65)
                            .setInterpolator(new android.view.animation.DecelerateInterpolator())
                            .start();
                    if (mainIcon != null) {
                        mainIcon.animate().cancel();
                        mainIcon.animate().scaleX(0.86f).scaleY(0.86f).setDuration(65)
                                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                                .start();
                    }
                    break;
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    v.animate().cancel();
                    v.setAlpha(1f);
                    v.setTranslationY(0f);
                    v.animate().scaleX(1f).scaleY(1f).setDuration(190)
                            .setInterpolator(new android.view.animation.OvershootInterpolator(1.5f))
                            .start();
                    if (mainIcon != null) {
                        mainIcon.animate().cancel();
                        mainIcon.animate().scaleX(1f).scaleY(1f).setDuration(160)
                                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                                .start();
                    }
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    private void styleButton(Button button, int background) {
        button.setBackground(round(background, 12, 0));
        button.setTextColor(background == RED ? Color.WHITE : PRIMARY_FG);
    }

    private GradientDrawable round(int color, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if (stroke != 0) {
            drawable.setStroke(dp(1), stroke);
        }
        return drawable;
    }

    private LinearLayout.LayoutParams lp(int width, int height, int left, int top,
                                         int right, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, height);
        params.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return params;
    }

    private int barHeight(String name) {
        int id = getResources().getIdentifier(name, "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(24);
    }

    private int dp(float value) {
        return (int) (value * uiScale * getResources().getDisplayMetrics().density + 0.5f);
    }

    private float sp(float value) {
        return value * uiScale;
    }

    // ---------- Values ----------

    private int[] nativeSize() {
        DisplayMetrics dm = new DisplayMetrics();
        WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        wm.getDefaultDisplay().getRealMetrics(dm);
        return new int[]{dm.widthPixels, dm.heightPixels};
    }

    /**
     * The size the encoder is asked for: the exact screen size (rounded to an even
     * number, which is what MediaCodec needs), or the picked width with the same
     * aspect ratio. It is not rounded down to 16 any more, so a native recording
     * really is 1220 × 2712 instead of 1216 × 2704.
     */
    private int[] outputSize(int width) {
        int[] size = nativeSize();
        int screenWidth = Math.max(2, size[0]);
        int screenHeight = Math.max(2, size[1]);
        if (force16x9()) {
            // Same frame size the recorder uses when 16:9 is forced.
            return ScreenRecorder.forced16x9Size(screenWidth, screenHeight, width);
        }
        int outWidth;
        int outHeight;
        if (width <= 0) {
            outWidth = screenWidth;
            outHeight = screenHeight;
        } else {
            float scale = (float) width / screenWidth;
            outWidth = Math.round(screenWidth * scale);
            outHeight = Math.round(screenHeight * scale);
        }
        // Same limit the recorder uses, so the label matches the real video.
        return ScreenRecorder.limitToPlayable(outWidth, outHeight);
    }

    private boolean force16x9() {
        return standardFrameBeta || "16:9".equals(aspectRatio);
    }

    /**
     * Resolution the recording will really use. Performance mode keeps the
     * screen's own size unless the beta standard-frame switch is on, which
     * honours the picked 4K / 2K / Full HD size instead.
     */
    private int shownResWidth() {
        return perfMode && !standardFrameBeta ? 0 : resWidth;
    }

    private String dims(int width) {
        int[] size = outputSize(width);
        return size[0] + " × " + size[1];
    }

    private String resolutionClass(int width) {
        if (width >= 2160) return getString(R.string.class_4k);
        if (width >= 1440) return getString(R.string.class_2k);
        if (width >= 1080) return getString(R.string.class_fhd);
        if (width >= 720) return getString(R.string.class_hd);
        return getString(R.string.class_sd);
    }

    private String resolutionLabel() {
        int shown = shownResWidth();
        if (shown <= 0) {
            return getString(force16x9() ? R.string.value_native_16_9 : R.string.value_native,
                    dims(0));
        }
        return getString(R.string.value_class_size, resolutionClass(shown), dims(shown));
    }

    private boolean hevc() {
        return "hevc".equals(codec);
    }

    private String codecLabel() {
        return getString(hevc() ? R.string.value_codec_hevc : R.string.value_codec_avc);
    }

    /** The frame rate actually used: performance mode caps it at 60. */
    private int effectiveFps() {
        return perfMode ? 60 : videoFps;
    }

    private String summaryLine() {
        // The chosen area is what the video holds, whatever the resolution is.
        // With 16:9 forced the output is the 16:9 frame instead.
        String size = !force16x9() && !perfMode && prefs.getBoolean("regionOn", false)
                ? getString(R.string.value_region_custom, regionSize()[0], regionSize()[1])
                : dims(shownResWidth());
        int effectiveBitrate = perfMode
                ? Math.min(bitrateMbps, ScreenRecorder.GAMING_MAX_BITRATE_MBPS) : bitrateMbps;
        return size + " · " + effectiveFps() + " fps · "
                + (hevc() ? "H.265" : "H.264") + " · " + effectiveBitrate + " Mbps";
    }

    private void updateQualityValues() {
        setValue(resolutionValueView, resolutionLabel());
        updateRegionValue();
        int effectiveBitrate = perfMode
                ? Math.min(bitrateMbps, ScreenRecorder.GAMING_MAX_BITRATE_MBPS)
                : bitrateMbps;
        setValue(bitrateValueView, getString(R.string.value_mbps, effectiveBitrate));
        if (bitrateSubView != null) {
            setValue(bitrateSubView, getString(R.string.value_mb_per_min,
                    Math.max(1, Math.round(effectiveBitrate * 7.5f))));
        }
        setValue(fpsValueView, getString(R.string.value_fps, effectiveFps()));
        setValue(codecValueView, codecLabel());
        if (performanceSwitch != null) performanceSwitch.setChecked(perfMode, false);
        syncCleanSubVisibility();
        if (aspectRatioValueView != null) {
            setValue(aspectRatioValueView, getString(standardFrameBeta
                    ? R.string.aspect_standard_stretch
                    : force16x9() ? R.string.aspect_16_9 : R.string.aspect_original));
        }
        if (countdownValueView != null) {
            setValue(countdownValueView, countdownSec <= 0
                    ? getString(R.string.value_countdown_off)
                    : getString(R.string.value_countdown_sec, countdownSec));
        }
        updateHomeUi();
    }

    private void updateSampleRateValue() {
        if (sampleRateValueView == null) return;
        setValue(sampleRateValueView, getString(sampleRate == 44100
                ? R.string.value_sample_rate_44100 : R.string.value_sample_rate_48000));
    }

    private void updateAudioValue() {
        if (audioValueView == null) return;
        int res;
        if (audioSource == ScreenRecorder.AUDIO_MIC) res = R.string.audio_mic;
        else if (audioSource == ScreenRecorder.AUDIO_INTERNAL) res = R.string.audio_internal;
        else if (audioSource == ScreenRecorder.AUDIO_INTERNAL_MIC) res = R.string.audio_internal_mic;
        else res = R.string.audio_none;
        setValue(audioValueView, getString(res));
        updateHomeUi();
    }

    private void updateLanguageValue() {
        if (languageValueView == null) return;
        setValue(languageValueView, LocaleHelper.nativeName(language));
    }

    private void chooseUiScale() {
        final int[] values = {70, 80, 90, 100, 110, 120};
        final String[] names = new String[values.length];
        int checked = 3;
        for (int i = 0; i < values.length; i++) {
            names[i] = getString(R.string.value_ui_scale, values[i]);
            if (values[i] == uiScalePercent) checked = i;
        }
        showChoices(getString(R.string.title_ui_scale), names, checked, which -> {
            if (values[which] == uiScalePercent) return;
            prefs.edit().putInt("uiScalePercent", values[which])
                    .putBoolean("openSettingsNext", true).apply();
            recreate();
        });
    }

    private void updateUiScaleValue() {
        if (uiScaleValueView == null) return;
        setValue(uiScaleValueView, getString(R.string.value_ui_scale, uiScalePercent));
    }

    /** Reads the real Quick Settings tile list instead of trusting a cached flag. */
    private boolean isTileAdded() {
        boolean readable = false;
        try {
            String pkg = getPackageName();
            for (String key : new String[]{"sysui_qs_tiles", "qs_tiles", "expanded_qs_tiles"}) {
                String value = Settings.Secure.getString(getContentResolver(), key);
                if (value == null) continue;
                readable = true;
                if (value.contains(pkg) && value.contains("QsTileService")) return true;
            }
        } catch (Exception ignored) { }
        if (readable) return false;
        return prefs.getBoolean("tileAdded", false);
    }

    private void updateTileValue() {
        if (tileValueView == null) return;
        boolean added = isTileAdded();
        if (prefs.getBoolean("tileAdded", false) != added) {
            prefs.edit().putBoolean("tileAdded", added).apply();
        }
        setPermissionValue(tileValueView, added,
                R.string.value_tile_added, R.string.value_tile_missing);
    }

    // ---------- Permissions ----------

    private boolean notificationsEnabled() {
        try {
            NotificationManager nm =
                    (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm == null) return true;
            if (Build.VERSION.SDK_INT >= 24) return nm.areNotificationsEnabled();
            return true;
        } catch (Exception e) {
            return true;
        }
    }

    private void refreshPermissionViews() {
        boolean mic = hasPermission(Manifest.permission.RECORD_AUDIO);
        boolean notify = notificationsEnabled();
        boolean overlay = DrawOverlayService.canDraw(this);
        setPermissionValue(micPermissionValueView, mic,
                R.string.permission_granted, R.string.permission_not_granted);
        setPermissionValue(notificationsPermissionValueView, notify,
                R.string.permission_granted, R.string.permission_not_granted);
        setPermissionValue(overlayPermissionValueView, overlay,
                R.string.permission_granted, R.string.permission_not_granted);
        updatePermissionsBadge();
    }

    /** Header badge: "Granted" when all five are on, otherwise how many. */
    private void updatePermissionsBadge() {
        int granted = 0;
        if (batteryUnrestricted()) granted++;
        if (isTileAdded()) granted++;
        if (hasPermission(Manifest.permission.RECORD_AUDIO)) granted++;
        if (notificationsEnabled()) granted++;
        if (DrawOverlayService.canDraw(this)) granted++;
        final int total = 5;
        boolean all = granted == total;
        if (permissionsIcon != null) {
            permissionsIcon.setColorFilter(all ? GREEN : MUTED);
        }
        if (permissionsBadge == null) return;
        permissionsBadge.setText(all
                ? getString(R.string.permission_badge_all)
                : getString(R.string.permission_badge_count, granted, total));
        permissionsBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
        permissionsBadge.setTextColor(all ? GREEN : MUTED);
        int bg = all ? ((GREEN & 0x00FFFFFF) | 0x26000000) : NAV_ACTIVE;
        permissionsBadge.setBackground(round(bg, all ? 12 : 6, 0));
        if (all) {
            GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            dot.setColor(GREEN);
            dot.setBounds(0, 0, dp(7), dp(7));
            permissionsBadge.setCompoundDrawables(dot, null, null, null);
            permissionsBadge.setCompoundDrawablePadding(dp(5));
        } else {
            permissionsBadge.setCompoundDrawables(null, null, null, null);
        }
        int padH = dp(9);
        int padV = dp(4);
        if (permissionsBadge.getPaddingLeft() != padH
                || permissionsBadge.getPaddingTop() != padV) {
            permissionsBadge.setPadding(padH, padV, padH, padV);
        }
    }

    /** Refreshes every permission row and highlight, granted ones stand out. */
    private void updateAccessValues() {
        updateBatteryValue();
        updateTileValue();
        updateShizukuValue();
        updateOrientationValue();
        refreshPermissionViews();
    }

    private void requestMicPermissionRow() {
        if (hasPermission(Manifest.permission.RECORD_AUDIO)) {
            feedback(R.string.status_permission_already, MUTED);
            return;
        }
        boolean askedBefore = prefs.getBoolean("micAsked", false);
        if (askedBefore && !shouldShowRequestPermissionRationale(
                Manifest.permission.RECORD_AUDIO)) {
            // Android stopped showing the dialog after a permanent denial;
            // the app's system settings page is where it can be turned on.
            openAppDetailsSettings();
            return;
        }
        prefs.edit().putBoolean("micAsked", true).apply();
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},
                REQ_ROW_PERMISSIONS);
    }

    private void requestNotificationPermissionRow() {
        if (notificationsEnabled()) {
            feedback(R.string.status_permission_already, MUTED);
            return;
        }
        if (Build.VERSION.SDK_INT >= 33
                && !hasPermission(Manifest.permission.POST_NOTIFICATIONS)) {
            boolean askedBefore = prefs.getBoolean("notifyAsked", false);
            if (!askedBefore || shouldShowRequestPermissionRationale(
                    Manifest.permission.POST_NOTIFICATIONS)) {
                prefs.edit().putBoolean("notifyAsked", true).apply();
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        REQ_ROW_PERMISSIONS);
                return;
            }
        }
        openNotificationSettings();
    }

    private void openAppDetailsSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            feedback(R.string.status_permission_denied, MUTED);
        }
    }

    private void openNotificationSettings() {
        try {
            Intent intent;
            if (Build.VERSION.SDK_INT >= 26) {
                intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            } else {
                intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName()));
            }
            startActivity(intent);
        } catch (Exception e) {
            feedback(R.string.status_permission_denied, MUTED);
        }
    }

    private void requestOverlayPermissionFromRow() {
        if (DrawOverlayService.canDraw(this)) {
            feedback(R.string.status_permission_already, MUTED);
            return;
        }
        requestOverlayPermission(REQ_OVERLAY);
    }

    // ---------- Shizuku status ----------

    /** Says whether Shizuku is there, running and allowed, and fixes it. */
    private void updateShizukuValue() {
        if (shizukuValueView == null) return;
        int res;
        boolean connected = false;
        if (!ShizukuBridge.installed(this)) res = R.string.shizuku_not_installed;
        else if (!ShizukuBridge.running()) res = R.string.shizuku_not_running;
        else if (!ShizukuBridge.allowed()) res = R.string.shizuku_no_permission;
        else {
            res = R.string.shizuku_connected;
            connected = true;
        }
        if (connected) {
            shizukuValueView.setTextColor(GREEN);
            shizukuValueView.setBackground(round((GREEN & 0x00FFFFFF) | 0x26000000, 12, 0));
            GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            dot.setColor(GREEN);
            dot.setBounds(0, 0, dp(7), dp(7));
            shizukuValueView.setCompoundDrawables(dot, null, null, null);
            shizukuValueView.setCompoundDrawablePadding(dp(5));
            shizukuValueView.setPadding(dp(9), dp(4), dp(9), dp(4));
        } else {
            shizukuValueView.setTextColor(MUTED);
            shizukuValueView.setBackground(null);
            shizukuValueView.setCompoundDrawables(null, null, null, null);
            shizukuValueView.setPadding(0, 0, 0, 0);
        }
        setValue(shizukuValueView, getString(res));
    }

    private void openShizukuStatus() {
        updateShizukuValue();
        if (!ShizukuBridge.installed(this)) {
            showCard(getString(R.string.shizuku_need_title),
                    getString(R.string.island_need_shizuku_body),
                    getString(R.string.island_install_shizuku), this::openShizukuDownload,
                    getString(R.string.dialog_cancel), null);
            return;
        }
        if (!ShizukuBridge.running()) {
            showCard(getString(R.string.shizuku_need_title),
                    getString(R.string.island_waiting_shizuku),
                    getString(R.string.island_open_shizuku), this::openShizukuApp,
                    getString(R.string.dialog_cancel), null);
            return;
        }
        if (ShizukuBridge.allowed()) {
            showCard(getString(R.string.shizuku_need_title),
                    getString(R.string.shizuku_connected_body),
                    getString(R.string.dialog_ok), null, null, null);
            return;
        }
        if (ShizukuBridge.isPreV11()) {
            showCard(getString(R.string.shizuku_need_title),
                    getString(R.string.shizuku_pre_v11_body),
                    getString(R.string.island_open_shizuku), this::openShizukuApp,
                    getString(R.string.dialog_cancel), null);
            return;
        }
        // Shizuku is running but DenRecorder may not use it yet: the grant
        // button brings up Shizuku's own allow/deny dialog.
        showCard(getString(R.string.shizuku_need_title),
                getString(R.string.shizuku_body),
                getString(R.string.shizuku_grant), this::requestShizukuPermission,
                getString(R.string.dialog_cancel), null);
    }

    private void requestShizukuPermission() {
        if (!ShizukuBridge.running()) {
            openShizukuStatus();
            return;
        }
        if (ShizukuBridge.allowed()) {
            Toast.makeText(this, R.string.shizuku_granted_toast, Toast.LENGTH_SHORT).show();
            updateShizukuValue();
            return;
        }
        if (!ShizukuBridge.requestPermission(REQ_SHIZUKU)) {
            showShizukuGrantFailed();
        }
    }

    private void onShizukuPermissionResult(int requestCode, int grantResult) {
        if (requestCode != REQ_SHIZUKU) return;
        runOnUiThread(() -> {
            updateShizukuValue();
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, R.string.shizuku_granted_toast, Toast.LENGTH_SHORT).show();
                refreshCleanupUi();
                // Permission may have just unlocked pending suspended apps.
                GameCleaner.recoverOnStartupAsync(this, () -> {
                    if (!isFinishing()) refreshCleanupUi();
                });
                return;
            }
            if (!ShizukuBridge.running()) {
                openShizukuStatus();
                return;
            }
            // Shizuku can silently return "denied" when the user picked
            // "don't ask again"; the card offers both ways forward.
            showCard(getString(R.string.shizuku_need_title),
                    getString(R.string.shizuku_denied_body),
                    getString(R.string.shizuku_try_again), this::requestShizukuPermission,
                    getString(R.string.island_open_shizuku), this::openShizukuApp);
        });
    }

    private void showShizukuGrantFailed() {
        showCard(getString(R.string.shizuku_need_title),
                getString(R.string.shizuku_grant_failed_body),
                getString(R.string.island_open_shizuku), this::openShizukuApp,
                getString(R.string.dialog_cancel), null);
    }

    // ---------- Updates ----------

    /** Asks GitHub for the newest release when the app opens, every quarter hour. */
    private void maybeCheckUpdates() {
        // The row already says what the last check found, so it is never blank
        // while the new check runs.
        String known = prefs.getString("lastRelease", "");
        boolean knownNewer = !known.isEmpty()
                && UpdateChecker.isNewer(known, versionName());
        if (!known.isEmpty()) {
            setUpdateValue(knownNewer
                    ? getString(R.string.updates_available, known)
                    : getString(R.string.updates_up_to_date));
        }
        long last = prefs.getLong("lastUpdateCheck", 0);
        // A release already known to be newer is looked up at once when its
        // details are not in memory yet: the banner and card need them.
        if (knownNewer && pendingUpdate == null) {
            checkForUpdates(false);
            return;
        }
        if (System.currentTimeMillis() - last < 15L * 60 * 1000) return;
        checkForUpdates(false);
    }

    /** Reads the latest release; "manual" means the user asked, so it answers either way. */
    private void checkForUpdates(final boolean manual) {
        if (updateChecking || updateDownloading) return;
        updateChecking = true;
        if (manual) setUpdateValue(getString(R.string.updates_checking));
        UpdateChecker.check(new UpdateChecker.OnCheck() {
            @Override
            public void done(UpdateChecker.Release release, String error) {
                updateChecking = false;
                prefs.edit().putLong("lastUpdateCheck", System.currentTimeMillis()).apply();
                if (release == null) {
                    if (manual) {
                        setUpdateValue(getString(R.string.updates_failed));
                        showCard(getString(R.string.row_updates),
                                getString(R.string.updates_failed_body,
                                        error == null ? "" : error),
                                getString(R.string.action_ok), null, null, null);
                    }
                    return;
                }
                prefs.edit().putString("lastRelease", release.version).apply();
                boolean newer = UpdateChecker.isNewer(release.version, versionName());
                pendingUpdate = newer ? release : null;
                refreshUpdateBanner();
                setUpdateValue(newer
                        ? getString(R.string.updates_available, release.version)
                        : getString(R.string.updates_up_to_date));
                if (!manual) return;
                if (newer) {
                    showUpdateCard();
                } else {
                    showCard(getString(R.string.row_updates),
                            getString(R.string.update_up_to_date_body, release.version),
                            getString(R.string.action_ok), null, null, null);
                }
            }
        });
    }

    /** The About row: opens the update if one is known, otherwise checks again. */
    private void onUpdatesRow() {
        if (pendingUpdate != null) showUpdateCard();
        else checkForUpdates(true);
    }

    /** The card that offers the newest release, with the start of its notes. */
    private void showUpdateCard() {
        UpdateChecker.Release release = pendingUpdate;
        if (release == null) {
            checkForUpdates(true);
            return;
        }
        String notes = release.notes.trim();
        // The whole note can be long; the first paragraphs say what changed.
        if (notes.length() > 700) notes = notes.substring(0, 700).trim() + "…";
        String body = getString(R.string.update_body, release.version, versionName());
        if (!notes.isEmpty()) body += "\n\n" + notes;
        showCard(getString(R.string.update_title), body,
                getString(R.string.update_now), this::downloadUpdate,
                getString(R.string.update_later), null);
    }

    /** Fetches the APK and hands it to Android's installer. */
    private void downloadUpdate() {
        final UpdateChecker.Release release = pendingUpdate;
        if (release == null || updateDownloading) return;
        // Ask for the one permission Android does not let an app grant itself
        // before spending data on the download; the return from that setting
        // starts the download by itself.
        if (!canInstallUpdates()) {
            pendingUpdateDownload = true;
            askInstallPermission();
            return;
        }
        pendingUpdateDownload = false;
        updateDownloading = true;
        setUpdateValue(getString(R.string.updates_downloading, 0));
        Toast.makeText(this, R.string.update_downloading, Toast.LENGTH_SHORT).show();
        UpdateChecker.download(this, release, new UpdateChecker.OnDownload() {
            @Override
            public void progress(int percent) {
                setUpdateValue(getString(R.string.updates_downloading, percent));
            }

            @Override
            public void done(java.io.File apk, String error) {
                updateDownloading = false;
                if (apk == null) {
                    setUpdateValue(getString(R.string.updates_failed));
                    Toast.makeText(MainActivity.this, R.string.update_download_failed,
                            Toast.LENGTH_LONG).show();
                    return;
                }
                setUpdateValue(getString(R.string.updates_ready, release.version));
                if (!canInstallUpdates()) {
                    // Android keeps this choice for the user: the update waits
                    // here until it is allowed, then goes on by itself.
                    pendingInstall = apk;
                    askInstallPermission();
                    return;
                }
                if (!UpdateChecker.install(MainActivity.this, apk)) {
                    Toast.makeText(MainActivity.this, R.string.update_install_failed,
                            Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    /** True when Android lets this app hand an APK to its installer. */
    private boolean canInstallUpdates() {
        if (Build.VERSION.SDK_INT < 26) return true;
        try {
            return getPackageManager().canRequestPackageInstalls();
        } catch (Exception e) {
            return true;
        }
    }

    /** Explains the one permission Android does not let an app grant itself. */
    private void askInstallPermission() {
        Dialog permissionDialog = showCard(getString(R.string.update_permission_title),
                getString(R.string.update_permission_body),
                getString(R.string.update_permission_open), this::openInstallPermission,
                getString(R.string.update_permission_later), this::clearPendingUpdatePermission);
        permissionDialog.setOnCancelListener(d -> clearPendingUpdatePermission());
    }

    /** The user closed the permission card without opening the setting. */
    private void clearPendingUpdatePermission() {
        pendingUpdateDownload = false;
        pendingInstall = null;
    }

    private void openInstallPermission() {
        if (Build.VERSION.SDK_INT < 26) return;
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            clearPendingUpdatePermission();
            Toast.makeText(this, R.string.update_permission_no_settings,
                    Toast.LENGTH_LONG).show();
        }
    }

    private void refreshUpdateBanner() {
        if (updateBanner == null || updateBannerText == null) return;
        if (pendingUpdate == null) {
            updateBanner.setVisibility(View.GONE);
            return;
        }
        updateBannerText.setText(getString(R.string.update_banner, pendingUpdate.version));
        updateBanner.setVisibility(View.VISIBLE);
    }

    private void setUpdateValue(CharSequence text) {
        if (text == null) return;
        updateState = text.toString();
        if (updateValueView == null) return;
        setValue(updateValueView, text);
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }

    private void status(int res, int color) {
        status(getString(res), color);
    }

    // ---------- Dialogs ----------

    /** Widest a dialog card may get, leaving a margin on narrow and wide screens. */
    private int dialogCardWidth() {
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int safeWidth = Math.max(dp(200), screenWidth - insetLeft - insetRight);
        return Math.min(dp(420), Math.max(dp(220), safeWidth - dp(44)));
    }

    /** How tall a dialog may grow before its text or list scrolls. */
    private int dialogMaxHeight() {
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        int safeHeight = Math.max(dp(200), screenHeight - insetTop - insetBottom);
        return Math.max(dp(160), safeHeight - dp(44));
    }

    /** Wraps a dialog card in a centered holder so it stays balanced in landscape. */
    private void mountDialogCard(Dialog dialog, LinearLayout card) {
        FrameLayout holder = new FrameLayout(this);
        holder.setClipChildren(false);
        holder.setPadding(dp(22), dp(22), dp(22), dp(22));
        FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(
                dialogCardWidth(), WRAP, Gravity.CENTER);
        holder.addView(card, cardParams);
        dialog.setContentView(holder);
    }

    /** Cards pop in with a slight scale instead of just appearing. */
    private void animateDialogIn(View card) {
        if (card == null) return;
        card.setScaleX(0.92f);
        card.setScaleY(0.92f);
        card.setAlpha(0f);
        card.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(180)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .start();
    }

    private Dialog showCard(CharSequence title, CharSequence body,
                            String primaryText, final Runnable primary,
                            String secondaryText, final Runnable secondary) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(CARD, 20, BORDER));
        card.setPadding(dp(20), dp(20), dp(20), dp(14));
        card.setElevation(dp(8));

        card.addView(label(title, 17, TEXT, true), lp(MATCH, WRAP, 0, 0, 0, 0));

        TextView bodyView = label(body, 13, MUTED, false);
        bodyView.setLineSpacing(dp(3), 1f);
        MaxHeightScrollView bodyScroll = new MaxHeightScrollView(this,
                Math.max(dp(80), dialogMaxHeight() - dp(180)));
        bodyScroll.addView(bodyView, new ScrollView.LayoutParams(MATCH, WRAP));
        card.addView(bodyScroll, lp(MATCH, WRAP, 0, 10, 0, 0));

        if (primaryText != null) {
            Button primaryButton = new Button(this);
            primaryButton.setAllCaps(false);
            primaryButton.setText(primaryText);
            primaryButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(15));
            primaryButton.setTypeface(Typeface.DEFAULT_BOLD);
            primaryButton.setStateListAnimator(null);
            styleButton(primaryButton, PRIMARY);
            primaryButton.setOnClickListener(v -> {
                dialog.dismiss();
                if (primary != null) primary.run();
            });
            card.addView(primaryButton, lp(MATCH, dp(46), 0, 20, 0, 0));
        }

        if (secondaryText != null) {
            Button secondaryButton = new Button(this);
            secondaryButton.setAllCaps(false);
            secondaryButton.setText(secondaryText);
            secondaryButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(14));
            secondaryButton.setStateListAnimator(null);
            secondaryButton.setBackground(round(0x00000000, 12, 0));
            secondaryButton.setTextColor(MUTED);
            secondaryButton.setOnClickListener(v -> {
                dialog.dismiss();
                if (secondary != null) secondary.run();
            });
            card.addView(secondaryButton, lp(MATCH, dp(44), 0, 4, 0, 0));
        }

        mountDialogCard(dialog, card);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.65f);
            window.setLayout(MATCH, WRAP);
        }
        dialog.show();
        if (window != null) window.setLayout(MATCH, WRAP);
        animateDialogIn(card);
        return dialog;
    }

    private interface OnPick {
        void pick(int index);
    }

    private interface OnConfirm {
        /** @return false to keep the dialog open (the input was not valid). */
        boolean run();
    }

    /** A card with a custom view inside (the folder name field). */
    private Dialog showCustomCard(CharSequence title, View content, String primaryText,
                                  final OnConfirm primary, String secondaryText,
                                  final Runnable secondary) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(CARD, 20, BORDER));
        card.setPadding(dp(20), dp(20), dp(20), dp(14));
        card.setElevation(dp(8));

        card.addView(label(title, 17, TEXT, true), lp(MATCH, WRAP, 0, 0, 0, 0));
        MaxHeightScrollView contentScroll = new MaxHeightScrollView(this,
                Math.max(dp(80), dialogMaxHeight() - dp(190)));
        contentScroll.addView(content, new ScrollView.LayoutParams(MATCH, WRAP));
        card.addView(contentScroll, lp(MATCH, WRAP, 0, 14, 0, 0));

        Button primaryButton = new Button(this);
        primaryButton.setAllCaps(false);
        primaryButton.setText(primaryText);
        primaryButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(15));
        primaryButton.setTypeface(Typeface.DEFAULT_BOLD);
        primaryButton.setStateListAnimator(null);
        styleButton(primaryButton, PRIMARY);
        primaryButton.setOnClickListener(v -> {
            if (primary == null || primary.run()) dialog.dismiss();
        });
        card.addView(primaryButton, lp(MATCH, dp(46), 0, 18, 0, 0));

        if (secondaryText != null) {
            Button secondaryButton = new Button(this);
            secondaryButton.setAllCaps(false);
            secondaryButton.setText(secondaryText);
            secondaryButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(14));
            secondaryButton.setStateListAnimator(null);
            secondaryButton.setBackground(round(0x00000000, 12, 0));
            secondaryButton.setTextColor(MUTED);
            secondaryButton.setOnClickListener(v -> {
                dialog.dismiss();
                if (secondary != null) secondary.run();
            });
            card.addView(secondaryButton, lp(MATCH, dp(44), 0, 4, 0, 0));
        }

        mountDialogCard(dialog, card);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.65f);
            window.setLayout(MATCH, WRAP);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        dialog.show();
        if (window != null) window.setLayout(MATCH, WRAP);
        animateDialogIn(card);
        return dialog;
    }

    private void showChoices(CharSequence title, String[] items, int checked,
                             final OnPick onPick) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(CARD, 20, BORDER));
        card.setPadding(dp(8), dp(18), dp(8), dp(8));
        card.setElevation(dp(8));

        TextView titleView = label(title, 17, TEXT, true);
        titleView.setPadding(dp(12), 0, dp(12), dp(6));
        card.addView(titleView, lp(MATCH, WRAP, 0, 0, 0, 0));

        // A long list (nineteen languages) scrolls, with the title and Cancel
        // still in sight.
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < items.length; i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(13), dp(12), dp(13));
            row.setBackground(round(0x00000000, 10, 0));
            row.setClickable(true);
            row.setFocusable(true);

            TextView item = label(items[i], 14, i == checked ? TEXT : MUTED, i == checked);
            // A Latin name in an Arabic screen still reads from the right.
            boolean rtl = getResources().getConfiguration().getLayoutDirection()
                    == View.LAYOUT_DIRECTION_RTL;
            item.setGravity((rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
            row.addView(item, new LinearLayout.LayoutParams(0, WRAP, 1f));

            ImageView check = new ImageView(this);
            check.setImageResource(R.drawable.ic_check);
            check.setColorFilter(TEXT);
            check.setVisibility(i == checked ? View.VISIBLE : View.INVISIBLE);
            row.addView(check, new LinearLayout.LayoutParams(dp(18), dp(18)));

            row.setOnClickListener(v -> {
                dialog.dismiss();
                onPick.pick(index);
            });
            rows.addView(row, lp(MATCH, WRAP, 0, 0, 0, 0));
        }

        MaxHeightScrollView scroller = new MaxHeightScrollView(this,
                Math.max(dp(120), dialogMaxHeight() - dp(110)));
        scroller.setVerticalScrollBarEnabled(false);
        scroller.addView(rows, new ScrollView.LayoutParams(MATCH, WRAP));
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(MATCH,
                items.length > 7 ? dp(48) * 7 : WRAP);
        card.addView(scroller, listParams);

        Button cancel = new Button(this);
        cancel.setAllCaps(false);
        cancel.setText(getString(R.string.dialog_cancel));
        cancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(14));
        cancel.setStateListAnimator(null);
        cancel.setBackground(round(0x00000000, 12, 0));
        cancel.setTextColor(MUTED);
        cancel.setOnClickListener(v -> dialog.dismiss());
        card.addView(cancel, lp(MATCH, dp(44), 0, 6, 0, 0));

        mountDialogCard(dialog, card);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.65f);
            window.setLayout(MATCH, WRAP);
        }
        dialog.show();
        if (window != null) window.setLayout(MATCH, WRAP);
        animateDialogIn(card);
    }

    // ---------- Setup ----------

    private void maybeShowSetup() {
        if (prefs.getBoolean("setupDone", false)) return;
        prefs.edit().putBoolean("setupDone", true).apply();
        handler.postDelayed(this::setupBattery, 500);
    }

    private void setupBattery() {
        if (batteryUnrestricted()) {
            setupTile();
            return;
        }
        showCard(getString(R.string.setup_battery_title),
                getString(R.string.setup_battery_body),
                getString(R.string.setup_allow),
                () -> {
                    requestBatteryExemption();
                    handler.postDelayed(this::setupTile, 600);
                },
                getString(R.string.setup_later),
                this::setupTile);
    }

    private void setupTile() {
        if (isTileAdded()) {
            updateTileValue();
            return;
        }
        showCard(getString(R.string.setup_tile_title),
                getString(R.string.setup_tile_body),
                getString(R.string.setup_tile_add),
                this::requestTile,
                getString(R.string.setup_tile_skip),
                null);
    }

    // ---------- Actions ----------

    private boolean batteryUnrestricted() {
        if (Build.VERSION.SDK_INT < 23) return true;
        try {
            PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
            return power.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Exception e) {
            return false;
        }
    }

    private void updateBatteryValue() {
        if (batteryValueView == null) return;
        boolean on = batteryUnrestricted();
        setPermissionValue(batteryValueView, on, R.string.battery_on, R.string.battery_off);
    }

    private void requestBatteryExemption() {
        if (batteryUnrestricted()) {
            status(R.string.status_battery_already, MUTED);
            updateBatteryValue();
            return;
        }
        try {
            Intent request = new Intent(
                    android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(request);
        } catch (Exception e) {
            try {
                startActivity(new Intent(
                        android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) {
                status(R.string.status_battery_manual, MUTED);
            }
        }
    }

    private void requestTile() {
        // Check the phone's real tile list first: if the tile is already there
        // there is nothing to add; if it went missing, ask for it again.
        if (isTileAdded()) {
            updateTileValue();
            feedback(R.string.status_tile_already, MUTED);
            return;
        }
        if (Build.VERSION.SDK_INT < 24) {
            feedback(R.string.status_tile_failed, MUTED);
            return;
        }
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                StatusBarManager statusBar =
                        (StatusBarManager) getSystemService(STATUS_BAR_SERVICE);
                statusBar.requestAddTileService(
                        new ComponentName(this, QsTileService.class),
                        getString(R.string.app_name),
                        Icon.createWithResource(this, R.drawable.ic_tile),
                        getMainExecutor(),
                        result -> {
                            boolean ok = result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED
                                    || result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED;
                            prefs.edit().putBoolean("tileAdded", ok).apply();
                            updateTileValue();
                            feedback(ok ? R.string.status_tile_added : R.string.status_tile_failed,
                                    ok ? GREEN : MUTED);
                        });
                return;
            } catch (Exception ignored) { }
        }
        prefs.edit().putBoolean("tileAdded", false).apply();
        updateTileValue();
        feedback(R.string.status_tile_failed, MUTED);
    }

    /** A whole-screen recording or just a chosen part of the screen. */
    private void chooseRegion() {
        if (blockWhileRecording()) return;
        if (perfMode) {
            // Game priority is on by default and does not allow a chosen area.
            // Offer to turn it off right here instead of leaving the tap silent.
            showCard(getString(R.string.region_game_mode_title),
                    getString(R.string.region_game_mode_body),
                    getString(R.string.region_game_mode_turn_off),
                    () -> {
                        perfMode = false;
                        prefs.edit().putBoolean("perfMode", false).apply();
                        updateQualityValues();
                        chooseRegion();
                    },
                    getString(R.string.dialog_cancel), null);
            return;
        }
        boolean on = prefs.getBoolean("regionOn", false);
        String[] items = {
                getString(R.string.value_region_full),
                getString(R.string.region_pick)
        };
        showChoices(getString(R.string.title_region), items, on ? 1 : 0, which -> {
            if (which == 0) {
                prefs.edit().putBoolean("regionOn", false).apply();
                updateRegionValue();
                // Without a frame the floating record button has nothing to do.
                RegionPickerService.stop(this);
                return;
            }
            if (!RegionPickerService.canDraw(this)) {
                pendingRegionPick = true;
                status(R.string.region_need_overlay, MUTED);
                requestOverlayPermission(REQ_REGION_OVERLAY);
                return;
            }
            if (RegionPickerService.start(this)) {
                feedback(R.string.region_hint, MUTED);
            } else {
                feedback(R.string.region_failed, RED);
            }
        });
    }

    /**
     * The chosen area in pixels. It is stored as parts of the screen, so the
     * same frame is meant after a rotation.
     */
    private int[] regionSize() {
        int[] size = nativeSize();
        float width = prefs.getFloat("regionW", 1f);
        float height = prefs.getFloat("regionH", 1f);
        return new int[]{
                Math.max(2, Math.round(size[0] * width) & ~1),
                Math.max(2, Math.round(size[1] * height) & ~1)
        };
    }

    private void updateRegionValue() {
        if (regionValueView == null) return;
        if (perfMode || !prefs.getBoolean("regionOn", false)) {
            setValue(regionValueView, getString(R.string.value_region_full));
            return;
        }
        int[] size = regionSize();
        setValue(regionValueView, getString(R.string.value_region_custom, size[0], size[1]));
    }

    private void chooseResolution() {
        if (blockWhileRecording()) return;
        final int[] widths = {0, 2160, 1440, 1080, 720, 480};
        final String[] names = new String[widths.length];
        for (int i = 0; i < widths.length; i++) {
            names[i] = widths[i] == 0
                    ? getString(force16x9() ? R.string.value_native_16_9 : R.string.value_native,
                            dims(0))
                    : getString(R.string.value_class_size,
                            resolutionClass(widths[i]), dims(widths[i]));
        }
        int checked = 0;
        int shown = shownResWidth();
        for (int i = 0; i < widths.length; i++) {
            if (widths[i] == shown) checked = i;
        }
        showChoices(getString(R.string.title_resolution), names, checked, which -> {
            resWidth = widths[which];
            prefs.edit().putInt("resWidth", resWidth).apply();
            updateQualityValues();
        });
    }

    private void chooseAspectRatio() {
        if (blockWhileRecording()) return;
        final String[] values = {"original", "16:9"};
        final String[] names = {
                getString(R.string.aspect_original),
                getString(R.string.aspect_16_9)
        };
        showChoices(getString(R.string.title_aspect_ratio), names,
                force16x9() ? 1 : 0, which -> {
                    aspectRatio = values[which];
                    // Picking the phone's own shape turns the beta standard
                    // frame off too, so the row and the recording agree.
                    if (standardFrameBeta && which == 0) {
                        standardFrameBeta = false;
                        if (standardFrameSwitch != null) {
                            standardFrameSwitch.setChecked(false, true);
                        }
                    }
                    prefs.edit().putString("aspectRatio", aspectRatio)
                            .putBoolean("standardFrameBeta", standardFrameBeta).apply();
                    updateQualityValues();
                });
    }

    private void chooseCountdown() {
        if (blockWhileRecording()) return;
        final int[] values = {0, 3, 5, 10};
        final String[] names = new String[values.length];
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            names[i] = values[i] <= 0
                    ? getString(R.string.value_countdown_off)
                    : getString(R.string.value_countdown_sec, values[i]);
            if (values[i] == countdownSec) checked = i;
        }
        showChoices(getString(R.string.title_countdown), names, checked, which -> {
            countdownSec = values[which];
            prefs.edit().putInt("countdownSec", countdownSec).apply();
            updateQualityValues();
        });
    }

    private void chooseSaveFolder() {
        if (blockWhileRecording()) return;
        final String[] presets = {
                "Movies/Screen Recorder",
                "Movies/DenRecorder",
                "DCIM/DenRecorder",
                "Movies",
                "Download"
        };
        final String[] items = new String[presets.length + 2];
        int checked = -1;
        for (int i = 0; i < presets.length; i++) {
            items[i] = presets[i];
            if (presets[i].equals(saveFolder())) checked = i;
        }
        items[presets.length] = getString(R.string.folder_browse);
        items[presets.length + 1] = getString(R.string.folder_custom);
        showChoices(getString(R.string.title_folder), items, checked, which -> {
            if (which < presets.length) {
                applySaveFolder(presets[which]);
            } else if (which == presets.length) {
                openFolderPicker();
            } else {
                showFolderInput();
            }
        });
    }

    /** The phone's own folder browser, so no folder has to be typed by hand. */
    private void openFolderPicker() {
        try {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(pick, REQ_FOLDER);
        } catch (Exception e) {
            status(R.string.folder_browse_unavailable, RED);
        }
    }

    /**
     * Turns the picked folder into the relative path MediaStore writes to.
     * Only the phone's own storage has one; a card or a cloud folder has not.
     */
    private String folderFromTree(Uri tree) {
        try {
            String docId = android.provider.DocumentsContract.getTreeDocumentId(tree);
            if (docId == null) return null;
            int colon = docId.indexOf(':');
            String root = colon < 0 ? docId : docId.substring(0, colon);
            String path = colon < 0 ? "" : docId.substring(colon + 1);
            if (!"primary".equalsIgnoreCase(root)) return null;
            path = path.replaceAll("^/+", "").replaceAll("/+$", "");
            return path.isEmpty() ? null : path;
        } catch (Exception e) {
            return null;
        }
    }

    private void showFolderInput() {
        final EditText input = new EditText(this);
        input.setText(saveFolder());
        input.setHint(getString(R.string.folder_input_hint));
        input.setTextColor(TEXT);
        input.setHintTextColor(FAINT);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(15));
        input.setBackground(round(NAV_ACTIVE, 10, BORDER));
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        input.setSingleLine(true);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setSelection(input.getText().length());

        showCustomCard(getString(R.string.title_folder), input,
                getString(R.string.dialog_save),
                () -> {
                    String value = input.getText().toString().trim();
                    value = value.replaceAll("^/+", "").replaceAll("/+$", "");
                    if (value.isEmpty() || value.contains("..")) {
                        Toast.makeText(this, R.string.folder_invalid, Toast.LENGTH_SHORT).show();
                        return false;
                    }
                    applySaveFolder(value);
                    return true;
                },
                getString(R.string.dialog_cancel), null);
    }

    private void applySaveFolder(String folder) {
        prefs.edit().putString("saveFolder", folder).apply();
        updateStorageValue();
        status(getString(R.string.status_folder_changed, folder), MUTED);
        if (screen == 2) loadRecordings();
    }

    private void updateStorageValue() {
        setValue(storageValueView, saveFolder());
    }

    // ---------- Screen orientation ----------

    /**
     * The rotation the screen is kept in while a recording runs. It is locked
     * for the whole recording (the phone's own rotation setting is restored
     * afterwards), so a finished video keeps one orientation.
     */
    private void chooseOrientation() {
        final String[] values = {"auto", "portrait", "landscape"};
        final String[] names = {
                getString(R.string.orientation_auto),
                getString(R.string.orientation_portrait),
                getString(R.string.orientation_landscape)
        };
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(orientation)) checked = i;
        }
        showChoices(getString(R.string.title_orientation), names, checked, which -> {
            orientation = values[which];
            prefs.edit().putString("orientation", orientation).apply();
            updateOrientationValue();
            if (!"auto".equals(orientation) && !RotationLock.usable(this)) {
                showCard(getString(R.string.orientation_permission_title),
                        getString(R.string.orientation_permission_body),
                        getString(R.string.orientation_permission_grant),
                        this::requestRotationPermission,
                        getString(R.string.orientation_permission_later), null);
            }
        });
    }

    /** Android needs this special grant before an app may change rotation. */
    private void requestRotationPermission() {
        try {
            startActivityForResult(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:" + getPackageName())), REQ_WRITE_SETTINGS);
        } catch (Exception e) {
            try {
                startActivityForResult(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS),
                        REQ_WRITE_SETTINGS);
            } catch (Exception ignored) {
                status(R.string.orientation_permission_unavailable, RED);
            }
        }
    }

    private void updateOrientationValue() {
        if (orientationValueView == null) return;
        int res = "portrait".equals(orientation) ? R.string.orientation_portrait
                : "landscape".equals(orientation) ? R.string.orientation_landscape
                : R.string.orientation_auto;
        setValue(orientationValueView, getString(res));
        updateHomeUi();
    }

    // ---------- Drawing on screen ----------

    /**
     * The floating button with rectangle, circle, pause and stop. Android needs
     * the "display over other apps" grant before anything can be drawn.
     */
    private void onDrawSwitch(ShadcnSwitch toggle, boolean on) {
        drawOverlay = on;
        prefs.edit().putBoolean("drawOverlay", drawOverlay).apply();
        updateDrawValue();
        if (drawOverlay && !DrawOverlayService.canDraw(this)) {
            showCard(getString(R.string.draw_permission_title),
                    getString(R.string.draw_permission_body),
                    getString(R.string.draw_permission_grant),
                    this::requestOverlayPermission,
                    getString(R.string.draw_permission_later), null);
        }
    }

    private String[] drawSizeLabels() {
        return new String[]{
                getString(R.string.draw_size_small),
                getString(R.string.draw_size_medium),
                getString(R.string.draw_size_large),
                getString(R.string.draw_size_huge)
        };
    }

    private void chooseDrawSize() {
        String[] sizes = drawSizeLabels();
        showChoices(getString(R.string.title_draw_size), sizes,
                Math.max(0, Math.min(sizes.length - 1, drawSize)), which -> {
                    drawSize = which;
                    prefs.edit().putInt("drawSize", drawSize).apply();
                    updateDrawSizeValue();
                    DrawOverlayService.refreshSize(this);
                });
    }

    private void updateDrawSizeValue() {
        if (drawSizeValueView == null) return;
        String[] sizes = drawSizeLabels();
        setValue(drawSizeValueView, sizes[Math.max(0, Math.min(sizes.length - 1, drawSize))]);
    }

    /** Always in sight, or faded away while nobody uses it. */
    private void chooseDrawMode() {
        String[] modes = {
                getString(R.string.draw_mode_always),
                getString(R.string.draw_mode_fade)
        };
        showChoices(getString(R.string.title_draw_mode), modes, drawAutoHide ? 1 : 0, which -> {
            drawAutoHide = which == 1;
            prefs.edit().putBoolean("drawAutoHide", drawAutoHide).apply();
            updateDrawModeValue();
            DrawOverlayService.refreshMode(this);
        });
    }

    private void chooseScreenOff() {
        String[] modes = {
                getString(R.string.screen_off_stop),
                getString(R.string.screen_off_resume)
        };
        showChoices(getString(R.string.title_screen_off), modes,
                "resume".equals(screenOffAction) ? 1 : 0, which -> {
            screenOffAction = which == 1 ? "resume" : "stop";
            prefs.edit().putString("screenOffAction", screenOffAction).apply();
            updateScreenOffValue();
        });
    }

    private void updateScreenOffValue() {
        if (screenOffValueView == null) return;
        setValue(screenOffValueView, getString("resume".equals(screenOffAction)
                ? R.string.screen_off_resume : R.string.screen_off_stop));
    }

    private void updateDrawModeValue() {
        if (drawModeValueView == null) return;
        setValue(drawModeValueView, getString(drawAutoHide
                ? R.string.draw_mode_fade : R.string.draw_mode_always));
    }

    private void requestOverlayPermission() {
        requestOverlayPermission(REQ_OVERLAY);
    }

    private void requestOverlayPermission(int requestCode) {
        try {
            startActivityForResult(new Intent(
                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())), requestCode);
        } catch (Exception e) {
            status(R.string.draw_permission_unavailable, RED);
        }
    }

    private void onMarkerSwitch(ShadcnSwitch toggle, boolean on) {
        markerButton = on;
        prefs.edit().putBoolean("markerButton", markerButton).apply();
        // The running recording updates its island, notification and toolbar
        // flag straight away; the next recording reads the same preference.
        DrawOverlayService.refreshControls(this);
    }

    private void updateDrawValue() {
        if (drawSwitch != null) drawSwitch.setChecked(drawOverlay, false);
        if (markerSwitch != null) markerSwitch.setChecked(markerButton, false);
        if (drawNeedHint != null) {
            boolean need = drawOverlay && !DrawOverlayService.canDraw(this);
            drawNeedHint.setVisibility(need ? View.VISIBLE : View.GONE);
        }
    }

    private void chooseBitrate() {
        if (blockWhileRecording()) return;
        final int[] base = {15, 20, 25, 32, 40, 50};
        int cap = perfMode ? ScreenRecorder.GAMING_MAX_BITRATE_MBPS : Integer.MAX_VALUE;
        java.util.ArrayList<Integer> options = new java.util.ArrayList<>();
        for (int v : base) {
            int effective = Math.min(v, cap);
            if (!options.contains(effective)) options.add(effective);
        }
        final int[] values = new int[options.size()];
        final String[] names = new String[values.length];
        int currentEffective = Math.min(bitrateMbps, cap);
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            values[i] = options.get(i);
            names[i] = getString(R.string.value_mbps_with_size, values[i],
                    Math.max(1, Math.round(values[i] * 7.5f)));
            if (values[i] == currentEffective) checked = i;
        }
        showChoices(getString(R.string.title_quality), names, checked, which -> {
            bitrateMbps = values[which];
            prefs.edit().putInt("bitrateMbps", bitrateMbps).apply();
            updateQualityValues();
        });
    }

    private void chooseFps() {
        if (blockWhileRecording()) return;
        final int[] values = {30, 60, 90, 120};
        final String[] names = new String[values.length];
        int checked = 1;
        for (int i = 0; i < values.length; i++) {
            names[i] = getString(R.string.value_fps, values[i]);
            if (values[i] == videoFps) checked = i;
        }
        showChoices(getString(R.string.title_fps), names, checked, which -> {
            videoFps = values[which];
            prefs.edit().putInt("fps", videoFps).apply();
            updateQualityValues();
        });
    }

    /**
     * Caps the recording at 60 fps so a game running next to it keeps its
     * frame rate. Turning it off lets the picked frame rate through.
     */
    private void onPerformanceSwitch(ShadcnSwitch toggle, boolean on) {
        if (blockWhileRecording()) {
            toggle.setChecked(perfMode, true);
            return;
        }
        perfMode = on;
        prefs.edit().putBoolean("perfMode", perfMode).apply();
        if (perfMode) {
            DrawOverlayService.stop(this);
            RegionPickerService.stop(this);
        }
        updateCleanSubVisibility(true);
        updateQualityValues();
        status(perfMode ? R.string.performance_on : R.string.performance_off, MUTED);
    }

    // ---------- Background-app cleaner ----------

    private boolean cleanAnimating;

    /** Syncs the child group state when performance mode changes elsewhere. */
    private void syncCleanSubVisibility() {
        if (cleanSubGroup == null || cleanAnimating) return;
        cleanSubGroup.setVisibility(perfMode ? View.VISIBLE : View.GONE);
        cleanSubGroup.setAlpha(1f);
        cleanSubGroup.setEnabled(perfMode);
    }

    /** Folds the indented cleaner rows away smoothly when performance is off. */
    private void updateCleanSubVisibility(boolean animate) {
        if (cleanSubGroup == null) return;
        cleanSubGroup.animate().cancel();
        final int want = perfMode ? View.VISIBLE : View.GONE;
        if (!animate) {
            cleanAnimating = false;
            cleanSubGroup.setVisibility(want);
            cleanSubGroup.setAlpha(perfMode ? 1f : 0.45f);
            cleanSubGroup.setEnabled(perfMode);
            return;
        }
        if (cleanSubGroup.getVisibility() == want) {
            cleanSubGroup.setAlpha(1f);
            cleanSubGroup.setEnabled(perfMode);
            return;
        }
        cleanAnimating = true;
        if (perfMode) {
            cleanSubGroup.setVisibility(View.VISIBLE);
            cleanSubGroup.setEnabled(true);
            cleanSubGroup.setAlpha(0f);
            cleanSubGroup.animate().alpha(1f).setDuration(180).withEndAction(() -> {
                cleanAnimating = false;
                cleanSubGroup.setAlpha(1f);
            }).start();
        } else {
            cleanSubGroup.setEnabled(false);
            cleanSubGroup.animate().alpha(0.45f).setDuration(130).withEndAction(() -> {
                if (!perfMode && cleanSubGroup != null) {
                    cleanSubGroup.setVisibility(View.GONE);
                    cleanSubGroup.setAlpha(1f);
                }
                cleanAnimating = false;
            }).start();
        }
    }

    private void onCleanBgSwitch(ShadcnSwitch toggle, boolean on) {
        if (blockWhileRecording()) {
            toggle.setChecked(GameCleaner.isCleanEnabled(this), true);
            return;
        }
        if (on && GameCleaner.selectedPackages(this).isEmpty()) {
            // Default off until apps are picked: open the picker right away.
            toggle.setChecked(false, true);
            openCleanAppPicker();
            return;
        }
        GameCleaner.setCleanEnabled(this, on);
        refreshCleanupUi();
    }

    private void onAutoDndSwitch(ShadcnSwitch toggle, boolean on) {
        if (blockWhileRecording()) {
            toggle.setChecked(GameCleaner.isAutoDnd(this), true);
            return;
        }
        GameCleaner.setAutoDnd(this, on);
    }

    private void chooseCleanMode() {
        showCleanModeSheet();
    }

    private void onCleanerStateChanged() {
        if (!isFinishing()) refreshCleanupUi();
    }

    /** Repaints every cleaner row and warning card from durable state. */
    private void refreshCleanupUi() {
        if (cleanModeValueView != null) {
            setValue(cleanModeValueView, getString(
                    GameCleaner.MODE_SUSPEND.equals(GameCleaner.cleanMode(this))
                            ? R.string.clean_mode_suspend_value
                            : R.string.clean_mode_force_value));
        }
        int selectedCount = GameCleaner.selectedPackages(this).size();
        if (cleanAppsValueView != null) {
            setValue(cleanAppsValueView, selectedCount > 0
                    ? getString(R.string.clean_apps_selected, selectedCount)
                    : getString(R.string.clean_apps_none));
        }
        if (cleanBgSwitch != null) {
            cleanBgSwitch.setChecked(GameCleaner.isCleanEnabled(this) && selectedCount > 0, false);
        }
        if (autoDndSwitch != null) {
            autoDndSwitch.setChecked(GameCleaner.isAutoDnd(this), false);
        }
        updateCleanWarnings();
    }

    private void updateCleanWarnings() {
        int pending = GameCleaner.suspendedPackages(this).size();
        boolean ready = ShizukuBridge.canRunShell();
        for (CleanWarning warning : cleanWarnings) {
            if (warning == null || warning.card == null) continue;
            if (pending <= 0) {
                warning.card.setVisibility(View.GONE);
                continue;
            }
            warning.card.setVisibility(View.VISIBLE);
            warning.message.setText(getString(ready
                    ? R.string.cleaner_pending_warning_ready
                    : R.string.cleaner_pending_warning, pending));
            warning.adb.setVisibility(ready ? View.GONE : View.VISIBLE);
            warning.adb.setText(getString(R.string.cleaner_pending_adb_hint,
                    getString(R.string.cleaner_adb_command_hint)));
            warning.button.setText(ready
                    ? getString(R.string.cleaner_unlock_button, pending)
                    : getString(R.string.cleaner_try_unlock));
        }
    }

    private static final class CleanWarning {
        LinearLayout card;
        TextView message;
        TextView adb;
        Button button;
    }

    /** Amber warning card shown at the top of Ghi hình/Shizuku and under the switch. */
    private LinearLayout createCleanWarningCard() {
        final CleanWarning warning = new CleanWarning();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(round(0x22F59E0B, 14, 0x66F59E0B));
        card.setVisibility(View.GONE);
        warning.card = card;

        TextView message = label("", 13, AMBER, true);
        message.setLineSpacing(dp(2), 1f);
        card.addView(message, lp(MATCH, WRAP, 0, 0, 0, 0));
        warning.message = message;

        TextView adb = label("", 11, MUTED, false);
        adb.setSingleLine(true);
        adb.setEllipsize(android.text.TextUtils.TruncateAt.END);
        adb.setPadding(0, dp(5), 0, 0);
        adb.setVisibility(View.GONE);
        card.addView(adb, lp(MATCH, WRAP, 0, 0, 0, 0));
        warning.adb = adb;

        Button button = new Button(this);
        button.setAllCaps(false);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(13));
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setStateListAnimator(null);
        button.setBackground(round(AMBER, 10, 0));
        button.setTextColor(Color.parseColor("#18181B"));
        button.setOnClickListener(v -> onUnlockPendingClick());
        card.addView(button, lp(MATCH, dp(38), 0, 10, 0, 0));
        warning.button = button;

        cleanWarnings.add(warning);
        return card;
    }

    private void onUnlockPendingClick() {
        int pending = GameCleaner.suspendedPackages(this).size();
        if (pending <= 0) {
            refreshCleanupUi();
            return;
        }
        if (!ShizukuBridge.canRunShell()) {
            showCard(getString(R.string.cleaner_unlock_need_title),
                    getString(R.string.cleaner_unlock_need_body, pending,
                            GameCleaner.adbUnlockHint()),
                    getString(R.string.cleaner_unlock_all_now),
                    this::onUnlockAllNowClick,
                    getString(R.string.island_open_shizuku), this::openShizukuApp);
            return;
        }
        unlockPendingNow();
    }

    private void onUnlockAllNowClick() {
        if (!ShizukuBridge.canRunShell()) {
            Toast.makeText(this, R.string.cleaner_shizuku_not_ready,
                    Toast.LENGTH_SHORT).show();
            refreshCleanupUi();
            return;
        }
        unlockPendingNow();
    }

    private void unlockPendingNow() {
        GameCleaner.unsuspendAllPending(this, (unlocked, remaining, ready) -> {
            if (isFinishing()) return;
            refreshCleanupUi();
            if (unlocked > 0) {
                Toast.makeText(this, getString(R.string.cleaner_unlock_done, unlocked),
                        Toast.LENGTH_SHORT).show();
            }
            if (remaining > 0) {
                Toast.makeText(this, getString(R.string.cleaner_unlock_partial, remaining),
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    // ---------- Cleaner bottom sheets ----------

    /** Shared bottom sheet chrome: transparent window, rounded card, slide in, drag down to close. */
    private Dialog showBottomSheet(CharSequence title, View content) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final SwipeDismissSheet sheet = new SwipeDismissSheet(this, () -> {
            if (dialog.isShowing()) dialog.dismiss();
        });
        sheet.setBackground(round(CARD, 20, BORDER));
        sheet.setPadding(dp(16), dp(12), dp(16), dp(14));
        sheet.setElevation(dp(12));

        View handle = new View(this);
        handle.setBackground(round(BORDER, 3, 0));
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(dp(36), dp(4));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        sheet.addView(handle, handleParams);

        if (title != null && title.length() > 0) {
            TextView titleView = label(title, 16, TEXT, true);
            titleView.setSingleLine(true);
            titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(MATCH, WRAP);
            titleParams.setMargins(0, dp(10), 0, dp(8));
            sheet.addView(titleView, titleParams);
        } else {
            View spacer = new View(this);
            sheet.addView(spacer, new LinearLayout.LayoutParams(MATCH, dp(8)));
        }
        sheet.addView(content, new LinearLayout.LayoutParams(MATCH, WRAP));

        // Full-height transparent holder so the sheet has room to slide down
        // when dragged; a tap above it on the dim area closes the sheet too.
        FrameLayout holder = new FrameLayout(this);
        holder.setClipChildren(false);
        holder.setPadding(dp(6), dp(6), dp(6), Math.max(dp(6), insetBottom));
        holder.setOnClickListener(v -> dismissSheetSmoothly(dialog, sheet));
        holder.addView(sheet, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM));
        dialog.setContentView(holder, new FrameLayout.LayoutParams(MATCH, MATCH));

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.55f);
            window.setGravity(Gravity.BOTTOM);
        }
        dialog.show();
        if (window != null) {
            window.setLayout(MATCH, MATCH);
            window.setGravity(Gravity.BOTTOM);
        }
        sheet.setTranslationY(dp(40));
        sheet.setAlpha(0f);
        sheet.animate().translationY(0f).alpha(1f).setDuration(200)
                .setInterpolator(new DecelerateInterpolator()).start();
        return dialog;
    }

    private void dismissSheetSmoothly(Dialog dialog, View sheet) {
        if (dialog == null || !dialog.isShowing()) return;
        sheet.animate().cancel();
        float target = sheet.getHeight() > 0 ? sheet.getHeight() + dp(48) : dp(480);
        sheet.animate().translationY(target).setDuration(180)
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .withEndAction(() -> {
                    if (dialog.isShowing()) dialog.dismiss();
                }).start();
    }

    private void showCleanModeSheet() {
        final Dialog[] ref = new Dialog[1];
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        final boolean suspend = GameCleaner.MODE_SUSPEND.equals(GameCleaner.cleanMode(this));

        content.addView(cleanModeOption(
                getString(R.string.clean_mode_force_title),
                getString(R.string.clean_mode_force_badge),
                getString(R.string.clean_mode_force_desc),
                !suspend, () -> {
                    GameCleaner.setCleanMode(this, GameCleaner.MODE_FORCE);
                    if (ref[0] != null) ref[0].dismiss();
                    refreshCleanupUi();
                }), lp(MATCH, WRAP, 0, 0, 0, 8));
        content.addView(cleanModeOption(
                getString(R.string.clean_mode_suspend_title),
                getString(R.string.clean_mode_suspend_badge),
                getString(R.string.clean_mode_suspend_desc),
                suspend, () -> {
                    GameCleaner.setCleanMode(this, GameCleaner.MODE_SUSPEND);
                    if (ref[0] != null) ref[0].dismiss();
                    refreshCleanupUi();
                }), lp(MATCH, WRAP, 0, 0, 0, 2));

        ref[0] = showBottomSheet(getString(R.string.clean_mode_sheet_title), content);
    }

    private View cleanModeOption(String title, String badge, String desc,
                                 boolean selected, Runnable onPick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackground(round(selected ? NAV_ACTIVE : CARD, 12, selected ? 0 : BORDER));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> onPick.run());

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView titleView = label(title, 14, TEXT, true);
        titleView.setSingleLine(true);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        top.addView(titleView, new LinearLayout.LayoutParams(0, WRAP, 1f));

        TextView badgeView = label(badge, 10.5f, selected ? PRIMARY_FG : MUTED, true);
        badgeView.setSingleLine(true);
        badgeView.setPadding(dp(7), dp(3), dp(7), dp(3));
        badgeView.setBackground(round(selected ? PRIMARY : NAV_ACTIVE, 10, 0));
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        badgeParams.setMargins(dp(8), 0, 0, 0);
        top.addView(badgeView, badgeParams);
        if (selected) {
            TextView check = label("✓", 13, PRIMARY, true);
            LinearLayout.LayoutParams checkParams = new LinearLayout.LayoutParams(WRAP, WRAP);
            checkParams.setMargins(dp(6), 0, 0, 0);
            top.addView(check, checkParams);
        }
        row.addView(top, lp(MATCH, WRAP, 0, 0, 0, 0));

        TextView descView = label(desc, 12, MUTED, false);
        descView.setLineSpacing(dp(2), 1f);
        row.addView(descView, lp(MATCH, WRAP, 0, 4, 0, 0));
        return row;
    }

    private boolean isCompactCleanSheet() {
        if (rootView != null && rootView.getWidth() > 0) {
            float density = getResources().getDisplayMetrics().density;
            return rootView.getWidth() / density < 360f;
        }
        DisplayMetrics dm = getResources().getDisplayMetrics();
        return dm.widthPixels > 0 && (dm.widthPixels / dm.density) < 360f;
    }

    private void openCleanAppPicker() {
        showCleanAppPicker();
    }

    /** Bottom sheet "Chọn app cần dọn" with search, chips and compact layout. */
    private void showCleanAppPicker() {
        final Dialog[] dialogRef = new Dialog[1];
        final FrameLayout host = new FrameLayout(this);
        if (cleanAppsCache != null) {
            host.addView(buildCleanAppPickerContent(dialogRef, cleanAppsCache),
                    new FrameLayout.LayoutParams(MATCH, WRAP));
        } else {
            host.addView(buildCleanPickerLoading(),
                    new FrameLayout.LayoutParams(MATCH, WRAP));
        }
        dialogRef[0] = showBottomSheet(null, host);
        if (cleanAppsCache == null) {
            withCleanApps(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (dialogRef[0] == null || !dialogRef[0].isShowing()) return;
                host.removeAllViews();
                host.addView(buildCleanAppPickerContent(dialogRef, cleanAppsCache),
                        new FrameLayout.LayoutParams(MATCH, WRAP));
            });
        }
    }

    /** The sheet appears at once with a spinner while the app list loads. */
    private View buildCleanPickerLoading() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView title = label(getString(R.string.clean_picker_title), 16, TEXT, true);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        box.addView(title, lp(MATCH, WRAP, 0, 0, 0, 0));

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        center.setPadding(0, dp(34), 0, dp(32));
        ProgressBar spinner = new ProgressBar(this);
        spinner.setIndeterminate(true);
        try {
            spinner.setIndeterminateTintList(
                    android.content.res.ColorStateList.valueOf(PRIMARY));
        } catch (Throwable ignored) { }
        center.addView(spinner, new LinearLayout.LayoutParams(dp(30), dp(30)));
        TextView text = label(getString(R.string.clean_picker_loading), 13, MUTED, false);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        textParams.setMargins(0, dp(12), 0, 0);
        center.addView(text, textParams);
        box.addView(center, new LinearLayout.LayoutParams(MATCH, WRAP));
        return box;
    }

    /** Reads the third-party app list off the UI thread and calls back on it. */
    private void withCleanApps(final Runnable onReady) {
        if (cleanAppsCache != null) {
            onReady.run();
            return;
        }
        cleanAppsWaiters.add(onReady);
        if (cleanAppsLoading) return;
        cleanAppsLoading = true;
        cleanAppsExecutor.execute(() -> {
            List<GameCleaner.AppEntry> loaded = null;
            try {
                loaded = GameCleaner.loadThirdPartyApps(MainActivity.this);
            } catch (Throwable ignored) { }
            final List<GameCleaner.AppEntry> ready = loaded == null
                    ? new ArrayList<GameCleaner.AppEntry>() : loaded;
            handler.post(() -> {
                cleanAppsCache = ready;
                cleanAppsLoading = false;
                if (isFinishing() || isDestroyed()) {
                    cleanAppsWaiters.clear();
                    return;
                }
                List<Runnable> waiters = new ArrayList<>(cleanAppsWaiters);
                cleanAppsWaiters.clear();
                for (Runnable waiter : waiters) {
                    try {
                        waiter.run();
                    } catch (Throwable ignored) { }
                }
            });
        });
    }

    private View buildCleanAppPickerContent(final Dialog[] dialogRef,
                                            final List<GameCleaner.AppEntry> apps) {
        final boolean compact = isCompactCleanSheet();
        final Set<String> selected = new HashSet<>(GameCleaner.selectedPackages(this));
        final int[] filterMode = {0}; // 0 = all, 1 = selected
        final Map<String, View> rowViews = new HashMap<>();
        final Map<String, View> rowDividers = new HashMap<>();
        final Map<String, TextView> warningViews = new HashMap<>();
        final Map<String, FrameLayout> boxes = new HashMap<>();
        final Map<String, ImageView> checks = new HashMap<>();

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        // Header: title + Bỏ chọn / Lưu (N)
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label(getString(R.string.clean_picker_title), 16, TEXT, true);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        header.addView(title, new LinearLayout.LayoutParams(0, WRAP, 1f));

        final TextView clearButton = label(getString(R.string.clean_picker_clear), 12.5f, MUTED, true);
        clearButton.setPadding(dp(8), dp(7), dp(8), dp(7));
        clearButton.setClickable(true);
        clearButton.setFocusable(true);
        clearButton.setBackground(round(NAV_ACTIVE, 10, 0));
        header.addView(clearButton, new LinearLayout.LayoutParams(WRAP, WRAP));

        final TextView saveButton = label(getString(R.string.clean_picker_save, selected.size()),
                12.5f, PRIMARY_FG, true);
        saveButton.setPadding(dp(10), dp(7), dp(10), dp(7));
        saveButton.setClickable(true);
        saveButton.setFocusable(true);
        saveButton.setBackground(round(PRIMARY, 10, 0));
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        saveParams.setMargins(dp(6), 0, 0, 0);
        header.addView(saveButton, saveParams);
        content.addView(header, lp(MATCH, WRAP, 0, 0, 0, 10));

        // Search field
        final EditText search = new EditText(this);
        search.setHint(getString(R.string.clean_picker_search));
        search.setSingleLine(true);
        search.setTextColor(TEXT);
        search.setHintTextColor(FAINT);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(13));
        search.setBackground(round(NAV_ACTIVE, 11, 0));
        search.setPadding(dp(12), dp(9), dp(12), dp(9));
        content.addView(search, lp(MATCH, WRAP, 0, 0, 0, 8));

        // Filter chips
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER_VERTICAL);
        final TextView allChip = label(getString(R.string.clean_picker_all), 12, MUTED, true);
        final TextView selectedChip = label(getString(R.string.clean_picker_selected, selected.size()),
                12, MUTED, true);
        setupPickerChip(allChip);
        setupPickerChip(selectedChip);
        chips.addView(allChip, new LinearLayout.LayoutParams(WRAP, WRAP));
        LinearLayout.LayoutParams selChipParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        selChipParams.setMargins(dp(6), 0, 0, 0);
        chips.addView(selectedChip, selChipParams);
        content.addView(chips, lp(MATCH, WRAP, 0, 0, 0, 6));

        // Flat list with inset dividers
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        final TextView emptyView = label(getString(R.string.clean_picker_empty), 13, MUTED, false);
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setPadding(0, dp(20), 0, dp(20));
        emptyView.setVisibility(View.GONE);

        for (final GameCleaner.AppEntry entry : apps) {
            final LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(9), dp(2), dp(9));
            row.setClickable(true);
            row.setFocusable(true);

            ImageView icon = new ImageView(this);
            if (entry.icon != null) icon.setImageDrawable(entry.icon);
            else icon.setImageResource(R.drawable.ic_record);
            row.addView(icon, new LinearLayout.LayoutParams(dp(34), dp(34)));

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, WRAP, 1f);
            textParams.setMargins(dp(12), 0, dp(8), 0);
            row.addView(textCol, textParams);

            TextView nameView = label(entry.label, 14, TEXT, false);
            nameView.setSingleLine(true);
            nameView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            textCol.addView(nameView, lp(MATCH, WRAP, 0, 0, 0, 0));

            final TextView warningView = label("", 11, AMBER, true);
            warningView.setSingleLine(true);
            warningView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            warningView.setVisibility(View.GONE);
            textCol.addView(warningView, lp(MATCH, WRAP, 0, 2, 0, 0));
            warningViews.put(entry.packageName, warningView);

            if (!compact) {
                TextView pkgView = label(entry.packageName, 11, FAINT, false);
                pkgView.setSingleLine(true);
                pkgView.setEllipsize(android.text.TextUtils.TruncateAt.END);
                textCol.addView(pkgView, lp(MATCH, WRAP, 0, 1, 0, 0));
            }

            final FrameLayout box = new FrameLayout(this);
            final ImageView check = new ImageView(this);
            check.setImageResource(R.drawable.ic_check);
            check.setColorFilter(Color.WHITE);
            FrameLayout.LayoutParams checkParams = new FrameLayout.LayoutParams(dp(14), dp(14));
            checkParams.gravity = Gravity.CENTER;
            box.addView(check, checkParams);
            row.addView(box, new LinearLayout.LayoutParams(dp(24), dp(24)));
            boxes.put(entry.packageName, box);
            checks.put(entry.packageName, check);

            rowViews.put(entry.packageName, row);
            View divider = new View(this);
            divider.setBackgroundColor(BORDER);
            rowDividers.put(entry.packageName, divider);

            row.setOnClickListener(v -> {
                if (selected.contains(entry.packageName)) selected.remove(entry.packageName);
                else selected.add(entry.packageName);
                updatePickerRow(entry.packageName, selected.contains(entry.packageName),
                        compact, boxes, checks, warningViews);
                updatePickerHeader(saveButton, selectedChip, selected.size());
                reorderPickerList(list, apps, selected, rowViews, rowDividers);
                applyPickerFilter(filterMode[0], search.getText().toString(), selected,
                        rowViews, rowDividers, warningViews);
                updatePickerEmpty(emptyView, rowViews);
            });
        }

        MaxHeightScrollView scroller = new MaxHeightScrollView(this,
                Math.max(dp(160), dialogMaxHeight() - dp(230)));
        scroller.setVerticalScrollBarEnabled(false);
        scroller.addView(list, new ScrollView.LayoutParams(MATCH, WRAP));
        content.addView(scroller, new LinearLayout.LayoutParams(MATCH, WRAP));
        content.addView(emptyView, lp(MATCH, WRAP, 0, 0, 0, 0));

        // Paint the initial state: selected apps first, then A-Z.
        for (GameCleaner.AppEntry entry : apps) {
            updatePickerRow(entry.packageName, selected.contains(entry.packageName),
                    compact, boxes, checks, warningViews);
        }
        reorderPickerList(list, apps, selected, rowViews, rowDividers);
        applyPickerFilter(0, "", selected, rowViews, rowDividers, warningViews);
        updatePickerEmpty(emptyView, rowViews);
        updatePickerChips(allChip, selectedChip, 0);
        updatePickerHeader(saveButton, selectedChip, selected.size());

        allChip.setOnClickListener(v -> {
            filterMode[0] = 0;
            updatePickerChips(allChip, selectedChip, filterMode[0]);
            applyPickerFilter(filterMode[0], search.getText().toString(), selected,
                    rowViews, rowDividers, warningViews);
            updatePickerEmpty(emptyView, rowViews);
        });
        selectedChip.setOnClickListener(v -> {
            filterMode[0] = 1;
            updatePickerChips(allChip, selectedChip, filterMode[0]);
            applyPickerFilter(filterMode[0], search.getText().toString(), selected,
                    rowViews, rowDividers, warningViews);
            updatePickerEmpty(emptyView, rowViews);
        });
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                applyPickerFilter(filterMode[0], s == null ? "" : s.toString(), selected,
                        rowViews, rowDividers, warningViews);
                updatePickerEmpty(emptyView, rowViews);
            }
            @Override public void afterTextChanged(android.text.Editable s) { }
        });
        clearButton.setOnClickListener(v -> {
            selected.clear();
            for (GameCleaner.AppEntry entry : apps) {
                updatePickerRow(entry.packageName, false, compact, boxes, checks, warningViews);
            }
            updatePickerHeader(saveButton, selectedChip, 0);
            reorderPickerList(list, apps, selected, rowViews, rowDividers);
            applyPickerFilter(filterMode[0], search.getText().toString(), selected,
                    rowViews, rowDividers, warningViews);
            updatePickerEmpty(emptyView, rowViews);
        });
        saveButton.setOnClickListener(v -> {
            GameCleaner.setSelectedPackages(this, selected);
            if (dialogRef[0] != null) dialogRef[0].dismiss();
            refreshCleanupUi();
        });

        // The header inside content carries the title and the action buttons,
        // so the sheet chrome adds only its handle and card around it.
        return content;
    }

    /** Moves selected apps above the unselected ones, keeping A-Z inside each group. */
    private void reorderPickerList(LinearLayout list, List<GameCleaner.AppEntry> apps,
                                   Set<String> selected, Map<String, View> rowViews,
                                   Map<String, View> rowDividers) {
        list.removeAllViews();
        for (int pass = 0; pass < 2; pass++) {
            boolean wantSelected = pass == 0;
            for (GameCleaner.AppEntry entry : apps) {
                if (selected.contains(entry.packageName) != wantSelected) continue;
                View row = rowViews.get(entry.packageName);
                if (row != null) list.addView(row, lp(MATCH, WRAP, 0, 0, 0, 0));
                View divider = rowDividers.get(entry.packageName);
                if (divider != null) {
                    LinearLayout.LayoutParams divParams = new LinearLayout.LayoutParams(MATCH, 1);
                    divParams.setMargins(dp(46), 0, 0, 0);
                    list.addView(divider, divParams);
                }
            }
        }
    }

    private void setupPickerChip(TextView chip) {
        chip.setSingleLine(true);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(12), dp(6), dp(12), dp(6));
        chip.setClickable(true);
        chip.setFocusable(true);
    }

    private void updatePickerChips(TextView allChip, TextView selectedChip, int mode) {
        allChip.setTextColor(mode == 0 ? PRIMARY_FG : MUTED);
        allChip.setBackground(round(mode == 0 ? PRIMARY : NAV_ACTIVE, 14, 0));
        selectedChip.setTextColor(mode == 1 ? PRIMARY_FG : MUTED);
        selectedChip.setBackground(round(mode == 1 ? PRIMARY : NAV_ACTIVE, 14, 0));
    }

    private void updatePickerHeader(TextView saveButton, TextView selectedChip, int count) {
        saveButton.setText(getString(R.string.clean_picker_save, count));
        selectedChip.setText(getString(R.string.clean_picker_selected, count));
    }

    private void updatePickerRow(String packageName, boolean checked, boolean compact,
                                 Map<String, FrameLayout> boxes, Map<String, ImageView> checks,
                                 Map<String, TextView> warningViews) {
        FrameLayout box = boxes.get(packageName);
        ImageView check = checks.get(packageName);
        if (box != null && check != null) {
            box.setBackground(round(checked ? PRIMARY : CARD, 6, checked ? 0 : BORDER));
            check.setVisibility(checked ? View.VISIBLE : View.INVISIBLE);
        }
        TextView warning = warningViews.get(packageName);
        if (warning != null) {
            int warnRes = checked ? GameCleaner.warningFor(this, packageName) : 0;
            if (warnRes != 0) {
                warning.setText(warnRes);
                warning.setVisibility(View.VISIBLE);
            } else {
                warning.setVisibility(View.GONE);
            }
        }
    }

    private void applyPickerFilter(int mode, String query, Set<String> selected,
                                   Map<String, View> rowViews, Map<String, View> rowDividers,
                                   Map<String, TextView> warningViews) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.getDefault());
        for (Map.Entry<String, View> item : rowViews.entrySet()) {
            String pkg = item.getKey();
            boolean pkgMatch = q.isEmpty()
                    || pkg.toLowerCase(Locale.getDefault()).contains(q);
            // Search also matches the visible app label (first text in the column).
            boolean labelMatch = false;
            View row = item.getValue();
            if (row instanceof LinearLayout) {
                View textCol = ((LinearLayout) row).getChildAt(1);
                if (textCol instanceof LinearLayout && ((LinearLayout) textCol).getChildCount() > 0) {
                    View first = ((LinearLayout) textCol).getChildAt(0);
                    if (first instanceof TextView) {
                        labelMatch = ((TextView) first).getText().toString()
                                .toLowerCase(Locale.getDefault()).contains(q);
                    }
                }
            }
            boolean visible = (pkgMatch || labelMatch)
                    && (mode == 0 || selected.contains(pkg));
            item.getValue().setVisibility(visible ? View.VISIBLE : View.GONE);
            View divider = rowDividers.get(pkg);
            if (divider != null) {
                divider.setVisibility(visible ? View.VISIBLE : View.GONE);
            }
        }
    }

    private void updatePickerEmpty(TextView emptyView, Map<String, View> rowViews) {
        boolean any = false;
        for (View row : rowViews.values()) {
            if (row.getVisibility() == View.VISIBLE) {
                any = true;
                break;
            }
        }
        emptyView.setVisibility(any ? View.GONE : View.VISIBLE);
    }

    /** Beta switch: force a true 16:9 / 9:16 frame at the picked resolution. */
    private void onStandardFrameSwitch(ShadcnSwitch toggle, boolean on) {
        if (blockWhileRecording()) {
            toggle.setChecked(standardFrameBeta, true);
            return;
        }
        standardFrameBeta = on;
        prefs.edit().putBoolean("standardFrameBeta", standardFrameBeta).apply();
        updateQualityValues();
        status(standardFrameBeta ? R.string.standard_frame_on
                : R.string.standard_frame_off, MUTED);
    }

    private void chooseCodec() {
        if (blockWhileRecording()) return;
        final String[] values = {"avc", "hevc"};
        final String[] names = {
                getString(R.string.codec_avc_item),
                getString(R.string.codec_hevc_item)
        };
        showChoices(getString(R.string.title_codec), names, hevc() ? 1 : 0, which -> {
            codec = values[which];
            prefs.edit().putString("codec", codec).apply();
            updateQualityValues();
        });
    }

    private void chooseAudioSource() {
        if (blockWhileRecording()) return;
        final int[] values = {
                ScreenRecorder.AUDIO_INTERNAL,
                ScreenRecorder.AUDIO_INTERNAL_MIC,
                ScreenRecorder.AUDIO_MIC,
                ScreenRecorder.AUDIO_NONE
        };
        final String[] names = {
                getString(R.string.audio_internal),
                getString(R.string.audio_internal_mic),
                getString(R.string.audio_mic),
                getString(R.string.audio_none)
        };
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == audioSource) checked = i;
        }
        showChoices(getString(R.string.title_audio), names, checked, which -> {
            audioSource = values[which];
            prefs.edit().putInt("audio", audioSource).apply();
            updateAudioValue();
        });
    }

    private void chooseSampleRate() {
        if (blockWhileRecording()) return;
        final int[] values = {48000, 44100};
        final String[] names = {
                getString(R.string.value_sample_rate_48000),
                getString(R.string.value_sample_rate_44100)
        };
        showChoices(getString(R.string.title_sample_rate), names,
                sampleRate == 44100 ? 1 : 0, which -> {
                    sampleRate = values[which];
                    prefs.edit().putInt("sampleRate", sampleRate).apply();
                    updateSampleRateValue();
                });
    }

    private void chooseLanguage() {
        // Each language is written the way
        // it writes itself, so nobody has to read English to find their own.
        String[][] languages = LocaleHelper.LANGUAGES;
        final String[] values = new String[languages.length];
        final String[] names = new String[languages.length];
        for (int i = 0; i < languages.length; i++) {
            values[i] = languages[i][0];
            names[i] = languages[i][1];
        }
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(language)) checked = i;
        }
        showChoices(getString(R.string.title_language), names, checked, which -> {
                    language = values[which];
                    prefs.edit().putString(LocaleHelper.KEY, language)
                            .putBoolean("openSettingsNext", true).apply();
                    try {
                        if (Build.VERSION.SDK_INT >= 24) {
                            TileService.requestListeningState(this,
                                    new ComponentName(this, QsTileService.class));
                        }
                    } catch (Exception ignored) { }
                    recreate();
                });
    }

    private void chooseTheme() {
        final String[] values = {"dark", "light", "auto"};
        final String[] names = {
                getString(R.string.theme_dark),
                getString(R.string.theme_light),
                getString(R.string.theme_auto)
        };
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(theme)) checked = i;
        }
        showChoices(getString(R.string.title_theme), names, checked, which -> {
            theme = values[which];
            // Come back to the settings screen after the new palette is applied.
            prefs.edit().putString("theme", theme)
                    .putBoolean("openSettingsNext", true).apply();
            recreate();
        });
    }

    // ---------- Super Island (beta) ----------

    private void updateIslandValue() {
        if (islandSwitch != null) islandSwitch.setChecked(Island.enabled(this), false);
        if (islandModeValueView != null) {
            setValue(islandModeValueView, getString(Island.onlyWhenPulled(this)
                    ? R.string.island_mode_pull : R.string.island_mode_always));
        }
    }

    /** The Super Island switch: on needs the Xiaomi authorization first. */
    private void onIslandSwitch(ShadcnSwitch toggle, boolean on) {
        if (!Island.isXiaomi()) {
            toggle.setChecked(false, true);
            Toast.makeText(this, R.string.island_no_xiaomi, Toast.LENGTH_LONG).show();
            return;
        }
        if (!on) {
            disableIsland();
            toggle.setChecked(false, false);
            return;
        }
        Island.forgetVerdict();
        if (Island.allowed(this)) {
            Island.setEnabled(this, true);
            updateIslandValue();
            Island.showTest(this);
            showCard(getString(R.string.island_done_title),
                    getString(R.string.island_done_body),
                    getString(R.string.dialog_ok), null, null, null);
            return;
        }
        // Not approved yet: snap the switch back and explain what is missing.
        toggle.setChecked(false, true);
        showCard(getString(R.string.island_permission_title),
                getString(R.string.island_permission_body),
                getString(R.string.island_permission_docs), this::openIslandPermissionDocs,
                getString(R.string.dialog_cancel), null);
    }

    /** Shows the demo recording entry without starting a capture. */
    private void onIslandTest() {
        if (!Island.isXiaomi()) {
            Toast.makeText(this, R.string.island_no_xiaomi, Toast.LENGTH_LONG).show();
            return;
        }
        Island.forgetVerdict();
        if (!Island.allowed(this)) {
            showCard(getString(R.string.island_permission_title),
                    getString(R.string.island_permission_body),
                    getString(R.string.island_permission_docs), this::openIslandPermissionDocs,
                    getString(R.string.dialog_cancel), null);
            return;
        }
        Island.showTest(this);
        Toast.makeText(this, R.string.island_test_toast, Toast.LENGTH_SHORT).show();
    }

    /** The island can wait for a pull of the status bar, or stay visible. */
    private void chooseIslandMode() {
        boolean always = !Island.onlyWhenPulled(this);
        showChoices(getString(R.string.title_island_mode),
                new String[]{getString(R.string.island_mode_pull),
                        getString(R.string.island_mode_always)},
                always ? 1 : 0, which -> {
                    Island.setAlwaysVisible(this, which == 1);
                    updateIslandValue();
                });
    }

    private void disableIsland() {
        Island.setEnabled(this, false);
        Island.hideTest(this);
        updateIslandValue();
        Toast.makeText(this, R.string.island_off_toast, Toast.LENGTH_SHORT).show();
    }

    private void enableIslandIfAuthorized() {
        if (!Island.isXiaomi()) {
            Toast.makeText(this, R.string.island_no_xiaomi, Toast.LENGTH_LONG).show();
            return;
        }
        Island.forgetVerdict();
        if (Island.allowed(this)) {
            Island.setEnabled(this, true);
            updateIslandValue();
            Island.showTest(this);
            showCard(getString(R.string.island_done_title),
                    getString(R.string.island_done_body),
                    getString(R.string.dialog_ok), null, null, null);
            return;
        }
        showCard(getString(R.string.island_permission_title),
                getString(R.string.island_permission_body),
                getString(R.string.island_permission_docs), this::openIslandPermissionDocs,
                getString(R.string.dialog_cancel), null);
    }

    private void openIslandPermissionDocs() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(
                    "https://dev.mi.com/xiaomihyperos/documentation/detail?pId=2146")));
        } catch (Exception e) {
            Toast.makeText(this, R.string.island_no_browser, Toast.LENGTH_LONG).show();
        }
    }

    private void openShizukuApp() {
        Intent intent = getPackageManager().getLaunchIntentForPackage(ShizukuBridge.PACKAGE);
        if (intent == null) {
            openShizukuDownload();
            return;
        }
        try {
            startActivity(intent);
        } catch (Exception e) {
            openShizukuDownload();
        }
    }

    private void openShizukuDownload() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://shizuku.rikka.app/download/")));
        } catch (Exception e) {
            Toast.makeText(this, R.string.island_no_browser, Toast.LENGTH_LONG).show();
        }
    }

    private void updateThemeValue() {
        if (themeValueView == null) return;
        int res = "light".equals(theme) ? R.string.theme_light
                : "dark".equals(theme) ? R.string.theme_dark
                : R.string.theme_auto;
        setValue(themeValueView, getString(res));
    }

    private boolean blockWhileRecording() {
        if (!RecorderService.isRecording && !RecorderService.isStarting() && !uiStartPending) {
            return false;
        }
        status(R.string.status_stop_first, MUTED);
        return true;
    }

    private void onMainButton() {
        if (RecorderService.isRecording || RecorderService.isStarting() || uiStartPending) {
            RecorderService.requestStop(this);
            status(R.string.status_stopping, MUTED);
            return;
        }
        beginStart();
    }

    private void beginStart() {
        beginStart(false);
    }

    /** {@code quick} skips the pre-recording countdown for the slide gesture. */
    private void beginStart(boolean quick) {
        quickStartPending = quick;
        // A locked orientation only works with the "modify system settings"
        // grant; offer it here instead of silently recording unlocked.
        if (!"auto".equals(orientation) && !RotationLock.usable(this)) {
            showCard(getString(R.string.orientation_permission_title),
                    getString(R.string.orientation_permission_body),
                    getString(R.string.orientation_permission_grant),
                    this::requestRotationPermission,
                    getString(R.string.orientation_permission_skip),
                    this::continueStart);
            return;
        }
        continueStart();
    }

    private void continueStart() {
        List<String> needed = new ArrayList<>();
        // Before Android 10 "device audio" falls back to the microphone.
        boolean needsMic = audioSource == ScreenRecorder.AUDIO_MIC
                || audioSource == ScreenRecorder.AUDIO_INTERNAL_MIC
                || (audioSource == ScreenRecorder.AUDIO_INTERNAL && Build.VERSION.SDK_INT < 29);
        if (needsMic && !hasPermission(Manifest.permission.RECORD_AUDIO)) {
            needed.add(Manifest.permission.RECORD_AUDIO);
        }
        if (Build.VERSION.SDK_INT <= 28 && !hasPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
            // Android 9 and older save the video as a plain file on the card.
            needed.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        }
        if (Build.VERSION.SDK_INT >= 33
                && !hasPermission(Manifest.permission.POST_NOTIFICATIONS)) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!needed.isEmpty()) {
            pendingStart = true;
            requestPermissions(needed.toArray(new String[0]), REQ_PERMISSIONS);
            return;
        }
        askProjection();
    }

    /** checkSelfPermission exists from Android 6; older versions grant at install. */
    private boolean hasPermission(String permission) {
        if (Build.VERSION.SDK_INT < 23) {
            return getPackageManager().checkPermission(permission, getPackageName())
                    == PackageManager.PERMISSION_GRANTED;
        }
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private void startRecorderService(Intent intent) {
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }

    private void askProjection() {
        MediaProjectionManager manager =
                (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        try {
            // Android's own consent dialog offers both scopes (whole screen or a
            // single app on Android 14+); ask it to start with whole screen.
            Intent capture = captureIntentWholeScreenFirst(manager);
            projectionRequested = true;
            startActivityForResult(capture, REQ_PROJECTION);
            status(R.string.status_allow_capture, MUTED);
        } catch (Exception e) {
            projectionRequested = false;
            quickStartPending = false;
            status(R.string.status_capture_unavailable, RED);
        }
    }

    /**
     * Prefers an Android capture prompt that starts on the whole screen while
     * keeping single-app sharing available. Newer Android versions expose a hint
     * for the initially selected source on MediaProjectionConfig.Builder; if the
     * device does not have it (or ignores it), fall back to the plain prompt.
     */
    private Intent captureIntentWholeScreenFirst(MediaProjectionManager manager) {
        if (Build.VERSION.SDK_INT >= 36) {
            try {
                Class<?> builderClass = Class.forName(
                        "android.media.projection.MediaProjectionConfig$Builder");
                Object builder = builderClass.getConstructor().newInstance();
                java.lang.reflect.Method enable = builderClass.getMethod(
                        "setSourceEnabled", int.class, boolean.class);
                enable.invoke(builder, MediaProjectionConfig.PROJECTION_SOURCE_DISPLAY, true);
                enable.invoke(builder, MediaProjectionConfig.PROJECTION_SOURCE_APP, true);
                builderClass.getMethod("setInitiallySelectedSource", int.class)
                        .invoke(builder, MediaProjectionConfig.PROJECTION_SOURCE_DISPLAY);
                Object config = builderClass.getMethod("build").invoke(builder);
                return manager.createScreenCaptureIntent((MediaProjectionConfig) config);
            } catch (Throwable ignored) {
                // Fall through to the default prompt.
            }
        }
        return manager.createScreenCaptureIntent();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MEDIA) {
            queryRecordings();
            return;
        }
        if (requestCode == REQ_ROW_PERMISSIONS) {
            refreshPermissionViews();
            boolean granted = grantResults != null && grantResults.length > 0;
            if (grantResults != null) {
                for (int result : grantResults) {
                    if (result != PackageManager.PERMISSION_GRANTED) granted = false;
                }
            }
            feedback(granted ? R.string.status_permission_granted
                    : R.string.status_permission_denied, granted ? GREEN : MUTED);
            return;
        }
        if (requestCode != REQ_PERMISSIONS || !pendingStart) return;
        pendingStart = false;

        boolean needsMic = audioSource == ScreenRecorder.AUDIO_MIC
                || audioSource == ScreenRecorder.AUDIO_INTERNAL_MIC
                || (audioSource == ScreenRecorder.AUDIO_INTERNAL && Build.VERSION.SDK_INT < 29);
        if (needsMic && !hasPermission(Manifest.permission.RECORD_AUDIO)) {
            audioSource = audioSource == ScreenRecorder.AUDIO_INTERNAL_MIC
                    && Build.VERSION.SDK_INT >= 29
                    ? ScreenRecorder.AUDIO_INTERNAL
                    : ScreenRecorder.AUDIO_NONE;
            prefs.edit().putInt("audio", audioSource).apply();
            updateAudioValue();
            status(R.string.status_mic_denied, MUTED);
        }
        askProjection();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_DELETE_MEDIA) {
            boolean fromSelection = pendingDeleteFromSelection;
            String toast = pendingDeleteToast;
            pendingDeleteUris.clear();
            pendingDeleteFromSelection = false;
            pendingDeleteToast = null;
            if (resultCode == RESULT_OK) {
                if (!pendingDeleteKeys.isEmpty()) {
                    Highlights.deleteMany(this, new ArrayList<>(pendingDeleteKeys));
                }
                finishVideoDelete(fromSelection);
                if (toast != null) {
                    Toast.makeText(this, toast, Toast.LENGTH_SHORT).show();
                }
            } else {
                loadRecordings();
            }
            pendingDeleteKeys.clear();
            return;
        }
        if (requestCode == REQ_REGION_OVERLAY) {
            refreshPermissionViews();
            if (pendingRegionPick) {
                pendingRegionPick = false;
                if (RegionPickerService.canDraw(this)) {
                    if (RegionPickerService.start(this)) {
                        status(R.string.region_hint, MUTED);
                    } else {
                        status(R.string.region_failed, RED);
                    }
                } else {
                    status(R.string.region_need_overlay, RED);
                }
            }
            return;
        }
        if (requestCode == REQ_OVERLAY) {
            refreshPermissionViews();
            updateDrawValue();
            status(DrawOverlayService.canDraw(this)
                    ? R.string.draw_permission_on
                    : R.string.draw_permission_off, MUTED);
            return;
        }
        if (requestCode == REQ_FOLDER) {
            if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
            String folder = folderFromTree(data.getData());
            if (folder == null) {
                showCard(getString(R.string.folder_browse_unsupported_title),
                        getString(R.string.folder_browse_unsupported_body),
                        getString(R.string.dialog_ok), null, null, null);
                return;
            }
            applySaveFolder(folder);
            return;
        }
        if (requestCode == REQ_WRITE_SETTINGS) {
            updateOrientationValue();
            status(RotationLock.canWrite(this)
                    ? R.string.orientation_permission_on
                    : R.string.orientation_permission_off, MUTED);
            return;
        }
        if (requestCode != REQ_PROJECTION) return;
        projectionRequested = false;
        if (resultCode != RESULT_OK || data == null) {
            quickStartPending = false;
            status(R.string.status_capture_denied, MUTED);
            return;
        }

        dialogShown = false;
        sawRecording = false;
        boolean skipCountdown = quickStartPending;
        quickStartPending = false;

        Intent intent = new Intent(this, RecorderService.class)
                .setAction(RecorderService.ACTION_START)
                .putExtra(RecorderService.EXTRA_RESULT_CODE, resultCode)
                .putExtra(RecorderService.EXTRA_DATA, data)
                .putExtra(RecorderService.EXTRA_AUDIO, audioSource)
                .putExtra(RecorderService.EXTRA_SKIP_COUNTDOWN, skipCountdown);
        try {
            startRecorderService(intent);
            uiStartPending = true;
            uiStartPendingAt = System.currentTimeMillis();
            status(R.string.notification_starting, MUTED);
            // Switch the main button to Stop at once, during the countdown and
            // setup too, instead of leaving it on Start for those seconds.
            updateUi();
            // The service is starting right now: look again in a moment so the
            // screen switches to "recording" at once instead of waiting for the
            // slower idle poll.
            handler.removeCallbacks(poll);
            handler.postDelayed(poll, 200);
        } catch (Exception e) {
            uiStartPending = false;
            status(getString(R.string.status_start_failed, String.valueOf(e.getMessage())), RED);
        }
    }

    /** Status line plus a toast when the status line is on another tab. */
    private void feedback(int res, int color) {
        status(res, color);
        if (screen != 0) {
            try {
                Toast.makeText(this, res, Toast.LENGTH_SHORT).show();
            } catch (Exception ignored) { }
        }
    }

    private void status(String text, int color) {
        if (statusView == null) return;
        statusView.setVisibility(View.VISIBLE);
        boolean same = text != null && text.contentEquals(statusView.getText());
        int dotColor = color == RED ? RED
                : color == GREEN ? statusReadyColor()
                : text != null && text.contentEquals(getString(R.string.home_status_ready))
                        ? statusReadyColor() : STATUS_BUSY_COLOR;
        setStatusDotColor(dotColor);
        if (dotAnimator == null) {
            if (recordingDot != null) recordingDot.setAlpha(1f);
        }
        statusView.setTextColor(color);
        // The pill is drawn over the top bar, so the text switches in place:
        // no fade or slide that could leave it looking half covered while
        // the recorder is busy starting up.
        if (same && statusView.getAlpha() == 1f
                && statusView.getTranslationY() == 0f) return;
        statusView.animate().cancel();
        statusView.setText(text);
        statusView.setAlpha(1f);
        statusView.setTranslationY(0f);
    }

    // ---------- State refresh ----------

    private void updateUi() {
        boolean recording = RecorderService.isRecording;
        boolean serviceStarting = RecorderService.isStarting();
        if (recording) {
            uiStartPending = false;
        } else if (serviceStarting) {
            // The service owns the starting state now.
            uiStartPending = false;
        } else if (uiStartPending
                && System.currentTimeMillis() - uiStartPendingAt > 5_000) {
            // The service never came up: do not leave the button stuck on Stop.
            uiStartPending = false;
        }
        boolean starting = !recording && (serviceStarting || uiStartPending);
        if (recording || starting) {
            if (recording) {
                sawRecording = true;
                stopDetectedAt = 0;
            }
            if (!uiRecording) {
                uiRecording = true;
                // Only the record button flips; the status box above stays put.
                setMainButton(true);
            }
            if (recording) {
                startDotAnimation();
                long elapsed = RecorderService.elapsedMs();
                String title = getString(RecorderService.isPaused
                        ? R.string.hero_paused_title
                        : R.string.hero_recording_title)
                        + " " + formatDuration(elapsed);
                if (statusView != null) {
                    statusView.animate().cancel();
                    statusView.setAlpha(1f);
                    statusView.setTranslationY(0f);
                    statusView.setTextColor(RED);
                    if (!title.contentEquals(statusView.getText())) statusView.setText(title);
                }
            } else {
                stopDotAnimation();
                status(getString(R.string.notification_starting), MUTED);
            }
        } else {
            if (uiRecording) {
                uiRecording = false;
                setMainButton(false);
                stopDotAnimation();
            }
            if (sawRecording) {
                if (stopDetectedAt == 0) stopDetectedAt = System.currentTimeMillis();
                boolean pending = RecorderService.lastUri == null
                        && RecorderService.lastError == null;
                if (pending && System.currentTimeMillis() - stopDetectedAt < 10_000) {
                    status(R.string.status_saving, MUTED);
                    return;
                }
                sawRecording = false;
                stopDetectedAt = 0;
                // When the screen-off option is recording again by itself, the
                // saved dialog would sit on top of the new session; the saved
                // notification already tells the user the first part is safe.
                if (!RecorderService.autoResuming) {
                    showResultDialog(RecorderService.lastUri, RecorderService.lastError);
                }
            }
            if (RecorderService.lastError != null) {
                status(RecorderService.lastError, RED);
            } else {
                status(getString(R.string.home_status_ready), MUTED);
            }
        }
    }

    private void startDotAnimation() {
        if (recordingDot == null) return;
        setStatusDotColor(RED);
        recordingDot.setVisibility(View.VISIBLE);
        if (dotAnimator != null) return;
        dotAnimator = ValueAnimator.ofFloat(1f, 0.3f);
        dotAnimator.setDuration(650);
        dotAnimator.setRepeatCount(ValueAnimator.INFINITE);
        dotAnimator.setRepeatMode(ValueAnimator.REVERSE);
        dotAnimator.addUpdateListener(animation -> {
            if (recordingDot != null) {
                recordingDot.setAlpha((float) animation.getAnimatedValue());
            }
        });
        dotAnimator.start();
    }

    private void stopDotAnimation() {
        if (dotAnimator != null) {
            dotAnimator.cancel();
            dotAnimator = null;
        }
        if (recordingDot != null) {
            recordingDot.setAlpha(1f);
            recordingDot.setVisibility(View.VISIBLE);
        }
        setStatusDotColor(statusReadyColor());
    }

    private void showResultDialog(final Uri uri, String error) {
        if (dialogShown) return;
        if (uri == null && error == null) return;
        dialogShown = true;

        if (uri != null) {
            String detail = RecorderService.lastSummary;
            String message = getString(R.string.saved_body, saveFolder());
            String note = RecorderService.lastNote;
            if (note != null) message = message + "\n\n" + note;
            if (detail != null) message = message + "\n\n" + detail;
            showCard(getString(R.string.saved_title), message,
                    getString(R.string.dialog_open),
                    () -> {
                        try {
                            Intent view = new Intent(Intent.ACTION_VIEW)
                                    .setDataAndType(uri, "video/mp4")
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            startActivity(view);
                        } catch (Exception ignored) { }
                    },
                    getString(R.string.dialog_close), null);
        } else {
            showCard(getString(R.string.failed_title), error,
                    getString(R.string.dialog_ok), null, null, null);
        }
    }

    private static String formatDuration(long ms) {
        long total = Math.max(0, ms) / 1000L;
        return String.format(Locale.US, "%02d:%02d", total / 60, total % 60);
    }
}
