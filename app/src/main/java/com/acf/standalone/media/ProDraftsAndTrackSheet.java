package com.acf.standalone.media;

import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.acf.standalone.core.AppExecutors;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.List;

/**
 * ProDraftsAndTrackSheet
 *
 * Final Wave:
 * 1. Project Drafts & Auto-Save Manager (Save, Reopen, Duplicate, Rename, Delete)
 * 2. Track Controls Sheet (Lock, Mute/Hide, Solo, Ripple Delete, Magnetic Snap)
 * 3. Clip Transform & Framing Sheet (Rotate 90°, Flip H, Flip V, Reset Framing)
 * 4. Cover / Thumbnail Extractor to Pictures/NEXORA_Covers/ via MediaStore
 */
public final class ProDraftsAndTrackSheet {

    private ProDraftsAndTrackSheet() {}

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    private static View makeChip(Context ctx, String label, boolean accent, Runnable onClick) {
        TextView b = new TextView(ctx);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(11.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(ctx, 12), dp(ctx, 7), dp(ctx, 12), dp(ctx, 7));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#1E222D"));
        bg.setCornerRadius(dp(ctx, 12));
        bg.setStroke(accent ? dp(ctx, 2) : 1, Color.parseColor(accent ? "#38BDF8" : "#374151"));
        b.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, 0, dp(ctx, 8), 0);
        b.setLayoutParams(lp);
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    /* 1. DRAFTS & AUTO-SAVE MANAGER */
    public static void openDraftsManagerDialog(
            Context ctx,
            VideoTimelineController ctrl,
            File projectsDir,
            Runnable onProjectRestored
    ) {
        if (projectsDir != null && !projectsDir.exists()) projectsDir.mkdirs();

        ScrollView sv = new ScrollView(ctx);
        final LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), dp(ctx, 12));
        col.setBackgroundColor(Color.parseColor("#14171F"));
        sv.addView(col);

        final AlertDialog[] dlgRef = new AlertDialog[1];
        final Runnable[] refreshList = new Runnable[1];
        refreshList[0] = () -> {
            col.removeAllViews();
            col.addView(makeChip(ctx, "+ Save Current as Named Draft", true, () -> {
                EditText et = new EditText(ctx);
                et.setHint("Draft name (e.g. Reel_Edit_1)");
                new AlertDialog.Builder(ctx)
                        .setTitle("Save Project Draft")
                        .setView(et)
                        .setPositiveButton("Save", (d, w) -> {
                            String name = et.getText().toString().trim();
                            String safe = name.isEmpty() ? "" : name.replaceAll("[^a-zA-Z0-9_-]", "_");
                            if (!safe.isEmpty() && projectsDir != null && new File(projectsDir, safe + ".json").exists()) {
                                Toast.makeText(ctx, "Draft '" + safe + "' already exists. Choose a unique name.", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            AppExecutors.io(() -> {
                                try {
                                    File saved = ctrl.saveProjectToJson(name);
                                    AppExecutors.main(() -> {
                                        Toast.makeText(ctx, "Saved draft: " + saved.getName(), Toast.LENGTH_SHORT).show();
                                        refreshList[0].run();
                                    });
                                } catch (Exception e) {
                                    AppExecutors.main(() -> Toast.makeText(ctx, "Save error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                                }
                            });
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }));

            File[] files = projectsDir != null ? projectsDir.listFiles((d, n) -> n.endsWith(".json") && !n.startsWith("recovery_autosave") && !n.startsWith("autosave_draft")) : null;
            if (files == null || files.length == 0) {
                TextView empty = new TextView(ctx);
                empty.setText("No saved drafts yet.");
                empty.setTextColor(Color.parseColor("#9CA3AF"));
                empty.setPadding(0, dp(ctx, 12), 0, dp(ctx, 4));
                col.addView(empty);
                return;
            }
            Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            for (final File f : files) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(ctx, 8), 0, dp(ctx, 8));

                TextView nameTv = new TextView(ctx);
                nameTv.setText("📄 " + f.getName());
                nameTv.setTextColor(Color.WHITE);
                nameTv.setTextSize(12.5f);
                nameTv.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
                nameTv.setOnClickListener(v -> {
                    AppExecutors.io(() -> {
                        try {
                            int n = ctrl.loadProjectFromJson(f);
                            List<String> missing = ctrl.getLastMissingMediaPaths();
                            AppExecutors.main(() -> {
                                if (dlgRef[0] != null && dlgRef[0].isShowing()) dlgRef[0].dismiss();
                                if (!missing.isEmpty()) {
                                    new AlertDialog.Builder(ctx)
                                            .setTitle("Missing Media (" + missing.size() + ")")
                                            .setMessage("Some clips in this draft were moved or deleted:\n" + missing.get(0))
                                            .setPositiveButton("Auto-Relink", (dm, wm) -> {
                                                java.util.Map<String, File> relinked = MediaLibraryManager.relinkMissingMedia(missing, ctx.getExternalFilesDir(null));
                                                Toast.makeText(ctx, "Relinked " + relinked.size() + " file(s)", Toast.LENGTH_SHORT).show();
                                                if (onProjectRestored != null) onProjectRestored.run();
                                            })
                                            .setNegativeButton("Skip Missing", (dm, wm) -> {
                                                if (onProjectRestored != null) onProjectRestored.run();
                                            })
                                            .show();
                                } else {
                                    Toast.makeText(ctx, "Opened " + f.getName() + " (" + n + " clips)", Toast.LENGTH_SHORT).show();
                                    if (onProjectRestored != null) onProjectRestored.run();
                                }
                            });
                        } catch (Exception e) {
                            AppExecutors.main(() -> Toast.makeText(ctx, "Open failed (project unchanged): " + e.getMessage(), Toast.LENGTH_LONG).show());
                        }
                    });
                });
                row.addView(nameTv);

                TextView moreBtn = new TextView(ctx);
                moreBtn.setText("⋮");
                moreBtn.setTextColor(Color.parseColor("#38BDF8"));
                moreBtn.setTextSize(16f);
                moreBtn.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 6), dp(ctx, 4));
                moreBtn.setOnClickListener(v -> {
                    new AlertDialog.Builder(ctx)
                            .setTitle(f.getName())
                            .setItems(new String[]{"Duplicate", "Rename", "Delete"}, (d, w) -> {
                                if (w == 0) {
                                    String baseName = f.getName().replace(".json", "");
                                    File dup = new File(projectsDir, baseName + "_copy.json");
                                    int copyIdx = 2;
                                    while (dup.exists()) {
                                        dup = new File(projectsDir, baseName + "_copy" + copyIdx + ".json");
                                        copyIdx++;
                                    }
                                    try (FileInputStream in = new FileInputStream(f); FileOutputStream out = new FileOutputStream(dup)) {
                                        byte[] buf = new byte[4096];
                                        int r;
                                        while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
                                        Toast.makeText(ctx, "Duplicated to " + dup.getName(), Toast.LENGTH_SHORT).show();
                                    } catch (Exception ex) {
                                        Toast.makeText(ctx, "Duplicate failed: " + ex.getMessage(), Toast.LENGTH_SHORT).show();
                                    }
                                    refreshList[0].run();
                                } else if (w == 1) {
                                    EditText ren = new EditText(ctx);
                                    ren.setText(f.getName().replace(".json", ""));
                                    new AlertDialog.Builder(ctx)
                                            .setTitle("Rename Draft")
                                            .setView(ren)
                                            .setPositiveButton("Rename", (d2, w2) -> {
                                                String nn = ren.getText().toString().trim().replaceAll("[^a-zA-Z0-9_-]", "_");
                                                if (nn.isEmpty()) {
                                                    Toast.makeText(ctx, "Invalid draft name", Toast.LENGTH_SHORT).show();
                                                    return;
                                                }
                                                File dst = new File(projectsDir, nn + ".json");
                                                if (dst.exists()) {
                                                    Toast.makeText(ctx, "Draft already exists", Toast.LENGTH_SHORT).show();
                                                    return;
                                                }
                                                if (!f.renameTo(dst)) {
                                                    Toast.makeText(ctx, "Rename failed", Toast.LENGTH_SHORT).show();
                                                }
                                                refreshList[0].run();
                                            }).setNegativeButton("Cancel", null).show();
                                } else {
                                    new AlertDialog.Builder(ctx)
                                            .setTitle("Delete Draft?")
                                            .setMessage("Permanently delete " + f.getName() + "?")
                                            .setPositiveButton("Delete", (d3, w3) -> {
                                                if (!f.delete()) {
                                                    Toast.makeText(ctx, "Delete failed", Toast.LENGTH_SHORT).show();
                                                }
                                                refreshList[0].run();
                                            })
                                            .setNegativeButton("Cancel", null)
                                            .show();
                                }
                            }).show();
                });
                row.addView(moreBtn);
                col.addView(row);
            }
        };
        refreshList[0].run();

        dlgRef[0] = new AlertDialog.Builder(ctx)
                .setTitle("Project Drafts & Auto-Save")
                .setView(sv)
                .setNegativeButton("Close", null)
                .create();
        dlgRef[0].show();
    }

    /* 2. TRACK CONTROLS & TIMELINE TOGGLES SHEET */
    public static void openTrackControlsSheet(Context ctx, LinearLayout sheet, VideoTimelineController ctrl, Runnable onUpdated) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);
        ProNleProjectModel pm = ProNleProjectModel.INSTANCE;

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = new TextView(ctx);
        tv.setText("Track Controls • Lock • Mute/Hide • Snap");
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(13.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        hdr.addView(tv);
        TextView done = new TextView(ctx);
        done.setText("✓");
        done.setTextColor(Color.WHITE);
        done.setTextSize(17f);
        done.setPadding(dp(ctx, 10), dp(ctx, 2), dp(ctx, 4), dp(ctx, 2));
        done.setOnClickListener(v -> sheet.setVisibility(View.GONE));
        hdr.addView(done);
        sheet.addView(hdr);

        addToggle(ctx, sheet, "Lock Main Video Track", pm.mainTrackLocked, c -> pm.mainTrackLocked = c);
        addToggle(ctx, sheet, "Hide Main Video Track", pm.mainTrackHidden, c -> {
            pm.mainTrackHidden = c;
            if (onUpdated != null) onUpdated.run();
        });
        boolean muted = ctrl != null && !ctrl.getClips().isEmpty() && ctrl.getClips().get(0).volume == 0f;
        addToggle(ctx, sheet, "Mute Original Clip Audio (Solo External)", muted, c -> {
            if (ctrl != null) ctrl.toggleMuteAllClips(c);
            if (onUpdated != null) onUpdated.run();
        });
        addToggle(ctx, sheet, "Ripple Delete", pm.rippleDelete, c -> pm.rippleDelete = c);
        addToggle(ctx, sheet, "Magnetic Snap", pm.magneticSnap, c -> pm.magneticSnap = c);
    }

    private static void addToggle(Context ctx, LinearLayout parent, String label, boolean init, java.util.function.Consumer<Boolean> onChanged) {
        Switch sw = new Switch(ctx);
        sw.setText(label);
        sw.setTextColor(Color.WHITE);
        sw.setTextSize(12f);
        sw.setPadding(0, dp(ctx, 4), 0, dp(ctx, 4));
        sw.setChecked(init);
        sw.setOnCheckedChangeListener((b, c) -> { if (onChanged != null) onChanged.accept(c); });
        parent.addView(sw);
    }

    /* 3. TRANSFORM & FRAMING SHEET */
    public static void openTransformFramingSheet(Context ctx, LinearLayout sheet, ProNleWorkspaceBuilder.StudioDockCallback cb) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = new TextView(ctx);
        tv.setText("Transform & Framing");
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(14f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        hdr.addView(tv);
        TextView done = new TextView(ctx);
        done.setText("✓");
        done.setTextColor(Color.WHITE);
        done.setTextSize(17f);
        done.setPadding(dp(ctx, 10), dp(ctx, 2), dp(ctx, 4), dp(ctx, 2));
        done.setOnClickListener(v -> sheet.setVisibility(View.GONE));
        hdr.addView(done);
        sheet.addView(hdr);

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(ctx, 10), 0, dp(ctx, 6));
        row.addView(makeChip(ctx, "↻ Rotate 90°", true, () -> { if (cb != null) cb.onTransformAction("rotate_90"); }));
        row.addView(makeChip(ctx, "⇄ Flip H", false, () -> { if (cb != null) cb.onTransformAction("flip_h"); }));
        row.addView(makeChip(ctx, "⇅ Flip V", false, () -> { if (cb != null) cb.onTransformAction("flip_v"); }));
        row.addView(makeChip(ctx, "↺ Reset", false, () -> { if (cb != null) cb.onTransformAction("reset"); }));
        sheet.addView(row);
    }

    /* 4. COVER / THUMBNAIL EXTRACTOR TO Pictures/NEXORA_Covers/ */
    public static void extractCoverToPictures(Context ctx, VideoTimelineController ctrl, File activeVideo, File fallbackDir) {
        File targetVideo = activeVideo;
        long localUs = 0L;
        if (ctrl != null && !ctrl.getClips().isEmpty()) {
            List<VideoTimelineController.TimelineClip> clips = ctrl.getClips();
            long ph = ctrl.getPlayheadMs();
            long acc = 0L;
            for (int k = 0; k < clips.size(); k++) {
                VideoTimelineController.TimelineClip c = clips.get(k);
                long eff = Math.max(200L, c.effectiveDurationMs());
                if (ph <= acc + eff || k == clips.size() - 1) {
                    if (c.sourceFile != null && c.sourceFile.exists()) targetVideo = c.sourceFile;
                    long rel = Math.max(0L, Math.min(eff, ph - acc));
                    long maxUs = Math.max(1000L, c.sourceDurationMs * 1000L);
                    localUs = Math.max(0L, Math.min(maxUs, (c.trimStartMs + rel) * 1000L));
                    break;
                }
                acc += eff;
            }
        }
        if (targetVideo == null || !targetVideo.exists()) {
            Toast.makeText(ctx, "Import a valid video clip first", Toast.LENGTH_SHORT).show();
            return;
        }
        final File srcFile = targetVideo;
        final long captureUs = localUs;
        AppExecutors.io(() -> {
            MediaMetadataRetriever mmr = new MediaMetadataRetriever();
            Bitmap frame = null;
            try {
                mmr.setDataSource(srcFile.getAbsolutePath());
                frame = mmr.getFrameAtTime(captureUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                if (frame == null) throw new IllegalStateException("Could not decode frame");
                String fileName = "NEXORA_Cover_" + System.currentTimeMillis() + ".png";
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                    cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                    cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/NEXORA_Covers");
                    Uri uri = ctx.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                    if (uri != null) {
                        try (OutputStream os = ctx.getContentResolver().openOutputStream(uri)) {
                            frame.compress(Bitmap.CompressFormat.PNG, 100, os);
                        }
                    }
                } else {
                    File picDir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "NEXORA_Covers");
                    if (!picDir.exists()) picDir.mkdirs();
                    File out = new File(picDir, fileName);
                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        frame.compress(Bitmap.CompressFormat.PNG, 100, fos);
                    }
                }
                AppExecutors.main(() -> Toast.makeText(ctx, "✓ Cover saved to Pictures/NEXORA_Covers/" + fileName, Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                AppExecutors.main(() -> Toast.makeText(ctx, "Cover extract failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            } finally {
                if (frame != null && !frame.isRecycled()) frame.recycle();
                try { mmr.release(); } catch (Exception ignored) {}
            }
        });
    }
}
