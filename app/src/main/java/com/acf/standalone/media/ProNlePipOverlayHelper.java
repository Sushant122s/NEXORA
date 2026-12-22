package com.acf.standalone.media;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

public final class ProNlePipOverlayHelper {

    private ProNlePipOverlayHelper() {}

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static View buildPipOverlayView(Context ctx, FrameLayout stageFrame, ProNleProjectModel.PipTrackItem pip, Runnable onChanged) {
        if (pip == null || pip.hidden || pip.mediaFile == null || !pip.mediaFile.exists()) return null;

        ImageView iv = new ImageView(ctx);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setAlpha(Math.max(0.05f, Math.min(1f, pip.opacity)));

        try {
            if (pip.isVideo) {
                MediaMetadataRetriever mmr = new MediaMetadataRetriever();
                mmr.setDataSource(pip.mediaFile.getAbsolutePath());
                Bitmap frame = mmr.getFrameAtTime(0L);
                mmr.release();
                if (frame != null) iv.setImageBitmap(frame);
            } else {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = 2;
                Bitmap bmp = BitmapFactory.decodeFile(pip.mediaFile.getAbsolutePath(), opts);
                if (bmp != null) iv.setImageBitmap(bmp);
            }
        } catch (Exception ignored) {}

        int baseW = Math.max(dp(ctx, 80), Math.round(ctx.getResources().getDisplayMetrics().widthPixels * Math.max(0.15f, Math.min(0.95f, pip.scale))));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(baseW, baseW);
        lp.gravity = Gravity.TOP | Gravity.START;
        iv.setLayoutParams(lp);

        stageFrame.post(() -> {
            int sw = Math.max(1, stageFrame.getWidth());
            int sh = Math.max(1, stageFrame.getHeight());
            iv.setX(pip.xNorm * sw - iv.getWidth() * 0.5f);
            iv.setY(pip.yNorm * sh - iv.getHeight() * 0.5f);
        });

        final ScaleGestureDetector scaleDet = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                pip.scale = Math.max(0.15f, Math.min(0.95f, pip.scale * d.getScaleFactor()));
                int nw = Math.round(ctx.getResources().getDisplayMetrics().widthPixels * pip.scale);
                FrameLayout.LayoutParams nlp = (FrameLayout.LayoutParams) iv.getLayoutParams();
                nlp.width = nw;
                nlp.height = nw;
                iv.setLayoutParams(nlp);
                return true;
            }
        });

        final float[] drag = {0f, 0f};
        iv.setOnTouchListener((v, ev) -> {
            scaleDet.onTouchEvent(ev);
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
                drag[0] = v.getX() - ev.getRawX();
                drag[1] = v.getY() - ev.getRawY();
                return true;
            } else if (ev.getActionMasked() == MotionEvent.ACTION_MOVE && ev.getPointerCount() == 1) {
                float nx = ev.getRawX() + drag[0];
                float ny = ev.getRawY() + drag[1];
                v.setX(nx);
                v.setY(ny);
                int sw = Math.max(1, stageFrame.getWidth());
                int sh = Math.max(1, stageFrame.getHeight());
                pip.xNorm = Math.max(0.05f, Math.min(0.95f, (nx + v.getWidth() * 0.5f) / sw));
                pip.yNorm = Math.max(0.05f, Math.min(0.95f, (ny + v.getHeight() * 0.5f) / sh));
                return true;
            } else if (ev.getActionMasked() == MotionEvent.ACTION_UP) {
                if (onChanged != null) onChanged.run();
                return true;
            }
            return true;
        });

        return iv;
    }

    public static void openQuickPipSheet(Context ctx, LinearLayout sheet, ProNleProjectModel.PipTrackItem pip, Runnable onRefresh) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(ctx);
        title.setText("Overlay (PIP) Controls");
        title.setTextColor(Color.WHITE);
        title.setTextSize(14f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(title);

        TextView delBtn = new TextView(ctx);
        delBtn.setText("🗑 Remove");
        delBtn.setTextColor(Color.parseColor("#FB7185"));
        delBtn.setTextSize(12f);
        delBtn.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4));
        delBtn.setOnClickListener(v -> {
            ProNleProjectModel.INSTANCE.pipTracks.remove(pip);
            sheet.setVisibility(View.GONE);
            Toast.makeText(ctx, "Overlay removed", Toast.LENGTH_SHORT).show();
            if (onRefresh != null) onRefresh.run();
        });
        hdr.addView(delBtn);

        TextView done = new TextView(ctx);
        done.setText("✓");
        done.setTextColor(Color.WHITE);
        done.setTextSize(17f);
        done.setPadding(dp(ctx, 10), dp(ctx, 2), dp(ctx, 6), dp(ctx, 2));
        done.setOnClickListener(v -> sheet.setVisibility(View.GONE));
        hdr.addView(done);
        sheet.addView(hdr);

        TextView opLbl = new TextView(ctx);
        opLbl.setText("Opacity: " + Math.round(pip.opacity * 100) + "%");
        opLbl.setTextColor(Color.parseColor("#D1D5DB"));
        opLbl.setTextSize(11.5f);
        sheet.addView(opLbl);

        SeekBar opBar = new SeekBar(ctx);
        opBar.setMax(100);
        opBar.setProgress(Math.round(pip.opacity * 100));
        opBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (!u) return;
                pip.opacity = Math.max(0.05f, p / 100f);
                opLbl.setText("Opacity: " + p + "%");
                if (onRefresh != null) onRefresh.run();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        sheet.addView(opBar);

        TextView scLbl = new TextView(ctx);
        scLbl.setText("Size: " + Math.round(pip.scale * 100) + "%");
        scLbl.setTextColor(Color.parseColor("#D1D5DB"));
        scLbl.setTextSize(11.5f);
        sheet.addView(scLbl);

        SeekBar scBar = new SeekBar(ctx);
        scBar.setMax(95);
        scBar.setProgress(Math.max(15, Math.round(pip.scale * 100)));
        scBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (!u) return;
                pip.scale = Math.max(0.15f, p / 100f);
                scLbl.setText("Size: " + p + "%");
                if (onRefresh != null) onRefresh.run();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        sheet.addView(scBar);
    }
}
