package com.acf.standalone.media;

import android.app.Activity;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * ProNleTransitionSheet
 *
 * Dark slide-up bottom sheet used by the transition badge between clips.
 * Options: None, Black Fade, Mix, Pull in, Shake, Vertical Blur, Apply to all.
 */
public final class ProNleTransitionSheet {

    public interface Listener {
        void onTransition(String id, boolean applyToAll);
    }

    public static final String[] IDS = {
        "none", "black_fade", "mix", "pull_in", "shake", "vertical_blur"
    };
    public static final String[] LABELS = {
        "None", "Black Fade", "Mix", "Pull in", "Shake", "Vertical Blur"
    };

    private final Activity activity;
    private final Listener listener;
    private View root;
    private boolean applyToAll = false;
    private TextView applyToggle;

    public ProNleTransitionSheet(Activity activity, Listener listener) {
        this.activity = activity;
        this.listener = listener;
    }

    private int dp(float v) {
        return (int) (v * activity.getResources().getDisplayMetrics().density + 0.5f);
    }

    public boolean isShowing() {
        return root != null && root.getParent() != null;
    }

    public void show() {
        if (isShowing()) return;

        final FrameLayout overlay = new FrameLayout(activity);
        overlay.setBackgroundColor(Color.parseColor("#AA000000"));
        overlay.setClickable(true);
        overlay.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { dismiss(); }
        });

        final LinearLayout sheet = new LinearLayout(activity);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackgroundColor(Color.parseColor("#141414"));
        sheet.setPadding(dp(16), dp(14), dp(16), dp(20));
        sheet.setClickable(true);

        TextView title = new TextView(activity);
        title.setText("Transition");
        title.setTextColor(Color.WHITE);
        title.setTextSize(16f);
        title.setGravity(Gravity.CENTER);
        sheet.addView(title);

        for (int i = 0; i < IDS.length; i++) {
            final String id = IDS[i];
            TextView row = new TextView(activity);
            row.setText(LABELS[i]);
            row.setTextColor(Color.WHITE);
            row.setTextSize(15f);
            row.setPadding(dp(12), dp(14), dp(12), dp(14));
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (listener != null) listener.onTransition(id, applyToAll);
                    dismiss();
                }
            });
            sheet.addView(row);
        }

        applyToggle = new TextView(activity);
        applyToggle.setText("Apply to all");
        applyToggle.setTextColor(Color.parseColor("#00E5FF"));
        applyToggle.setTextSize(15f);
        applyToggle.setPadding(dp(12), dp(14), dp(12), dp(14));
        applyToggle.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                applyToAll = !applyToAll;
                applyToggle.setText(applyToAll ? "Apply to all: ON" : "Apply to all");
            }
        });
        sheet.addView(applyToggle);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM;
        overlay.addView(sheet, lp);

        activity.addContentView(overlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        sheet.setTranslationY(600f);
        sheet.animate().translationY(0f).setDuration(220L)
                .setInterpolator(new DecelerateInterpolator()).start();

        root = overlay;
    }

    public void dismiss() {
        if (root == null) return;
        View r = root;
        root = null;
        try {
            if (r.getParent() instanceof android.view.ViewGroup) {
                ((android.view.ViewGroup) r.getParent()).removeView(r);
            }
        } catch (Exception e) {
            android.util.Log.w("NEXORA", "transition sheet dismiss", e);
        }
    }
}
