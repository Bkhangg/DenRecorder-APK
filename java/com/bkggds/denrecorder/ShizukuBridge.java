package com.bkggds.denrecorder;

import android.content.Context;
import android.content.pm.PackageManager;

import rikka.shizuku.Shizuku;


/**
 * Shizuku integration: status checks and the permission request flow. DenRecorder
 * does not use Shizuku to execute commands or grant system permissions.
 */
public final class ShizukuBridge {

    /** The Shizuku manager app. */
    public static final String PACKAGE = "moe.shizuku.privileged.api";

    /** Signature permission that lets SystemUI draw this app in the island. */
    public static final String FOCUS_PERMISSION = "miui.permission.USE_FOCUS_NOTIFICATION";

    private ShizukuBridge() { }

    public static boolean installed(Context context) {
        try {
            context.getPackageManager().getPackageInfo(PACKAGE, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Shizuku is installed and its service is running right now. */
    public static boolean running() {
        try {
            return Shizuku.pingBinder();
        } catch (Throwable e) {
            return false;
        }
    }

    /** The user allowed this app in Shizuku. */
    public static boolean allowed() {
        try {
            return Shizuku.checkSelfPermission()
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable e) {
            return false;
        }
    }

    /** Shizuku versions before v11 cannot show the permission dialog. */
    public static boolean isPreV11() {
        try {
            return Shizuku.isPreV11();
        } catch (Throwable e) {
            return false;
        }
    }

    /** True when the user turned the permission down before. */
    public static boolean shouldShowRequestPermissionRationale() {
        try {
            return Shizuku.shouldShowRequestPermissionRationale();
        } catch (Throwable e) {
            return false;
        }
    }

    /** Asks Shizuku to show its allow/deny dialog; the answer comes to a listener. */
    public static boolean requestPermission(int requestCode) {
        try {
            Shizuku.requestPermission(requestCode);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    public static boolean addPermissionListener(Shizuku.OnRequestPermissionResultListener listener) {
        try {
            Shizuku.addRequestPermissionResultListener(listener);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    public static void removePermissionListener(Shizuku.OnRequestPermissionResultListener listener) {
        try {
            Shizuku.removeRequestPermissionResultListener(listener);
        } catch (Throwable ignored) { }
    }

    /** Whether the phone already granted the Xiaomi island permission to us. */
    public static boolean hasIslandPermission(Context context) {
        try {
            return context.checkSelfPermission(FOCUS_PERMISSION)
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable e) {
            return false;
        }
    }

}
