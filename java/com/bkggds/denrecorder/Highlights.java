package com.bkggds.denrecorder;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Highlight markers ("Mốc #1", "Mốc #2"…) pinned while recording or while
 * watching a recording. Everything lives in the app's private storage under
 * {@code filesDir/markers/}: no sidecar files are written next to the video in
 * the public Movies folder, so other gallery apps only ever see the video.
 *
 * The main file is a small JSON map from a video key (the MediaStore display
 * name, e.g. "DenRecorder_20261226_120000.mp4") to its markers. Sorting by
 * timestamp is done on read, so the player can draw the ticks straight away.
 */
final class Highlights {

    private static final String TAG = "Highlights";
    private static final String DIR = "markers";
    private static final String FILE = "markers.json";
    private static final String PENDING_FILE = "pending.json";

    /** A marker as it is stored; package-visible for the service and player. */
    static final class Marker {
        final String id;
        String videoKey;
        final long timestampMs;
        String label;
        final long createdAt;

        Marker(String id, String videoKey, long timestampMs, String label, long createdAt) {
            this.id = id;
            this.videoKey = videoKey;
            this.timestampMs = Math.max(0L, timestampMs);
            this.label = label == null ? "" : label;
            this.createdAt = createdAt;
        }

        JSONObject toJson() throws JSONException {
            return new JSONObject()
                    .put("id", id)
                    .put("videoKey", videoKey == null ? "" : videoKey)
                    .put("timestampMs", timestampMs)
                    .put("label", label == null ? "" : label)
                    .put("createdAt", createdAt);
        }

        static Marker fromJson(JSONObject json) {
            return new Marker(
                    json.optString("id", UUID.randomUUID().toString()),
                    json.optString("videoKey", ""),
                    json.optLong("timestampMs", 0L),
                    json.optString("label", ""),
                    json.optLong("createdAt", System.currentTimeMillis()));
        }
    }

    private static final Comparator<Marker> ORDER = new Comparator<Marker>() {
        @Override
        public int compare(Marker a, Marker b) {
            int byTime = Long.compare(a.timestampMs, b.timestampMs);
            return byTime != 0 ? byTime : Long.compare(a.createdAt, b.createdAt);
        }
    };

    /** In-memory copy of markers.json; this process is the only writer. */
    private static LinkedHashMap<String, List<Marker>> videos;
    /** Temporary buffer written on every tap while a recording runs. */
    private static String pendingKey;
    private static final List<Marker> pending = new ArrayList<>();
    private static boolean pendingLoaded;

    private Highlights() { }

    // ----- Storage -----

    private static File dir(Context context) {
        File folder = new File(context.getApplicationContext().getFilesDir(), DIR);
        if (!folder.exists()) {
            //noinspection ResultOfMethodCallIgnored
            folder.mkdirs();
        }
        return folder;
    }

    private static File markersFile(Context context) {
        return new File(dir(context), FILE);
    }

    private static File pendingFile(Context context) {
        return new File(dir(context), PENDING_FILE);
    }

    private static synchronized void ensureLoaded(Context context) {
        if (videos != null) return;
        videos = new LinkedHashMap<>();
        File file = markersFile(context);
        if (!file.exists()) return;
        String raw = readFile(file);
        if (raw == null || raw.trim().isEmpty()) return;
        try {
            JSONObject root = new JSONObject(raw);
            JSONObject map = root.optJSONObject("videos");
            if (map == null) return;
            java.util.Iterator<String> keys = map.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                JSONArray array = map.optJSONArray(key);
                if (array == null) continue;
                List<Marker> list = new ArrayList<>();
                for (int i = 0; i < array.length(); i++) {
                    JSONObject item = array.optJSONObject(i);
                    if (item == null) continue;
                    Marker marker = Marker.fromJson(item);
                    if (key.isEmpty() || marker.timestampMs < 0) continue;
                    marker.videoKey = key;
                    list.add(marker);
                }
                if (!list.isEmpty()) {
                    Collections.sort(list, ORDER);
                    videos.put(key, list);
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Could not read markers.json", e);
        }
    }

    private static synchronized void save(Context context) {
        if (videos == null) videos = new LinkedHashMap<>();
        try {
            JSONObject map = new JSONObject();
            for (Map.Entry<String, List<Marker>> entry : videos.entrySet()) {
                if (entry.getKey() == null || entry.getKey().isEmpty()) continue;
                JSONArray array = new JSONArray();
                for (Marker marker : entry.getValue()) {
                    marker.videoKey = entry.getKey();
                    array.put(marker.toJson());
                }
                if (array.length() > 0) map.put(entry.getKey(), array);
            }
            JSONObject root = new JSONObject()
                    .put("version", 1)
                    .put("videos", map);
            writeFile(markersFile(context), root.toString());
        } catch (Exception e) {
            Log.w(TAG, "Could not save markers.json", e);
        }
    }

    private static synchronized void ensurePendingLoaded(Context context) {
        if (pendingLoaded) return;
        pendingLoaded = true;
        pending.clear();
        pendingKey = null;
        File file = pendingFile(context);
        if (!file.exists()) return;
        String raw = readFile(file);
        if (raw == null || raw.trim().isEmpty()) return;
        try {
            JSONObject root = new JSONObject(raw);
            pendingKey = root.optString("videoKey", null);
            JSONArray array = root.optJSONArray("markers");
            if (array != null) {
                for (int i = 0; i < array.length(); i++) {
                    JSONObject item = array.optJSONObject(i);
                    if (item != null) pending.add(Marker.fromJson(item));
                }
            }
            sortMarkers(pending);
        } catch (Exception e) {
            Log.w(TAG, "Could not read pending markers", e);
            pending.clear();
            pendingKey = null;
        }
    }

    private static synchronized void savePending(Context context) {
        try {
            if (pendingKey == null || pending.isEmpty()) {
                File file = pendingFile(context);
                if (file.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    file.delete();
                }
                return;
            }
            JSONArray array = new JSONArray();
            for (Marker marker : pending) {
                marker.videoKey = pendingKey;
                array.put(marker.toJson());
            }
            JSONObject root = new JSONObject()
                    .put("videoKey", pendingKey)
                    .put("markers", array);
            writeFile(pendingFile(context), root.toString());
        } catch (Exception e) {
            Log.w(TAG, "Could not save pending markers", e);
        }
    }

    private static String readFile(File file) {
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] data = new byte[(int) Math.min(file.length(), 4L * 1024 * 1024)];
            int read = 0;
            while (read < data.length) {
                int n = in.read(data, read, data.length - read);
                if (n < 0) break;
                read += n;
            }
            return new String(data, 0, read, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    private static void writeFile(File target, String text) {
        File tmp = new File(target.getParentFile(), target.getName() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp);
             OutputStreamWriter writer = new OutputStreamWriter(out, StandardCharsets.UTF_8)) {
            writer.write(text);
            writer.flush();
            out.getFD().sync();
        } catch (Exception e) {
            Log.w(TAG, "Could not write " + target.getName(), e);
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            return;
        }
        if (!tmp.renameTo(target)) {
            // renameTo can fail when the target already exists on some ROMs.
            //noinspection ResultOfMethodCallIgnored
            target.delete();
            if (!tmp.renameTo(target)) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
            }
        }
    }

    private static void sortMarkers(List<Marker> list) {
        Collections.sort(list, ORDER);
    }

    // ----- Temporary buffer while recording -----

    /** Empties the recording buffer (failed, cancelled or brand new session). */
    static synchronized void clearPending(Context context) {
        pendingLoaded = true;
        pending.clear();
        pendingKey = null;
        savePending(context);
    }

    /** Markers pinned so far in the running recording. */
    static synchronized int pendingCount(Context context, String videoKey) {
        ensurePendingLoaded(context);
        if (pendingKey == null) return 0;
        if (videoKey != null && !videoKey.equals(pendingKey)) return 0;
        return pending.size();
    }

    /**
     * Adds a marker to the recording buffer and writes it to disk at once, so
     * closing the app in the middle of a recording does not lose the markers
     * that were already pinned.
     */
    static synchronized Marker addPendingMarker(Context context, String videoKey,
                                                long timestampMs, String label) {
        ensurePendingLoaded(context);
        String key = videoKey == null ? "" : videoKey;
        if (pendingKey == null) pendingKey = key;
        if (!pendingKey.equals(key)) {
            // A new recording started without the old buffer being committed:
            // keep only the current session.
            pending.clear();
            pendingKey = key;
        }
        Marker marker = new Marker(UUID.randomUUID().toString(), key,
                timestampMs, label, System.currentTimeMillis());
        pending.add(marker);
        sortMarkers(pending);
        savePending(context);
        return marker;
    }

    /**
     * Moves the recording buffer to the saved video's key. Called after the
     * file was closed successfully; a failed recording simply clears it.
     */
    static synchronized void commitPending(Context context, String videoKey) {
        ensurePendingLoaded(context);
        if (pendingKey == null || pending.isEmpty()) {
            clearPending(context);
            return;
        }
        String key = videoKey == null || videoKey.isEmpty() ? pendingKey : videoKey;
        ensureLoaded(context);
        List<Marker> list = videos.get(key);
        if (list == null) {
            list = new ArrayList<>();
            videos.put(key, list);
        }
        for (Marker marker : pending) {
            marker.videoKey = key;
            list.add(marker);
        }
        sortMarkers(list);
        save(context);
        clearPending(context);
    }

    // ----- Query / edit -----

    static synchronized List<Marker> getMarkers(Context context, String videoKey) {
        List<Marker> out = new ArrayList<>();
        if (videoKey == null || videoKey.isEmpty()) return out;
        ensureLoaded(context);
        List<Marker> list = videos.get(videoKey);
        if (list == null) return out;
        for (Marker marker : list) out.add(cloneMarker(marker, videoKey));
        sortMarkers(out);
        return out;
    }

    private static Marker cloneMarker(Marker marker, String videoKey) {
        return new Marker(marker.id, videoKey, marker.timestampMs,
                marker.label, marker.createdAt);
    }

    static synchronized int count(Context context, String videoKey) {
        if (videoKey == null || videoKey.isEmpty()) return 0;
        ensureLoaded(context);
        List<Marker> list = videos.get(videoKey);
        return list == null ? 0 : list.size();
    }

    /** True when a video has at least one marker. */
    static boolean hasMarkers(Context context, String videoKey) {
        return count(context, videoKey) > 0;
    }

    static synchronized Marker addMarker(Context context, String videoKey,
                                         long timestampMs, String label) {
        if (videoKey == null || videoKey.isEmpty()) return null;
        ensureLoaded(context);
        List<Marker> list = videos.get(videoKey);
        if (list == null) {
            list = new ArrayList<>();
            videos.put(videoKey, list);
        }
        long safeTime = Math.max(0L, timestampMs);
        Marker marker = new Marker(UUID.randomUUID().toString(), videoKey,
                safeTime, label, System.currentTimeMillis());
        list.add(marker);
        sortMarkers(list);
        save(context);
        return cloneMarker(marker, videoKey);
    }

    static synchronized boolean renameMarker(Context context, String videoKey,
                                             String id, String newLabel) {
        if (videoKey == null || id == null) return false;
        ensureLoaded(context);
        List<Marker> list = videos.get(videoKey);
        if (list == null) return false;
        for (Marker marker : list) {
            if (id.equals(marker.id)) {
                String clean = newLabel == null ? "" : newLabel.trim();
                marker.label = clean.isEmpty() ? marker.label : clean;
                save(context);
                return true;
            }
        }
        return false;
    }

    static synchronized boolean deleteMarker(Context context, String videoKey, String id) {
        if (videoKey == null || id == null) return false;
        ensureLoaded(context);
        List<Marker> list = videos.get(videoKey);
        if (list == null) return false;
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.get(i).id)) {
                list.remove(i);
                if (list.isEmpty()) videos.remove(videoKey);
                save(context);
                return true;
            }
        }
        return false;
    }

    /** Removes the markers of a deleted video. */
    static synchronized void delete(Context context, String videoKey) {
        if (videoKey == null || videoKey.isEmpty()) return;
        ensureLoaded(context);
        if (videos.remove(videoKey) != null) save(context);
    }

    static synchronized void deleteMany(Context context, Collection<String> keys) {
        if (keys == null || keys.isEmpty()) return;
        ensureLoaded(context);
        boolean changed = false;
        for (String key : keys) {
            if (key != null && videos.remove(key) != null) changed = true;
        }
        if (changed) save(context);
    }

    /** A renamed video keeps its markers: the map key follows the new name. */
    static synchronized void rename(Context context, String oldKey, String newKey) {
        if (oldKey == null || oldKey.isEmpty() || newKey == null || newKey.isEmpty()) return;
        if (oldKey.equals(newKey)) return;
        ensureLoaded(context);
        List<Marker> moved = videos.remove(oldKey);
        if (moved == null) return;
        List<Marker> target = videos.get(newKey);
        if (target == null) {
            target = new ArrayList<>();
            videos.put(newKey, target);
        }
        for (Marker marker : moved) {
            marker.videoKey = newKey;
            target.add(marker);
        }
        sortMarkers(target);
        save(context);
    }

    // ----- Video key / helpers for other features (e.g. Lossless Trim) -----

    /** MediaStore display name of a video URI, or the last path part. */
    static String resolveKey(Context context, Uri uri) {
        if (uri == null) return "";
        Cursor cursor = null;
        try {
            ContentResolver resolver = context.getContentResolver();
            cursor = resolver.query(uri,
                    new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                String name = cursor.getString(0);
                if (name != null && !name.trim().isEmpty()) return name;
            }
        } catch (Exception ignored) {
        } finally {
            try { if (cursor != null) cursor.close(); } catch (Exception ignored) { }
        }
        String last = uri.getLastPathSegment();
        return last == null ? uri.toString() : last;
    }

    /**
     * Plain timestamps in milliseconds, oldest first. Lossless Trim can use
     * this directly (or {@link #exportJson} when labels are needed too).
     */
    static long[] timestamps(Context context, String videoKey) {
        List<Marker> list = getMarkers(context, videoKey);
        long[] out = new long[list.size()];
        for (int i = 0; i < list.size(); i++) out[i] = list.get(i).timestampMs;
        return out;
    }

    /** Timestamps formatted as MM:SS (or H:MM:SS for long videos). */
    static String[] formattedTimestamps(Context context, String videoKey) {
        List<Marker> list = getMarkers(context, videoKey);
        String[] out = new String[list.size()];
        for (int i = 0; i < list.size(); i++) out[i] = formatTime(list.get(i).timestampMs);
        return out;
    }

    /** JSON array [{timestampMs, time, label}] for reuse outside the player. */
    static JSONArray exportJson(Context context, String videoKey) {
        JSONArray array = new JSONArray();
        List<Marker> list = getMarkers(context, videoKey);
        for (Marker marker : list) {
            try {
                array.put(new JSONObject()
                        .put("timestampMs", marker.timestampMs)
                        .put("time", formatTime(marker.timestampMs))
                        .put("label", marker.label));
            } catch (JSONException ignored) { }
        }
        return array;
    }

    /** "Mốc #4": one past the highest number already used, never a duplicate. */
    static synchronized String nextDefaultLabel(Context context, String videoKey) {
        List<Marker> list = getMarkers(context, videoKey);
        int next = 1;
        Pattern pattern = Pattern.compile("#(\\d+)");
        for (Marker marker : list) {
            Matcher matcher = pattern.matcher(marker.label == null ? "" : marker.label);
            if (matcher.find()) {
                try {
                    next = Math.max(next, Integer.parseInt(matcher.group(1)) + 1);
                } catch (NumberFormatException ignored) { }
            }
        }
        if (next == 1 && !list.isEmpty()) next = list.size() + 1;
        return String.format(Locale.US, "Mốc #%d", next);
    }

    /** "MM:SS", or "H:MM:SS" once the video passes an hour. */
    static String formatTime(long ms) {
        long total = Math.max(0L, ms) / 1000L;
        long hours = total / 3600L;
        long minutes = (total % 3600L) / 60L;
        long seconds = total % 60L;
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }
}
