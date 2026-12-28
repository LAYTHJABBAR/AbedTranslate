package com.layth.abedtranslate;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared modern dark-glass UI helpers (all layouts are built in code). */
public final class Ui {
    public static final int GOLD = Color.parseColor("#E8C766");
    public static final int GOLD_SOFT = Color.parseColor("#F3DFA0");
    public static final int TEXT = Color.WHITE;
    public static final int MUTED = Color.parseColor("#B9C2E0");
    public static final int TEAL = Color.parseColor("#2DD4BF");

    private Ui() {}

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics()));
    }

    /** Deep navy -> indigo -> teal-night gradient background. */
    public static GradientDrawable background() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#0B1026"), Color.parseColor("#14204D"),
                        Color.parseColor("#0C2E3A")});
        return g;
    }

    /** Frosted-glass card: translucent white fill, hairline border, rounded corners. */
    public static GradientDrawable glass(Context c, int fillAlpha) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(c, 22));
        g.setColor(Color.argb(fillAlpha, 255, 255, 255));
        g.setStroke(Math.max(1, dp(c, 1)), Color.argb(70, 255, 255, 255));
        return g;
    }

    public static GradientDrawable pill(Context c, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(c, 999));
        g.setColor(color);
        return g;
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lpWeight(float weight) {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight);
    }
}
