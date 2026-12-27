package com.acf.standalone.core;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

public final class LocalMediaProvider extends ContentProvider {
    public static final String AUTHORITY = "com.nexora.standalone.v6.mediaprovider";

    public static Uri getUriForFile(File file) {
        return new Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .path(file.getAbsolutePath())
                .build();
    }

    @Override public boolean onCreate() { return true; }

    private File resolveValidatedFile(Uri uri) throws FileNotFoundException {
        String path = uri != null ? uri.getPath() : null;
        if (path == null || path.trim().isEmpty()) throw new FileNotFoundException("Empty URI path");
        File appExt = getContext() != null ? getContext().getExternalFilesDir(null) : null;
        if (appExt == null) throw new SecurityException("App directory unavailable");
        try {
            String rootCanonical = appExt.getCanonicalPath();
            File targetCanonical = new File(path).getCanonicalFile();
            String targetPath = targetCanonical.getPath();
            String prefix = rootCanonical.endsWith(File.separator) ? rootCanonical : rootCanonical + File.separator;
            if (!targetPath.startsWith(prefix)) {
                throw new SecurityException("Access denied outside isolated app directory");
            }
            return targetCanonical;
        } catch (java.io.IOException e) {
            throw new FileNotFoundException("Invalid path: " + e.getMessage());
        }
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File target = resolveValidatedFile(uri);
        return ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        File f = null;
        try {
            f = resolveValidatedFile(uri);
        } catch (FileNotFoundException | SecurityException ignored) {
            f = null;
        }
        String[] cols = projection != null ? projection : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor cursor = new MatrixCursor(cols);
        if (f != null && f.exists()) {
            Object[] row = new Object[cols.length];
            for (int i = 0; i < cols.length; i++) {
                if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) row[i] = f.getName();
                else if (OpenableColumns.SIZE.equals(cols[i])) row[i] = f.length();
            }
            cursor.addRow(row);
        }
        return cursor;
    }

    @Override public String getType(Uri uri) {
        String p = uri.getPath() != null ? uri.getPath().toLowerCase(java.util.Locale.US) : "";
        if (p.endsWith(".mp4")) return "video/mp4";
        if (p.endsWith(".png")) return "image/png";
        if (p.endsWith(".jpg") || p.endsWith(".jpeg")) return "image/jpeg";
        if (p.endsWith(".webp")) return "image/webp";
        if (p.endsWith(".wav")) return "audio/wav";
        return "application/octet-stream";
    }

    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { return 0; }
}
