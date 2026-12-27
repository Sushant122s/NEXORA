package com.acf.standalone.media;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.provider.MediaStore;

import com.acf.standalone.auth.SessionManager;
import com.acf.standalone.core.LocalMediaProvider;
import com.acf.standalone.core.SafeLog;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class MediaLibraryManager {
    public static class MediaItem {
        public final File file;
        public final String category;
        public final long sizeBytes;
        public final long lastModified;

        public MediaItem(File file, String category) {
            this.file = file;
            this.category = category;
            this.sizeBytes = file.length();
            this.lastModified = file.lastModified();
        }
    }

    private final Context appContext;
    private final SessionManager session;

    public MediaLibraryManager(Context ctx, SessionManager session) {
        this.appContext = ctx.getApplicationContext();
        this.session = session;
    }

    public long getAvailableDeviceBytes() {
        try {
            StatFs stat = new StatFs(Environment.getDataDirectory().getPath());
            return stat.getAvailableBytes();
        } catch (Exception e) {
            return 0L;
        }
    }

    public String getFormattedFreeSpace() {
        double gb = getAvailableDeviceBytes() / (1024.0 * 1024.0 * 1024.0);
        return String.format(Locale.US, "%.2f GB Free", gb);
    }

    public long calculateUserStorageUsedBytes() {
        return folderSizeRecursive(session.getUserDirectory(""));
    }

    private long folderSizeRecursive(File dir) {
        if (dir == null || !dir.exists()) return 0L;
        if (dir.isFile()) return dir.length();
        long sum = 0L;
        File[] children = dir.listFiles();
        if (children != null) {
            for (File c : children) sum += folderSizeRecursive(c);
        }
        return sum;
    }

    public File copyStreamToUserImports(Uri uri, String prefix, String ext) throws Exception {
        long max5Gb = 5L * 1024L * 1024L * 1024L;
        long freeBytes = getAvailableDeviceBytes();
        if (freeBytes > 0 && freeBytes < 150L * 1024L * 1024L) {
            throw new IllegalStateException("Low phone storage (< 150 MB free). Free up space first.");
        }
        long quotaBytes = session.getMaxStorageMb() * 1024L * 1024L;
        long usedBytes = calculateUserStorageUsedBytes();
        if (quotaBytes > 0 && usedBytes >= quotaBytes) {
            throw new IllegalStateException("Account storage quota (" + session.getMaxStorageMb() + " MB) reached.");
        }

        String fileName = prefix + "_" + System.currentTimeMillis() + "." + ext;
        File importsDir = session.getUserDirectory("imports");
        File tmpFile = new File(importsDir, fileName + ".tmp");
        File dst = new File(importsDir, fileName);
        long total = 0L;

        try (InputStream in = appContext.getContentResolver().openInputStream(uri);
             OutputStream out = new FileOutputStream(tmpFile)) {
            if (in == null) throw new IllegalStateException("Unable to read selected media URI.");
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) != -1) {
                total += n;
                if (total > max5Gb) {
                    throw new IllegalArgumentException("File exceeds 5 GB maximum limit.");
                }
                if (quotaBytes > 0 && (usedBytes + total) > quotaBytes) {
                    throw new IllegalStateException("Account storage quota (" + session.getMaxStorageMb() + " MB) reached during import.");
                }
                out.write(buf, 0, n);
            }
            out.flush();
        } catch (Exception e) {
            if (tmpFile.exists()) tmpFile.delete();
            throw e;
        }

        if (!tmpFile.exists() || tmpFile.length() == 0 || !tmpFile.renameTo(dst)) {
            if (tmpFile.exists()) tmpFile.delete();
            throw new IllegalStateException("Atomic import validation failed.");
        }
        return dst;
    }

    public Uri exportToPublicDownloads(File srcFile, String displayName, String mimeType) throws Exception {
        if (srcFile == null || !srcFile.exists() || srcFile.length() == 0) {
            throw new IllegalStateException("Export source file is missing or empty.");
        }
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Downloads.DISPLAY_NAME, displayName);
            cv.put(MediaStore.Downloads.MIME_TYPE, mimeType);
            cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            cv.put(MediaStore.Downloads.IS_PENDING, 1);

            ContentResolver cr = appContext.getContentResolver();
            Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new IllegalStateException("MediaStore failed to allocate Download entry.");

            try (InputStream in = new FileInputStream(srcFile);
                 OutputStream out = cr.openOutputStream(uri)) {
                if (out == null) throw new IllegalStateException("Failed to open Download output stream.");
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            } catch (Exception e) {
                cr.delete(uri, null, null);
                throw e;
            }

            ContentValues done = new ContentValues();
            done.put(MediaStore.Downloads.IS_PENDING, 0);
            cr.update(uri, done, null, null);
            return uri;
        } else {
            File dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (!dl.exists()) dl.mkdirs();
            File dst = new File(dl, displayName);
            try (InputStream in = new FileInputStream(srcFile);
                 OutputStream out = new FileOutputStream(dst)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            }
            return LocalMediaProvider.getUriForFile(dst);
        }
    }

    public List<MediaItem> listUserMedia(String categoryFilter, String search, int sortMode) {
        List<MediaItem> all = new ArrayList<>();
        collectFiles(session.getUserDirectory("exports"), "video", all);
        collectFiles(session.getUserDirectory("photos"), "photo", all);
        collectFiles(session.getUserDirectory("voice"), "voice", all);

        String q = search != null ? search.trim().toLowerCase(Locale.US) : "";
        List<MediaItem> filtered = new ArrayList<>();
        for (MediaItem m : all) {
            if (!"all".equals(categoryFilter) && !m.category.equals(categoryFilter)) continue;
            if (!q.isEmpty() && !m.file.getName().toLowerCase(Locale.US).contains(q)) continue;
            filtered.add(m);
        }

        if (sortMode == 1) {
            Collections.sort(filtered, Comparator.comparing(a -> a.file.getName().toLowerCase(Locale.US)));
        } else if (sortMode == 2) {
            Collections.sort(filtered, (a, b) -> Long.compare(b.sizeBytes, a.sizeBytes));
        } else {
            Collections.sort(filtered, (a, b) -> Long.compare(b.lastModified, a.lastModified));
        }
        return filtered;
    }

    private void collectFiles(File dir, String cat, List<MediaItem> out) {
        if (dir == null || !dir.exists()) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) collectFiles(f, cat, out);
            else if (f.isFile() && f.length() > 0 && !f.getName().endsWith(".tmp")) out.add(new MediaItem(f, cat));
        }
    }

    public int cleanUserTempImports() {
        File imp = session.getUserDirectory("imports");
        File[] files = imp.listFiles();
        int deleted = 0;
        if (files != null) {
            for (File f : files) {
                if (f.isFile() && f.getName().endsWith(".tmp") && f.delete()) deleted++;
            }
        }
        return deleted;
    }

    // BUG-08 Fix: Full-file SHA-256 verification before identifying duplicates (never auto-deletes blindly)
    public List<File> findVerifiedDuplicateExports() throws Exception {
        List<MediaItem> items = listUserMedia("all", "", 0);
        Map<String, File> seenFullHashes = new HashMap<>();
        List<File> duplicates = new ArrayList<>();
        for (MediaItem item : items) {
            String key = item.sizeBytes + "_" + fullFileSha256(item.file);
            if (seenFullHashes.containsKey(key)) {
                duplicates.add(item.file);
            } else {
                seenFullHashes.put(key, item.file);
            }
        }
        return duplicates;
    }

    public String fullFileSha256(File f) throws Exception {
        try (InputStream in = new FileInputStream(f)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) != -1) {
                md.update(buf, 0, n);
            }
            byte[] d = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format(java.util.Locale.US, "%02x", b));
            return sb.toString();
        }
    }

    public boolean moveToTrash(File file) {
        if (file == null || !file.exists()) return false;
        File trashDir = session.getUserDirectory("trash");
        File dst = new File(trashDir, System.currentTimeMillis() + "_" + file.getName());
        return file.renameTo(dst);
    }

    public List<File> listTrashFiles() {
        List<File> out = new ArrayList<>();
        File[] files = session.getUserDirectory("trash").listFiles();
        if (files != null) {
            for (File f : files) {
                if (f.isFile() && f.length() > 0) out.add(f);
            }
        }
        return out;
    }

    public boolean restoreFromTrash(File trashedFile) {
        if (trashedFile == null || !trashedFile.exists()) return false;
        String name = trashedFile.getName();
        int idx = name.indexOf('_');
        String origName = idx > 0 ? name.substring(idx + 1) : name;
        String lowerOrig = origName.toLowerCase(Locale.US);
        String sub = (lowerOrig.endsWith(".mp4") || lowerOrig.endsWith(".mov")) ? "exports"
                : ((lowerOrig.endsWith(".wav") || lowerOrig.endsWith(".m4a") || lowerOrig.endsWith(".mp3") || lowerOrig.endsWith(".aac")) ? "voice" : "photos");
        File dst = new File(session.getUserDirectory(sub), origName);
        return trashedFile.renameTo(dst);
    }

    public static final class StorageBreakdown {
        public final long cacheBytes;
        public final long draftsBytes;
        public final long exportsBytes;
        public final long totalBytes;
        public StorageBreakdown(long cacheBytes, long draftsBytes, long exportsBytes, long totalBytes) {
            this.cacheBytes = cacheBytes; this.draftsBytes = draftsBytes;
            this.exportsBytes = exportsBytes; this.totalBytes = totalBytes;
        }
    }

    public StorageBreakdown analyzeStorageBreakdown() {
        long cache = folderSizeRecursive(appContext.getCacheDir());
        long drafts = folderSizeRecursive(session.getUserDirectory("projects"));
        long exports = folderSizeRecursive(session.getUserDirectory("exports"));
        return new StorageBreakdown(cache, drafts, exports, calculateUserStorageUsedBytes());
    }

    public static int clearCacheDirectory(File cacheDir) {
        if (cacheDir == null || !cacheDir.exists()) return 0;
        int deleted = 0;
        File[] list = cacheDir.listFiles();
        if (list != null) {
            for (File f : list) {
                if (f.isDirectory()) deleted += clearCacheDirectory(f);
                if (f.delete()) deleted++;
            }
        }
        return deleted;
    }

    public static List<List<File>> detectDuplicates(List<File> files) {
        Map<Long, List<File>> bySize = new HashMap<>();
        if (files != null) {
            for (File f : files) {
                if (f != null && f.isFile() && f.length() > 0) {
                    bySize.computeIfAbsent(f.length(), k -> new ArrayList<>()).add(f);
                }
            }
        }
        Map<String, List<File>> byHash = new HashMap<>();
        for (List<File> sameSize : bySize.values()) {
            if (sameSize.size() < 2) continue;
            for (File f : sameSize) {
                String h = partialSha256(f);
                if (!h.isEmpty()) byHash.computeIfAbsent(h, k -> new ArrayList<>()).add(f);
            }
        }
        List<List<File>> dupes = new ArrayList<>();
        for (List<File> grp : byHash.values()) {
            if (grp.size() > 1) dupes.add(grp);
        }
        return dupes;
    }

    private static String partialSha256(File f) {
        try (InputStream in = new FileInputStream(f)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[8192];
            int r = in.read(buf);
            if (r > 0) md.update(buf, 0, r);
            byte[] d = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format(java.util.Locale.US, "%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static Map<String, File> relinkMissingMedia(List<String> missingPaths, File searchRoot) {
        Map<String, File> found = new HashMap<>();
        if (missingPaths == null || searchRoot == null || !searchRoot.exists()) return found;
        Map<String, File> index = new HashMap<>();
        indexFiles(searchRoot, index);
        for (String p : missingPaths) {
            String name = new File(p).getName();
            if (index.containsKey(name)) found.put(p, index.get(name));
        }
        return found;
    }

    private static void indexFiles(File dir, Map<String, File> index) {
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File c : children) {
            if (c.isDirectory()) indexFiles(c, index);
            else if (c.isFile()) index.put(c.getName(), c);
        }
    }
}