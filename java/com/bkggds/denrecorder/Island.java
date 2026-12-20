package com.bkggds.denrecorder;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/**
 * Xiaomi HyperOS Super Island (超级岛), beta.
 *
 * HyperOS picks an island entry up from the extras of an ongoing notification:
 * a JSON template in "miui.focus.param", the pictures in "miui.focus.pics" and
 * the buttons in "miui.focus.actions". SystemUI only reads them from apps it
 * allows. Xiaomi must approve an app for Focus Notifications; a regular install
 * or Shizuku cannot create a permission that the ROM does not define. Everything here is best effort: when the phone does
 * not know the island the notification simply stays a normal notification.
 */
public final class Island {

    private static final String TAG = "Island";

    /** SharedPreferences entry: the user switched the beta on. */
    public static final String KEY = "islandBeta";
    /** SharedPreferences entry: keep the island out of the status bar. */
    public static final String KEY_MODE = "islandMode";
    public static final String CHANNEL_TEST = "island_test";
    public static final int TEST_ID = 4713;

    private static final String EXTRA_PARAM = "miui.focus.param";
    private static final String EXTRA_PICS = "miui.focus.pics";
    private static final String EXTRA_ACTIONS = "miui.focus.actions";
    private static final String ACTION_KEY = "miui.focus.action_";
    private static final String PIC_SMALL = "miui.focus.pic_small";
    private static final String PIC_SMALL_DARK = "miui.focus.pic_small_dark";
    private static final String PIC_APP_ICON = "miui.focus.pic_app_icon";
    private static final String PIC_APP_ICON_DARK = "miui.focus.pic_app_icon_dark";
    private static final String PUBLIC_PROVIDER = "content://miui.statusbar.notification.public";
    private static final String BUSINESS = "denrecorder_recording";

    /** The island drops an entry whose sequence did not grow. */
    private static long lastSequence = System.currentTimeMillis() / 1000L;

    /** canShowFocus is an IPC into SystemUI: ask it at most once a minute. */
    private static long allowedAt;
    private static boolean allowedValue;

    private Island() { }

    public static boolean isXiaomi() {
        String brand = Build.BRAND == null ? "" : Build.BRAND.toLowerCase();
        String maker = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.toLowerCase();
        return brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco")
                || maker.contains("xiaomi");
    }

    /** 1 = HyperOS 1, 2 = HyperOS 2, 3 = HyperOS 3 (Super Island), 0 = no island. */
    public static int protocol(Context context) {
        try {
            return Settings.System.getInt(context.getContentResolver(),
                    "notification_focus_protocol", 0);
        } catch (Throwable e) {
            return 0;
        }
    }

    /** True when this phone has an island at all (not necessarily for us). */
    public static boolean supported(Context context) {
        return isXiaomi() && protocol(context) > 0;
    }

    /** SystemUI's verdict: may this app draw in the island? */
    public static boolean allowed(Context context) {
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - allowedAt < 60_000L) return allowedValue;
        boolean allowed = false;
        try {
            Bundle extras = new Bundle();
            extras.putString("package", context.getPackageName());
            Bundle reply = context.getContentResolver()
                    .call(Uri.parse(PUBLIC_PROVIDER), "canShowFocus", null, extras);
            allowed = reply != null && reply.getBoolean("canShowFocus", false);
        } catch (Throwable e) {
            allowed = false;
        }
        allowedValue = allowed;
        allowedAt = now;
        return allowed;
    }

    /** Invalidate the cached Xiaomi Focus Notification authorization check. */
    public static void forgetVerdict() {
        allowedAt = 0;
    }

    /** The beta is on and this phone can still show it. */
    public static boolean enabled(Context context) {
        return prefs(context).getBoolean(KEY, false) && isXiaomi();
    }

    public static void setEnabled(Context context, boolean on) {
        prefs(context).edit().putBoolean(KEY, on).apply();
    }

    /**
     * True when the island waits for a pull of the status bar instead of sitting
     * in the status bar all the time. This is the default, as the island is
     * meant to be a quiet extra, not a permanent badge.
     */
    public static boolean onlyWhenPulled(Context context) {
        return !"always".equals(prefs(context).getString(KEY_MODE, "swipe"));
    }

    public static void setAlwaysVisible(Context context, boolean always) {
        prefs(context).edit().putString(KEY_MODE, always ? "always" : "swipe").apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(LocaleHelper.PREFS, Context.MODE_PRIVATE);
    }

    /**
     * The island draws its picture at a fixed size, so a vector is scaled up to
     * fill the pill and looks big. Drawing it into a bitmap with a wide
     * transparent margin keeps the same box but a much smaller glyph.
     */
    private static Icon smallIconCached;

    private static Icon smallIcon(Context context) {
        if (smallIconCached != null) return smallIconCached;
        Icon icon;
        try {
            int box = 192;
            int glyph = Math.round(box * 0.46f);
            android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(
                    box, box, android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
            @SuppressWarnings("deprecation")
            android.graphics.drawable.Drawable drawable =
                    context.getResources().getDrawable(R.drawable.ic_video);
            int left = (box - glyph) / 2;
            drawable.setBounds(left, left, left + glyph, left + glyph);
            drawable.draw(canvas);
            icon = Icon.createWithBitmap(bitmap);
        } catch (Throwable e) {
            icon = Icon.createWithResource(context, R.drawable.ic_video);
        }
        smallIconCached = icon;
        return icon;
    }

    /**
     * Adds the island template to an ongoing recording notification.
     *
     * The island is a compact pill with the app icon and a timer HyperOS counts
     * by itself; tapping it opens the expanded entry with the pause/resume and
     * stop buttons that the notification already carries.
     *
     * @param startedAt the moment the timer counts up from, in epoch milliseconds.
     */
    public static void apply(Context context, Notification notification, String state,
                             String time, long startedAt, boolean paused) {
        apply(context, notification, state, time, startedAt, paused, false);
    }

    /**
     * @param forceVisible true only for the test entry, which should show up
     *                     right away instead of waiting for a pull.
     */
    public static void apply(Context context, Notification notification, String state,
                             String time, long startedAt, boolean paused,
                             boolean forceVisible) {
        if (notification == null) return;
        try {
            JSONObject param = buildParam(context, notification, state, time, startedAt,
                    paused, forceVisible);
            notification.extras.putString(EXTRA_PARAM, param.toString());

            Bundle pics = new Bundle();
            Icon icon = Icon.createWithResource(context, R.mipmap.ic_launcher);
            pics.putParcelable(PIC_APP_ICON, icon);
            pics.putParcelable(PIC_APP_ICON_DARK, icon);
            pics.putParcelable(PIC_SMALL, smallIcon(context));
            pics.putParcelable(PIC_SMALL_DARK, smallIcon(context));
            notification.extras.putBundle(EXTRA_PICS, pics);

        } catch (Throwable e) {
            Log.w(TAG, "island extras failed", e);
        }
    }

    /**
     * HyperOS reads buttons from a bundle of Notification.Action objects, and
     * the template only names them by key. The recording notification already
     * has pause/resume and stop, so the island shows the very same buttons.
     */
    private static void putActions(Notification notification, JSONObject params)
            throws Exception {
        Notification.Action[] actions = notification.actions;
        if (actions == null || actions.length == 0) return;

        Bundle bundle = new Bundle();
        JSONArray list = new JSONArray();
        int count = Math.min(3, actions.length);
        for (int i = 0; i < count; i++) {
            String key = ACTION_KEY + (i + 1);
            bundle.putParcelable(key, actions[i]);
            list.put(new JSONObject().put("action", key));
        }
        notification.extras.putBundle(EXTRA_ACTIONS, bundle);
        params.put("actions", list);
    }

    private static JSONObject buildParam(Context context, Notification notification,
                                         String state, String time, long startedAt,
                                         boolean paused, boolean forceVisible) throws Exception {
        long sequence = Math.max(System.currentTimeMillis() / 1000L, lastSequence + 1);
        lastSequence = sequence;
        String app = context.getString(R.string.app_name);
        String title = state;

        // The opened island shows the state as its title and the app name with
        // the running time underneath, so the clock stays visible while the
        // buttons are on screen too.
        JSONObject baseInfo = new JSONObject()
                .put("type", 2)
                .put("title", title)
                .put("content", app + " · " + time)
                .put("subTitle", "")
                .put("extraTitle", "")
                .put("specialTitle", "")
                .put("subContent", "")
                .put("showDivider", true)
                .put("showContentDivider", false)
                .put("colorTitle", "#09090B")
                .put("colorTitleDark", "#FAFAFA")
                .put("colorContent", "#52525B")
                .put("colorContentDark", "#D4D4D8");

        // The compact summary is only the icon and the timer. HyperOS has a
        // system chronometer (sameWidthDigitInfo with timerInfo), but it only
        // ticks for focus notifications, not for an island an app posts itself:
        // it stayed at 00:00 here, so the text is refreshed once a second.
        JSONObject islandArea = new JSONObject()
                .put("imageTextInfoLeft", new JSONObject()
                        .put("type", 1)
                        .put("picInfo", new JSONObject().put("type", 1).put("pic", PIC_SMALL)));
        islandArea.put("sameWidthDigitInfo", new JSONObject()
                .put("content", "")
                .put("digit", time)
                .put("showHighlightColor", false)
                .put("turnAnim", false));

        boolean pulled = !forceVisible && onlyWhenPulled(context);
        JSONObject island = new JSONObject()
                // 2 = the island exists to be operated, so a tap opens the
                // entry with its buttons instead of just opening the app.
                .put("islandProperty", 2)
                .put("islandPriority", 2)
                .put("islandTimeout", 24 * 60 * 60)
                // Keep the summary away until the status bar is pulled down.
                .put("dismissIsland", pulled)
                .put("maxSize", false)
                .put("bigIslandArea", islandArea)
                .put("smallIslandArea", new JSONObject()
                        .put("picInfo", new JSONObject().put("type", 1).put("pic", PIC_SMALL)));

        JSONObject params = new JSONObject()
                .put("protocol", 1)
                .put("business", BUSINESS)
                .put("orderId", BUSINESS)
                .put("updatable", true)
                .put("enableFloat", false)
                .put("islandFirstFloat", false)
                .put("reopen", "close")
                .put("outEffectSrc", "")
                .put("sequence", sequence)
                .put("ticker", title + " · " + time)
                .put("aodTitle", state)
                .put("baseInfo", baseInfo)
                .put("picInfo", new JSONObject().put("type", 1).put("pic", PIC_APP_ICON))
                // No hintInfo: HyperOS draws it as a second line under baseInfo,
                // which only repeated the app name and the timer.
                .put("param_island", island);
        putActions(notification, params);

        return new JSONObject().put("param_v2", params);
    }

    // ----- Test entry -----

    private static final String ACTION_TEST_PAUSE = "com.bkggds.denrecorder.island.TEST_PAUSE";
    private static final String ACTION_TEST_STOP = "com.bkggds.denrecorder.island.TEST_STOP";
    private static final long TEST_DURATION_MS = 30_000L;
    private static final Handler testHandler = new Handler(Looper.getMainLooper());
    private static Context testContext;
    private static boolean testRunning;
    private static boolean testPaused;
    private static long testElapsedMs;
    private static long testResumedAt;

    private static final Runnable testTicker = new Runnable() {
        @Override
        public void run() {
            if (!testRunning) return;
            postTest();
            testHandler.postDelayed(this, 1_000L);
        }
    };

    private static final Runnable testTimeout = new Runnable() {
        @Override
        public void run() {
            hideTest(testContext);
        }
    };

    private static long testElapsed() {
        return testPaused ? testElapsedMs
                : testElapsedMs + (SystemClock.elapsedRealtime() - testResumedAt);
    }

    private static String formatElapsed(long ms) {
        long seconds = Math.max(0L, ms / 1000L);
        return String.format(Locale.US, "%02d:%02d", seconds / 60L, seconds % 60L);
    }

    /**
     * The test entry is a small demo recording: the same state title, the app
     * name with a live timer under it and the pause/resume and stop buttons the
     * real recording carries. The buttons only drive this test entry, so the
     * island can be checked without starting a capture.
     */
    public static void showTest(Context context) {
        try {
            Context app = context.getApplicationContext();
            NotificationManager nm =
                    (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel channel = new NotificationChannel(CHANNEL_TEST,
                        app.getString(R.string.island_channel), NotificationManager.IMPORTANCE_LOW);
                channel.setShowBadge(false);
                channel.setSound(null, null);
                channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
                nm.createNotificationChannel(channel);
            }
            testHandler.removeCallbacks(testTicker);
            testHandler.removeCallbacks(testTimeout);
            testContext = app;
            testRunning = true;
            testPaused = false;
            testElapsedMs = 0L;
            testResumedAt = SystemClock.elapsedRealtime();
            // The test shows at once, even in "only when pulled down" mode.
            postTest();
            testHandler.postDelayed(testTicker, 1_000L);
            testHandler.postDelayed(testTimeout, TEST_DURATION_MS);
        } catch (Throwable e) {
            Log.w(TAG, "test island failed", e);
        }
    }

    private static int flags() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return flags;
    }

    @SuppressWarnings("deprecation")
    private static Notification.Action testAction(Context context, int iconRes,
                                                   String title, PendingIntent intent) {
        if (Build.VERSION.SDK_INT >= 23) {
            return new Notification.Action.Builder(
                    Icon.createWithResource(context, iconRes), title, intent).build();
        }
        return new Notification.Action.Builder(iconRes, title, intent).build();
    }

    private static void postTest() {
        Context context = testContext;
        if (context == null || !testRunning) return;
        try {
            Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(context, CHANNEL_TEST)
                    : new Notification.Builder(context);

            Intent open = new Intent(context, MainActivity.class);
            PendingIntent contentIntent = PendingIntent.getActivity(
                    context, 10, open, flags());
            PendingIntent pauseIntent = PendingIntent.getBroadcast(context, 11,
                    new Intent(context, TestReceiver.class).setAction(ACTION_TEST_PAUSE),
                    flags());
            PendingIntent stopIntent = PendingIntent.getBroadcast(context, 12,
                    new Intent(context, TestReceiver.class).setAction(ACTION_TEST_STOP),
                    flags());

            builder.setSmallIcon(R.drawable.ic_record)
                    .setContentTitle(context.getString(testPaused
                            ? R.string.island_paused : R.string.island_recording))
                    .setContentText(context.getString(R.string.island_test_text))
                    .setContentIntent(contentIntent)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setShowWhen(false)
                    .setCategory(Notification.CATEGORY_STATUS)
                    .setPriority(Notification.PRIORITY_LOW)
                    .addAction(testAction(context,
                            testPaused ? R.drawable.ic_play : R.drawable.ic_pause,
                            context.getString(testPaused
                                    ? R.string.action_resume : R.string.action_pause),
                            pauseIntent))
                    .addAction(testAction(context, R.drawable.ic_stop,
                            context.getString(R.string.notification_stop), stopIntent));

            Notification notification = builder.build();
            long elapsed = testElapsed();
            apply(context, notification,
                    context.getString(testPaused
                            ? R.string.island_paused : R.string.island_recording),
                    formatElapsed(elapsed), System.currentTimeMillis() - elapsed,
                    testPaused, true);
            NotificationManager nm =
                    (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            nm.notify(TEST_ID, notification);
        } catch (Throwable e) {
            Log.w(TAG, "test island update failed", e);
        }
    }

    public static void hideTest(Context context) {
        testRunning = false;
        testPaused = false;
        testContext = null;
        testHandler.removeCallbacks(testTicker);
        testHandler.removeCallbacks(testTimeout);
        if (context == null) return;
        try {
            NotificationManager nm = (NotificationManager) context
                    .getApplicationContext().getSystemService(Context.NOTIFICATION_SERVICE);
            nm.cancel(TEST_ID);
        } catch (Throwable ignored) { }
    }

    /** Pause/resume and stop taps on the test entry. */
    public static final class TestReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) return;
            String action = intent.getAction();
            if (ACTION_TEST_STOP.equals(action)) {
                hideTest(context);
                return;
            }
            if (ACTION_TEST_PAUSE.equals(action) && testRunning) {
                if (testPaused) {
                    testPaused = false;
                    testResumedAt = SystemClock.elapsedRealtime();
                } else {
                    testElapsedMs = testElapsed();
                    testPaused = true;
                }
                postTest();
            }
        }
    }
}
