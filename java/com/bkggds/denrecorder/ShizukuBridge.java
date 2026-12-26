package com.bkggds.denrecorder;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.ParcelFileDescriptor;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

import moe.shizuku.server.IRemoteProcess;
import moe.shizuku.server.IShizukuService;
import rikka.shizuku.Shizuku;


/**
 * Shizuku integration: status checks, the permission request flow and a small
 * shell runner for the background-app cleaner. Shell calls use the binder and
 * service interface that the bundled Shizuku client already exposes.
 */
public final class ShizukuBridge {

    /** The Shizuku manager app. */
    public static final String PACKAGE = "moe.shizuku.privileged.api";

    /** Signature permission that lets SystemUI draw this app in the island. */
    public static final String FOCUS_PERMISSION = "miui.permission.USE_FOCUS_NOTIFICATION";

    /** Result of one shell command run through Shizuku. */
    public static final class ShellResult {
        public final int exitCode;
        public final String output;
        public final String error;
        public final boolean timedOut;

        ShellResult(int exitCode, String output, String error, boolean timedOut) {
            this.exitCode = exitCode;
            this.output = output == null ? "" : output;
            this.error = error == null ? "" : error;
            this.timedOut = timedOut;
        }

        public boolean ok() {
            return exitCode == 0 && !timedOut;
        }
    }

    private ShizukuBridge() { }

    public static boolean installed(Context context) {
        try {
            context.getPackageManager().getPackageInfo(PACKAGE, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** The user allowed this app in Shizuku and the service can take commands. */
    public static boolean canRunShell() {
        return running() && allowed();
    }

    /**
     * Runs a shell command through the connected Shizuku service. Call this on
     * a background thread: it waits for the child process (up to timeoutMs)
     * and kills it when the timeout passes.
     */
    public static ShellResult execShell(String command, long timeoutMs) {
        if (command == null || command.isEmpty()) {
            return new ShellResult(-1, "", "empty command", false);
        }
        if (!canRunShell()) {
            return new ShellResult(-1, "", "Shizuku is not connected or not allowed", false);
        }
        IRemoteProcess process = null;
        try {
            IShizukuService service = IShizukuService.Stub.asInterface(Shizuku.getBinder());
            if (service == null) {
                return new ShellResult(-1, "", "Shizuku service unavailable", false);
            }
            process = service.newProcess(
                    new String[]{"sh", "-c", command}, null, null);
            if (process == null) {
                return new ShellResult(-1, "", "Could not start process", false);
            }
            boolean finished = process.waitForTimeout(Math.max(100L, timeoutMs),
                    "MILLISECONDS");
            if (!finished) {
                try { process.destroy(); } catch (Throwable ignored) { }
                return new ShellResult(-1, "", "Command timed out", true);
            }
            int exit = process.exitValue();
            String out = readStream(process.getInputStream());
            String err = readStream(process.getErrorStream());
            return new ShellResult(exit, out, err, false);
        } catch (Throwable e) {
            if (process != null) {
                try { process.destroy(); } catch (Throwable ignored) { }
            }
            String message = e.getMessage();
            return new ShellResult(-1, "", message == null ? e.toString() : message, false);
        }
    }

    private static String readStream(ParcelFileDescriptor descriptor) {
        if (descriptor == null) return "";
        InputStream in = null;
        try {
            in = new ParcelFileDescriptor.AutoCloseInputStream(descriptor);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[2048];
            int total = 0;
            int read;
            while (total < 32 * 1024 && (read = in.read(buffer)) != -1) {
                out.write(buffer, 0, Math.min(read, 32 * 1024 - total));
                total += read;
            }
            return out.toString("UTF-8");
        } catch (Throwable e) {
            return "";
        } finally {
            if (in != null) {
                try { in.close(); } catch (Throwable ignored) { }
            } else {
                try { descriptor.close(); } catch (Throwable ignored) { }
            }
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
