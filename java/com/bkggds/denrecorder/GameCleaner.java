package com.bkggds.denrecorder;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Background-app cleaner for Game performance mode.
 *
 * All shell work (am force-stop / pm suspend / pm unsuspend / DND) runs on a
 * single background executor with per-command timeouts. A package is written to
 * the durable suspendedPackages set before pm suspend runs and is only removed
 * after pm unsuspend exits successfully, so a crash while recording can always
 * be recovered on the next app start.
 */
public final class GameCleaner {

    private static final String TAG = "GameCleaner";

    public static final String MODE_FORCE = "force";
    public static final String MODE_SUSPEND = "suspend";

    public static final String PREF_CLEAN_ENABLED = "cleanBgOnRecord";
    public static final String PREF_CLEAN_MODE = "cleanBgMode";
    public static final String PREF_CLEAN_PACKAGES = "cleanBgPackages";
    public static final String PREF_SUSPENDED = "suspendedPackages";
    public static final String PREF_AUTO_DND = "autoDndOnRecord";

    private static final String PREF_DND_ACTIVE = "dndAppliedByUs";
    private static final String PREF_DND_FILTER = "dndSavedFilter";
    private static final String PREF_DND_ZEN = "dndSavedZen";

    /** Timeout for one shell command, so a stuck package never hangs a session. */
    private static final long COMMAND_TIMEOUT_MS = 2500L;
    private static final long FOREGROUND_TIMEOUT_MS = 1500L;

    private static final Pattern PACKAGE_PATTERN =
            Pattern.compile("^[a-zA-Z0-9_]+(\\.[a-zA-Z0-9_]+)+$");
    private static final Pattern ACTIVITY_PACKAGE_PATTERN = Pattern.compile(
            "(?<![A-Za-z0-9_.])([a-zA-Z][a-zA-Z0-9_]*(?:\\.[a-zA-Z0-9_]+)+)/");

    /** Never selectable, and checked a second time inside executeCleanup(). */
    private static final String[] CORE_PROTECTED = {
            "com.android.systemui",
            "com.android.settings",
            "com.android.phone",
            "com.android.server.telecom",
            "com.miui.home",
            "com.miui.securitycenter",
            "com.miui.powerkeeper",
            "com.google.android.gms",
            "com.google.android.gsf",
            "com.android.vending"
    };

    private static final Set<String> MESSAGING_PACKAGES = new HashSet<>(Arrays.asList(
            "com.google.android.apps.messaging",
            "com.android.mms",
            "com.android.messaging",
            "com.samsung.android.messaging",
            "com.miui.smsextra",
            "com.facebook.orca",
            "com.facebook.messenger",
            "com.whatsapp",
            "com.whatsapp.w4b",
            "org.telegram.messenger",
            "org.telegram.messenger.web",
            "org.telegram.messenger.lite",
            "com.zing.zalo",
            "com.zing.zalo.premium",
            "com.zing.zalo.zinstant",
            "com.viber.voip",
            "com.discord",
            "com.instagram.android",
            "com.facebook.katana",
            "com.snapchat.android",
            "com.twitter.android",
            "com.linkedin.android",
            "com.microsoft.teams",
            "com.skype.raider",
            "jp.naver.line.android",
            "com.kakao.talk",
            "com.tencent.mm",
            "org.thoughtcrime.securesms",
            "com.google.android.gm",
            "com.microsoft.office.outlook",
            "com.samsung.android.email.provider"
    ));

    public interface StateListener {
        void onCleanerStateChanged();
    }

    public interface UnlockCallback {
        void onFinished(int unlocked, int remaining, boolean shizukuAvailable);
    }

    /** One third-party app shown in the picker. */
    public static final class AppEntry {
        public final String packageName;
        public final String label;
        public final Drawable icon;

        AppEntry(String packageName, String label, Drawable icon) {
            this.packageName = packageName;
            this.label = label;
            this.icon = icon;
        }
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(
            new ThreadFactory() {
                @Override
                public Thread newThread(Runnable r) {
                    Thread thread = new Thread(r, "game-cleaner");
                    thread.setDaemon(true);
                    return thread;
                }
            });
    private static final Object PREF_LOCK = new Object();
    private static final AtomicBoolean recoveryRunning = new AtomicBoolean(false);
    private static volatile StateListener stateListener;

    private GameCleaner() { }

    public static void setStateListener(StateListener listener) {
        stateListener = listener;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(LocaleHelper.PREFS, Context.MODE_PRIVATE);
    }

    private static void notifyState() {
        final StateListener listener = stateListener;
        if (listener == null) return;
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                listener.onCleanerStateChanged();
            }
        });
    }

    private static void notifyMain(final Context app, final int stringRes) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                try {
                    android.widget.Toast.makeText(app.getApplicationContext(),
                            app.getString(stringRes),
                            android.widget.Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) { }
            }
        });
    }

    private static void toastMain(final Context app, final int stringRes, final int count) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                try {
                    android.widget.Toast.makeText(app.getApplicationContext(),
                            app.getString(stringRes, count),
                            android.widget.Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) { }
            }
        });
    }

    // ---------- Preferences ----------

    public static boolean isCleanEnabled(Context context) {
        return prefs(context).getBoolean(PREF_CLEAN_ENABLED, false);
    }

    public static void setCleanEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(PREF_CLEAN_ENABLED, enabled).apply();
    }

    public static boolean isAutoDnd(Context context) {
        return prefs(context).getBoolean(PREF_AUTO_DND, false);
    }

    public static void setAutoDnd(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(PREF_AUTO_DND, enabled).apply();
    }

    public static String cleanMode(Context context) {
        String mode = prefs(context).getString(PREF_CLEAN_MODE, MODE_FORCE);
        return MODE_SUSPEND.equals(mode) ? MODE_SUSPEND : MODE_FORCE;
    }

    public static void setCleanMode(Context context, String mode) {
        prefs(context).edit().putString(PREF_CLEAN_MODE,
                MODE_SUSPEND.equals(mode) ? MODE_SUSPEND : MODE_FORCE).apply();
    }

    public static boolean isValidPackage(String packageName) {
        return packageName != null && PACKAGE_PATTERN.matcher(packageName).matches();
    }

    /** Selected packages, with uninstalled or hard-protected entries pruned. */
    public static Set<String> selectedPackages(Context context) {
        SharedPreferences p = prefs(context);
        Set<String> raw = new HashSet<>(p.getStringSet(PREF_CLEAN_PACKAGES,
                Collections.<String>emptySet()));
        Set<String> kept = filterSelectable(context, raw);
        if (!kept.equals(raw)) {
            p.edit().putStringSet(PREF_CLEAN_PACKAGES, new HashSet<>(kept)).apply();
        }
        return kept;
    }

    /** Saves the picker selection; first non-empty selection enables the feature. */
    public static void setSelectedPackages(Context context, Set<String> packages) {
        SharedPreferences p = prefs(context);
        Set<String> old = new HashSet<>(p.getStringSet(PREF_CLEAN_PACKAGES,
                Collections.<String>emptySet()));
        Set<String> kept = filterSelectable(context, packages);
        SharedPreferences.Editor editor = p.edit()
                .putStringSet(PREF_CLEAN_PACKAGES, new HashSet<>(kept));
        if (kept.isEmpty()) {
            editor.putBoolean(PREF_CLEAN_ENABLED, false);
        } else if (old.isEmpty()) {
            editor.putBoolean(PREF_CLEAN_ENABLED, true);
        }
        editor.apply();
        notifyState();
    }

    private static Set<String> filterSelectable(Context context, Set<String> packages) {
        Set<String> kept = new HashSet<>();
        if (packages == null || packages.isEmpty()) return kept;
        Context app = context.getApplicationContext();
        PackageManager pm = app.getPackageManager();
        Set<String> protectedSet = protectedPackages(app);
        for (String pkg : packages) {
            if (!isValidPackage(pkg) || protectedSet.contains(pkg)) continue;
            try {
                pm.getPackageInfo(pkg, 0);
                kept.add(pkg);
            } catch (Exception ignored) {
                // Uninstalled apps disappear from the blacklist automatically.
            }
        }
        return kept;
    }

    /** Pending suspended packages (durable, removal only after successful unsuspend). */
    public static Set<String> suspendedPackages(Context context) {
        Set<String> stored = prefs(context).getStringSet(PREF_SUSPENDED,
                Collections.<String>emptySet());
        return new HashSet<>(stored);
    }

    private static void addSuspended(Context context, String packageName) {
        synchronized (PREF_LOCK) {
            SharedPreferences p = prefs(context);
            Set<String> set = new HashSet<>(p.getStringSet(PREF_SUSPENDED,
                    Collections.<String>emptySet()));
            if (!set.add(packageName)) return;
            // commit(): written to disk BEFORE pm suspend runs.
            p.edit().putStringSet(PREF_SUSPENDED, new HashSet<>(set)).commit();
        }
    }

    private static void removeSuspended(Context context, String packageName) {
        synchronized (PREF_LOCK) {
            SharedPreferences p = prefs(context);
            Set<String> set = new HashSet<>(p.getStringSet(PREF_SUSPENDED,
                    Collections.<String>emptySet()));
            if (!set.remove(packageName)) return;
            p.edit().putStringSet(PREF_SUSPENDED, new HashSet<>(set)).commit();
        }
    }

    public static String adbUnlockHint() {
        return "pm unsuspend --user 0 <pkg>";
    }

    // ---------- Safety whitelist ----------

    /**
     * Hard-block list built fresh every time: DenRecorder, Shizuku, all home
     * launchers, the enabled/default IME and the core system/Google/Xiaomi
     * packages. Called on both the picker and the execute path.
     */
    public static Set<String> protectedPackages(Context context) {
        Context app = context.getApplicationContext();
        Set<String> out = new HashSet<>();
        out.add(app.getPackageName());
        out.add(ShizukuBridge.PACKAGE);
        Collections.addAll(out, CORE_PROTECTED);

        PackageManager pm = app.getPackageManager();
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            List<ResolveInfo> homes = pm.queryIntentActivities(home, 0);
            for (ResolveInfo info : homes) {
                if (info != null && info.activityInfo != null
                        && isValidPackage(info.activityInfo.packageName)) {
                    out.add(info.activityInfo.packageName);
                }
            }
        } catch (Throwable ignored) { }

        try {
            String defaultIme = Settings.Secure.getString(app.getContentResolver(),
                    Settings.Secure.DEFAULT_INPUT_METHOD);
            addImePackage(out, defaultIme);
            String enabled = Settings.Secure.getString(app.getContentResolver(),
                    Settings.Secure.ENABLED_INPUT_METHODS);
            if (enabled != null) {
                for (String item : enabled.split(":")) addImePackage(out, item);
            }
        } catch (Throwable ignored) { }
        return out;
    }

    private static void addImePackage(Set<String> out, String value) {
        if (value == null) return;
        int slash = value.indexOf('/');
        String pkg = (slash > 0 ? value.substring(0, slash) : value).trim();
        if (isValidPackage(pkg)) out.add(pkg);
    }

    public static boolean isProtected(Context context, String packageName) {
        return packageName == null
                || !isValidPackage(packageName)
                || protectedPackages(context).contains(packageName);
    }

    // ---------- App picker data ----------

    /** Third-party, user-installed launcher apps that are not hard-blocked. */
    public static List<AppEntry> loadThirdPartyApps(Context context) {
        Context app = context.getApplicationContext();
        PackageManager pm = app.getPackageManager();
        Set<String> protectedSet = protectedPackages(app);
        Set<String> seen = new HashSet<>();
        List<AppEntry> entries = new ArrayList<>();
        Intent launcher = new Intent(Intent.ACTION_MAIN);
        launcher.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> infos;
        try {
            infos = pm.queryIntentActivities(launcher, 0);
        } catch (Throwable e) {
            infos = Collections.emptyList();
        }
        for (ResolveInfo info : infos) {
            if (info == null || info.activityInfo == null
                    || info.activityInfo.applicationInfo == null) continue;
            ApplicationInfo ai = info.activityInfo.applicationInfo;
            String pkg = ai.packageName;
            if (pkg == null || !isValidPackage(pkg) || protectedSet.contains(pkg)
                    || pkg.equals(app.getPackageName()) || !seen.add(pkg)) continue;
            int flags = ai.flags;
            if ((flags & ApplicationInfo.FLAG_SYSTEM) != 0
                    || (flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) {
                continue;
            }
            String label;
            try {
                CharSequence seq = ai.loadLabel(pm);
                label = seq == null ? pkg : seq.toString();
            } catch (Throwable e) {
                label = pkg;
            }
            Drawable icon;
            try {
                icon = ai.loadIcon(pm);
            } catch (Throwable e) {
                icon = null;
            }
            entries.add(new AppEntry(pkg, label, icon));
        }
        Collections.sort(entries, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                int byLabel = a.label.compareToIgnoreCase(b.label);
                return byLabel != 0 ? byLabel : a.packageName.compareTo(b.packageName);
            }
        });
        return entries;
    }

    // ---------- Soft warnings ----------

    public static boolean isMessagingPackage(String packageName) {
        return packageName != null && MESSAGING_PACKAGES.contains(packageName);
    }

    public static boolean isVpnActive(Context context) {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getApplicationContext()
                    .getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            for (Network network : cm.getAllNetworks()) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(network);
                if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    return true;
                }
            }
        } catch (Throwable ignored) { }
        return false;
    }

    public static boolean isVpnOwner(Context context, String packageName) {
        if (packageName == null || Build.VERSION.SDK_INT < 29) return false;
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getApplicationContext()
                    .getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            PackageManager pm = context.getApplicationContext().getPackageManager();
            for (Network network : cm.getAllNetworks()) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(network);
                if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    continue;
                }
                int uid = caps.getOwnerUid();
                if (uid < 0) continue;
                String[] pkgs = pm.getPackagesForUid(uid);
                if (pkgs == null) continue;
                for (String pkg : pkgs) {
                    if (packageName.equals(pkg)) return true;
                }
            }
        } catch (Throwable ignored) { }
        return false;
    }

    public static boolean isVpnCapable(Context context, String packageName) {
        if (packageName == null) return false;
        if (isVpnOwner(context, packageName)) return true;
        try {
            PackageInfo info = context.getApplicationContext().getPackageManager()
                    .getPackageInfo(packageName, PackageManager.GET_PERMISSIONS);
            if (info.requestedPermissions != null) {
                for (String permission : info.requestedPermissions) {
                    if ("android.permission.BIND_VPN_SERVICE".equals(permission)) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) { }
        return false;
    }

    /** Soft amber warning shown for a selected app, or 0 when there is none. */
    public static int warningFor(Context context, String packageName) {
        if (isMessagingPackage(packageName)) return R.string.cleaner_warn_messaging;
        if (isVpnActive(context) && isVpnCapable(context, packageName)) {
            return R.string.cleaner_warn_vpn;
        }
        return 0;
    }

    // ---------- Recording lifecycle hooks ----------

    /**
     * Called once recording actually starts. Never blocks the caller: checks
     * the switches and dispatches all shell work to the background executor.
     */
    public static void onRecordingStarted(Context context) {
        final Context app = context.getApplicationContext();
        SharedPreferences p = prefs(app);
        if (!p.getBoolean("perfMode", true)) return;
        final boolean clean = p.getBoolean(PREF_CLEAN_ENABLED, false);
        final boolean dnd = p.getBoolean(PREF_AUTO_DND, false);
        if (!clean && !dnd) return;
        final Set<String> chosen = clean ? selectedPackages(app) : Collections.<String>emptySet();
        final String mode = cleanMode(app);
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    if (dnd) applyDndLocked(app);
                    if (!clean || chosen.isEmpty()) return;
                    if (!ShizukuBridge.canRunShell()) {
                        notifyMain(app, R.string.cleaner_shizuku_skip);
                        return;
                    }
                    executeCleanup(app, chosen, mode);
                } catch (Throwable t) {
                    Log.w(TAG, "Background cleanup failed", t);
                } finally {
                    notifyState();
                }
            }
        });
    }

    private static void executeCleanup(Context app, Set<String> chosen, String mode) {
        // Re-check every hard block right before touching anything.
        Set<String> protectedSet = protectedPackages(app);
        protectedSet.addAll(detectForegroundPackages());
        PackageManager pm = app.getPackageManager();
        int done = 0;
        for (String pkg : chosen) {
            if (!isValidPackage(pkg) || protectedSet.contains(pkg)) continue;
            try {
                pm.getPackageInfo(pkg, 0);
            } catch (Exception e) {
                continue;
            }
            if (MODE_SUSPEND.equals(mode)) {
                // Persist first: even if we die right after this line, startup
                // recovery knows the package may be frozen.
                addSuspended(app, pkg);
                ShizukuBridge.ShellResult result = ShizukuBridge.execShell(
                        "pm suspend --user 0 " + pkg, COMMAND_TIMEOUT_MS);
                if (result.exitCode == 0) done++;
            } else {
                ShizukuBridge.ShellResult result = ShizukuBridge.execShell(
                        "am force-stop " + pkg, COMMAND_TIMEOUT_MS);
                if (result.exitCode == 0) done++;
            }
        }
        if (done > 0) {
            toastMain(app, MODE_SUSPEND.equals(mode)
                    ? R.string.cleaner_toast_suspended
                    : R.string.cleaner_toast_closed, done);
        }
    }

    /**
     * Finds the app(s) currently resumed, using Shizuku dumpsys. Added to the
     * protected set at execute time so the game being recorded is never frozen.
     */
    private static Set<String> detectForegroundPackages() {
        Set<String> out = new HashSet<>();
        if (!ShizukuBridge.canRunShell()) return out;
        String text = "";
        try {
            ShizukuBridge.ShellResult r = ShizukuBridge.execShell(
                    "dumpsys activity activities | grep -m 6 -E "
                            + "'mResumedActivity|topResumedActivity|ResumedActivity'",
                    FOREGROUND_TIMEOUT_MS);
            if (r.exitCode == 0) text = r.output;
            if (text.isEmpty()) {
                r = ShizukuBridge.execShell(
                        "dumpsys window | grep -m 6 -E 'mCurrentFocus|mFocusedApp'",
                        FOREGROUND_TIMEOUT_MS);
                if (r.exitCode == 0) text = r.output;
            }
        } catch (Throwable ignored) { }
        if (text.isEmpty()) return out;
        Matcher matcher = ACTIVITY_PACKAGE_PATTERN.matcher(text);
        while (matcher.find()) {
            String pkg = matcher.group(1);
            if (isValidPackage(pkg)) out.add(pkg);
        }
        return out;
    }

    /** Called at every recording exit (stop, cancel, failure, service destroy). */
    public static void onRecordingStopped(Context context) {
        final Context app = context.getApplicationContext();
        if (suspendedPackages(app).isEmpty()
                && !prefs(app).getBoolean(PREF_DND_ACTIVE, false)) {
            return;
        }
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    unsuspendAllLocked(app);
                } catch (Throwable t) {
                    Log.w(TAG, "Unsuspend on stop failed", t);
                }
                try {
                    restoreDndLocked(app);
                } catch (Throwable t) {
                    Log.w(TAG, "DND restore on stop failed", t);
                }
                notifyState();
            }
        });
    }

    /**
     * Uses the notification policy API when allowed, otherwise falls back to
     * Shizuku. Stores the original DND state before changing it.
     */
    private static void applyDndLocked(Context app) {
        SharedPreferences p = prefs(app);
        if (p.getBoolean(PREF_DND_ACTIVE, false)) return;
        if (Build.VERSION.SDK_INT >= 23) {
            try {
                NotificationManager nm = (NotificationManager) app
                        .getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null && nm.isNotificationPolicyAccessGranted()) {
                    int current = nm.getCurrentInterruptionFilter();
                    if (current == NotificationManager.INTERRUPTION_FILTER_UNKNOWN
                            || current == NotificationManager.INTERRUPTION_FILTER_NONE) {
                        return;
                    }
                    boolean saved = p.edit()
                            .putInt(PREF_DND_FILTER, current)
                            .putInt(PREF_DND_ZEN, -1)
                            .putBoolean(PREF_DND_ACTIVE, true)
                            .commit();
                    if (!saved) return;
                    try {
                        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE);
                        if (nm.getCurrentInterruptionFilter()
                                != NotificationManager.INTERRUPTION_FILTER_NONE) {
                            p.edit().putBoolean(PREF_DND_ACTIVE, false)
                                    .remove(PREF_DND_FILTER).commit();
                        }
                    } catch (Throwable t) {
                        p.edit().putBoolean(PREF_DND_ACTIVE, false)
                                .remove(PREF_DND_FILTER).commit();
                    }
                    return;
                }
            } catch (Throwable ignored) { }
        }
        if (!ShizukuBridge.canRunShell()) return;
        ShizukuBridge.ShellResult query = ShizukuBridge.execShell(
                "settings get global zen_mode", COMMAND_TIMEOUT_MS);
        if (query.exitCode != 0) return;
        int zen = parseZen(query.output);
        // 2 = total silence (DND), already on means there is nothing to restore.
        if (zen < 0 || zen == 2) return;
        if (!p.edit()
                .putInt(PREF_DND_FILTER, -1)
                .putInt(PREF_DND_ZEN, zen)
                .putBoolean(PREF_DND_ACTIVE, true)
                .commit()) {
            return;
        }
        ShizukuBridge.ShellResult set = ShizukuBridge.execShell(
                "settings put global zen_mode 2", COMMAND_TIMEOUT_MS);
        if (set.exitCode != 0) {
            p.edit().putBoolean(PREF_DND_ACTIVE, false)
                    .remove(PREF_DND_ZEN).commit();
        }
    }

    private static void restoreDndLocked(Context app) {
        SharedPreferences p = prefs(app);
        if (!p.getBoolean(PREF_DND_ACTIVE, false)) return;
        int filter = p.getInt(PREF_DND_FILTER, -1);
        int zen = p.getInt(PREF_DND_ZEN, -1);
        boolean restored = false;
        if (filter >= 0) {
            if (Build.VERSION.SDK_INT >= 23) {
                try {
                    NotificationManager nm = (NotificationManager) app
                            .getSystemService(Context.NOTIFICATION_SERVICE);
                    if (nm != null && nm.isNotificationPolicyAccessGranted()) {
                        nm.setInterruptionFilter(filter);
                        restored = nm.getCurrentInterruptionFilter() == filter;
                    }
                } catch (Throwable ignored) { }
            }
            if (!restored && ShizukuBridge.canRunShell()) {
                int mapped = filterToZen(filter);
                if (mapped >= 0) {
                    ShizukuBridge.ShellResult r = ShizukuBridge.execShell(
                            "settings put global zen_mode " + mapped,
                            COMMAND_TIMEOUT_MS);
                    restored = r.exitCode == 0;
                }
            }
        } else if (zen >= 0) {
            if (ShizukuBridge.canRunShell()) {
                ShizukuBridge.ShellResult r = ShizukuBridge.execShell(
                        "settings put global zen_mode " + zen, COMMAND_TIMEOUT_MS);
                restored = r.exitCode == 0;
            }
        } else {
            restored = true;
        }
        if (restored) {
            p.edit().putBoolean(PREF_DND_ACTIVE, false)
                    .remove(PREF_DND_FILTER)
                    .remove(PREF_DND_ZEN)
                    .commit();
        }
    }

    private static int parseZen(String text) {
        if (text == null) return -1;
        String trimmed = text.trim();
        try {
            return Integer.parseInt(trimmed);
        } catch (Exception e) {
            return -1;
        }
    }

    private static int filterToZen(int filter) {
        if (Build.VERSION.SDK_INT < 23) return -1;
        if (filter == NotificationManager.INTERRUPTION_FILTER_ALL) return 0;
        if (filter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) return 1;
        if (filter == NotificationManager.INTERRUPTION_FILTER_NONE) return 2;
        if (filter == NotificationManager.INTERRUPTION_FILTER_ALARMS) return 3;
        return -1;
    }

    // ---------- Safe unsuspend ----------

    private static int unsuspendAllLocked(Context app) {
        Set<String> pending = suspendedPackages(app);
        if (pending.isEmpty()) return 0;
        if (!ShizukuBridge.canRunShell()) return 0;
        int unlocked = 0;
        for (String pkg : new ArrayList<>(pending)) {
            if (!isValidPackage(pkg)) {
                removeSuspended(app, pkg);
                continue;
            }
            ShizukuBridge.ShellResult result = ShizukuBridge.execShell(
                    "pm unsuspend --user 0 " + pkg, COMMAND_TIMEOUT_MS);
            // Only a successful pm unsuspend removes the durable entry.
            if (result.exitCode == 0) {
                removeSuspended(app, pkg);
                unlocked++;
            }
        }
        return unlocked;
    }

    /** Manual / button unlock. Callback always arrives on the main thread. */
    public static void unsuspendAllPending(Context context, final UnlockCallback callback) {
        final Context app = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                int before = suspendedPackages(app).size();
                int unlocked = 0;
                if (before > 0 && ShizukuBridge.canRunShell()) {
                    unlocked = unsuspendAllLocked(app);
                }
                final int remaining = suspendedPackages(app).size();
                final boolean ready = ShizukuBridge.canRunShell();
                final int unlockedCount = unlocked;
                if (callback != null) {
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onFinished(unlockedCount, remaining, ready);
                        }
                    });
                }
                notifyState();
            }
        });
    }

    /**
     * App startup recovery: unlocks leftover suspended apps (when Shizuku is
     * ready) and restores DND left behind by a crashed recording. Does nothing
     * when nothing is pending.
     */
    public static void recoverOnStartupAsync(Context context, final Runnable then) {
        final Context app = context.getApplicationContext();
        final boolean hasPending = !suspendedPackages(app).isEmpty();
        final boolean dndActive = prefs(app).getBoolean(PREF_DND_ACTIVE, false);
        if (!hasPending && !dndActive) {
            if (then != null) MAIN.post(then);
            return;
        }
        final boolean shizukuReady = ShizukuBridge.canRunShell();
        boolean canRestoreDnd = dndActive && (shizukuReady
                || (Build.VERSION.SDK_INT >= 23
                && hasPolicyAccess(app)));
        if (!(hasPending && shizukuReady) && !canRestoreDnd) {
            if (then != null) MAIN.post(then);
            notifyState();
            return;
        }
        if (!recoveryRunning.compareAndSet(false, true)) {
            if (then != null) MAIN.post(then);
            return;
        }
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    if (hasPending && ShizukuBridge.canRunShell()) {
                        unsuspendAllLocked(app);
                    }
                    if (dndActive) restoreDndLocked(app);
                } catch (Throwable t) {
                    Log.w(TAG, "Startup recovery failed", t);
                } finally {
                    recoveryRunning.set(false);
                    if (then != null) MAIN.post(then);
                    notifyState();
                }
            }
        });
    }

    private static boolean hasPolicyAccess(Context app) {
        if (Build.VERSION.SDK_INT < 23) return false;
        try {
            NotificationManager nm = (NotificationManager) app
                    .getSystemService(Context.NOTIFICATION_SERVICE);
            return nm != null && nm.isNotificationPolicyAccessGranted();
        } catch (Throwable e) {
            return false;
        }
    }
}
