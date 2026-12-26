package com.acf.standalone.ui;

import android.animation.ArgbEvaluator;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

public final class UiKit {
    private final Context ctx;
    public boolean darkTheme = true;
    private ValueAnimator waveAnimator;

    public UiKit(Context ctx) {
        this.ctx = ctx;
    }

    public int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    public int cBg() { return darkTheme ? 0xff090B10 : 0xffF8FAFC; }
    public int cCard() { return darkTheme ? 0xff151924 : 0xffFFFFFF; }
    public int cStroke() { return darkTheme ? 0xff273043 : 0xffCBD5E1; }
    public int cInput() { return darkTheme ? 0xff1C2230 : 0xffE2E8F0; }
    public int cMain() { return darkTheme ? 0xffF8FAFC : 0xff0F172A; }
    public int cSub() { return darkTheme ? 0xff94A3B8 : 0xff475569; }
    public int cAccent() { return darkTheme ? 0xff22D3EE : 0xff0891B2; }

    public void animateEntry(View target) {
        target.setAlpha(0f);
        target.setTranslationY(dp(18));
        target.setScaleX(0.985f);
        target.setScaleY(0.985f);
        target.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(260)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    public void pulse(View view) {
        ObjectAnimator anim = ObjectAnimator.ofPropertyValuesHolder(view,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 0.94f, 1.02f, 1f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.94f, 1.02f, 1f));
        anim.setDuration(200);
        anim.start();
    }

    public void attachClickFeel(View v) {
        v.setOnTouchListener((view, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.96f).scaleY(0.96f).setDuration(70).start();
            } else if (ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            }
            return false;
        });
    }

    public Drawable waterRipple(Drawable content, int radiusDp, boolean brightWave) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(radiusDp));
        int waveColor = brightWave ? 0x55FFFFFF : (darkTheme ? 0x4438BDF8 : 0x336C47FF);
        return new RippleDrawable(ColorStateList.valueOf(waveColor), content, mask);
    }

    public Drawable cardBg(int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(cCard());
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(dp(1), cStroke());
        return waterRipple(gd, radiusDp, false);
    }

    public GradientDrawable cosmicHeroGrad(int radiusDp) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xff0D1321, 0xff1E1B4B, 0xff0E7490}
        );
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(dp(1), 0x6622D3EE);
        return gd;
    }

    public Drawable pillGrad(int radiusDp) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xff7C3AED, 0xff06B6D4}
        );
        gd.setCornerRadius(dp(radiusDp));
        return waterRipple(gd, radiusDp, true);
    }

    public Drawable solidPill(int colorHex, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(colorHex);
        gd.setCornerRadius(dp(radiusDp));
        return waterRipple(gd, radiusDp, true);
    }

    public Drawable roundBadge(int color, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(color);
        gd.setCornerRadius(dp(radiusDp));
        return waterRipple(gd, radiusDp, false);
    }

    public void startLiquidWave(final GradientDrawable target) {
        stopLiquidWave();
        waveAnimator = ValueAnimator.ofFloat(0f, 1f);
        waveAnimator.setDuration(4200);
        waveAnimator.setRepeatCount(ValueAnimator.INFINITE);
        waveAnimator.setRepeatMode(ValueAnimator.REVERSE);
        final ArgbEvaluator eval = new ArgbEvaluator();
        waveAnimator.addUpdateListener(anim -> {
            float f = (float) anim.getAnimatedValue();
            int c1 = (int) eval.evaluate(f, 0xff090B10, 0xff0D1321);
            int c2 = (int) eval.evaluate(f, 0xff1E1B4B, 0xff4C1D95);
            int c3 = (int) eval.evaluate(f, 0xff0E7490, 0xff0891B2);
            target.setColors(new int[]{c1, c2, c3});
        });
        waveAnimator.start();
    }

    public void stopLiquidWave() {
        if (waveAnimator != null) {
            waveAnimator.cancel();
            waveAnimator = null;
        }
    }

    public LinearLayout card(LinearLayout parent, String kicker, String heading) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        card.setBackground(cardBg(22));
        card.setElevation(dp(3));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(20);
        parent.addView(card, lp);

        if (kicker != null && !kicker.isEmpty()) {
            TextView kv = new TextView(ctx);
            kv.setText(kicker.toUpperCase(Locale.US));
            kv.setTextColor(cAccent());
            kv.setTextSize(10);
            kv.setLetterSpacing(0.08f);
            kv.setTypeface(Typeface.DEFAULT_BOLD);
            card.addView(kv);
        }
        if (heading != null && !heading.isEmpty()) {
            TextView hv = new TextView(ctx);
            hv.setText(heading);
            hv.setTextColor(cMain());
            hv.setTextSize(17);
            hv.setTypeface(Typeface.DEFAULT_BOLD);
            LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(-1, -2);
            hLp.topMargin = dp(4);
            hLp.bottomMargin = dp(12);
            card.addView(hv, hLp);
        }
        return card;
    }

    public TextView text(LinearLayout parent, String s, int sizeSp, boolean bold) {
        TextView tv = new TextView(ctx);
        tv.setText(s);
        tv.setTextColor(bold ? cMain() : cSub());
        tv.setTextSize(sizeSp);
        tv.setLineSpacing(dp(3), 1.12f);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(5);
        lp.bottomMargin = dp(6);
        parent.addView(tv, lp);
        return tv;
    }

    public EditText input(LinearLayout parent, String hint, boolean secret, List<View> interactiveCollector) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setHintTextColor(cSub());
        et.setTextColor(cMain());
        et.setTextSize(14);
        et.setPadding(dp(16), dp(14), dp(16), dp(14));
        et.setBackground(roundBadge(cInput(), 16));
        et.setInputType(secret
                ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD)
                : InputType.TYPE_CLASS_TEXT);
        if (secret && Build.VERSION.SDK_INT >= 26) {
            et.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(9);
        lp.bottomMargin = dp(7);
        parent.addView(et, lp);
        if (interactiveCollector != null) interactiveCollector.add(et);
        return et;
    }

    public Button button(LinearLayout parent, String label, boolean primary, List<View> interactiveCollector, Runnable action) {
        Button b = new Button(ctx);
        b.setText(label);
        b.setAllCaps(false);
        b.setMinHeight(dp(48));
        b.setContentDescription(label);
        b.setTextColor(primary ? Color.WHITE : cMain());
        b.setTextSize(13);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(16), dp(14), dp(16), dp(14));
        b.setBackground(primary ? pillGrad(16) : roundBadge(cInput(), 16));
        b.setElevation(primary ? dp(4) : 0);
        attachClickFeel(b);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(9);
        lp.bottomMargin = dp(7);
        parent.addView(b, lp);
        if (interactiveCollector != null) interactiveCollector.add(b);
        b.setOnClickListener(v -> {
            pulse(b);
            action.run();
        });
        return b;
    }

    public Spinner spinner(LinearLayout parent, String[] options) {
        Spinner s = new Spinner(ctx);
        s.setBackground(roundBadge(cInput(), 14));
        s.setAdapter(new ArrayAdapter<String>(ctx, android.R.layout.simple_spinner_item, options) {
            @Override
            public View getView(int p, View v, ViewGroup g) {
                TextView t = (TextView) super.getView(p, v, g);
                t.setTextColor(cMain());
                t.setPadding(dp(12), dp(12), dp(12), dp(12));
                return t;
            }

            @Override
            public View getDropDownView(int p, View v, ViewGroup g) {
                TextView t = (TextView) super.getDropDownView(p, v, g);
                t.setTextColor(cMain());
                t.setBackgroundColor(cCard());
                t.setPadding(dp(14), dp(14), dp(14), dp(14));
                return t;
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        lp.bottomMargin = dp(6);
        parent.addView(s, lp);
        return s;
    }

    public void settingRow(LinearLayout parent, String icon, String title, String subtitle, int badgeColor, Runnable onClick) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(13), dp(10), dp(13));
        row.setBackground(waterRipple(new GradientDrawable(), 14, false));
        attachClickFeel(row);
        row.setClickable(true);
        row.setOnClickListener(v -> {
            pulse(row);
            onClick.run();
        });

        TextView ico = new TextView(ctx);
        ico.setText(icon);
        ico.setTextSize(15);
        ico.setTextColor(Color.WHITE);
        ico.setGravity(Gravity.CENTER);
        ico.setBackground(roundBadge(badgeColor, 12));
        row.addView(ico, new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout mid = new LinearLayout(ctx);
        mid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(0, -2, 1f);
        mLp.leftMargin = dp(14);
        row.addView(mid, mLp);

        TextView t1 = new TextView(ctx);
        t1.setText(title);
        t1.setTextColor(cMain());
        t1.setTextSize(14);
        t1.setTypeface(Typeface.DEFAULT_BOLD);
        mid.addView(t1);

        TextView t2 = new TextView(ctx);
        t2.setText(subtitle);
        t2.setTextColor(cSub());
        t2.setTextSize(11);
        mid.addView(t2);

        TextView chev = new TextView(ctx);
        chev.setText("›");
        chev.setTextColor(cSub());
        chev.setTextSize(20);
        row.addView(chev);

        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    public void bentoTile(LinearLayout row, String emoji, String title, String subtitle, int accentColor, boolean rightMargin, Runnable onClick) {
        LinearLayout tile = new LinearLayout(ctx);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(16), dp(18), dp(16), dp(18));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(cCard());
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), (accentColor & 0x00FFFFFF) | 0x66000000);
        tile.setBackground(waterRipple(bg, 20, false));
        tile.setElevation(dp(4));
        attachClickFeel(tile);
        tile.setClickable(true);
        tile.setOnClickListener(v -> {
            pulse(tile);
            onClick.run();
        });

        TextView ico = new TextView(ctx);
        ico.setText(emoji);
        ico.setTextSize(18);
        ico.setTextColor(Color.WHITE);
        ico.setGravity(Gravity.CENTER);
        ico.setBackground(roundBadge(accentColor, 14));
        tile.addView(ico, new LinearLayout.LayoutParams(dp(44), dp(44)));

        TextView t1 = new TextView(ctx);
        t1.setText(title);
        t1.setTextColor(cMain());
        t1.setTextSize(14);
        t1.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams t1Lp = new LinearLayout.LayoutParams(-1, -2);
        t1Lp.topMargin = dp(12);
        tile.addView(t1, t1Lp);

        TextView t2 = new TextView(ctx);
        t2.setText(subtitle);
        t2.setTextColor(cSub());
        t2.setTextSize(11);
        t2.setLineSpacing(dp(2), 1.05f);
        LinearLayout.LayoutParams t2Lp = new LinearLayout.LayoutParams(-1, -2);
        t2Lp.topMargin = dp(3);
        tile.addView(t2, t2Lp);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
        if (rightMargin) lp.rightMargin = dp(6);
        else lp.leftMargin = dp(6);
        row.addView(tile, lp);
    }

    public void chip(LinearLayout row, String label, int accentColor, Runnable onClick) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(13), dp(8), dp(13), dp(8));
        GradientDrawable gd = new GradientDrawable();
        gd.setColor((accentColor & 0x00FFFFFF) | 0x33000000);
        gd.setCornerRadius(dp(16));
        gd.setStroke(dp(1), accentColor);
        tv.setBackground(waterRipple(gd, 16, true));
        attachClickFeel(tv);
        tv.setOnClickListener(v -> {
            pulse(tv);
            onClick.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = dp(8);
        row.addView(tv, lp);
    }
}
