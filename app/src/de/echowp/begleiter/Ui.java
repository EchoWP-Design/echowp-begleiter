package de.echowp.begleiter;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Kleine Bausteine für die Oberfläche: Schwarz mit Gelb (EchoWP), Echo selbst bleibt orange. */
final class Ui {
    static final int GELB = 0xFFFFD400, SCHWARZ = 0xFF0A0A0A, KARTE = 0xFF1B1B1B, HELL = 0xFFF2F2F2, GRAU = 0xFFB0B0B0;
    static final int ORANGE = 0xFFD97757, CREME = 0xFFF3E7D9, MATT = 0xFFB5A398, GRUEN = 0xFF6FCF7C, ROT = 0xFFFF7B6B;

    private Ui() { }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static Typeface pixel(Context c) {
        return Typeface.createFromAsset(c.getAssets(), "Silkscreen-Bold.ttf");
    }

    static TextView text(Context c, String t, float sp, int farbe) {
        TextView v = new TextView(c);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(farbe);
        return v;
    }

    static TextView knopf(Context c, String t, boolean voll, View.OnClickListener k) {
        TextView v = text(c, t, 16, voll ? SCHWARZ : GELB);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(c, 48));
        v.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 8));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(c, 10));
        g.setColor(voll ? GELB : Color.TRANSPARENT);
        g.setStroke(dp(c, 2), GELB);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), g, null));
        v.setOnClickListener(k);
        v.setFocusable(true);
        return v;
    }

    static LinearLayout karte(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(c, 14));
        g.setColor(KARTE);
        l.setBackground(g);
        l.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        return l;
    }

    static LinearLayout.LayoutParams breit(Context c, int oben) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(c, oben);
        return p;
    }

    /** Scrollende Seite mit gelber Überschrift auf Schwarz. Rückgabe: Bereich für den Inhalt. */
    static LinearLayout seite(Activity a, String titel) {
        LinearLayout ganz = new LinearLayout(a);
        ganz.setOrientation(LinearLayout.VERTICAL);
        ganz.setBackgroundColor(SCHWARZ);
        ganz.setFitsSystemWindows(true);
        TextView t = text(a, titel, 24, GELB);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(a, 20), dp(a, 16), dp(a, 20), dp(a, 12));
        ganz.addView(t);
        ScrollView s = new ScrollView(a);
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(a, 16), 0, dp(a, 16), dp(a, 32));
        s.addView(l);
        ganz.addView(s, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        a.setContentView(ganz);
        return l;
    }

    static TextView abschnitt(LinearLayout l, String t) {
        TextView v = text(l.getContext(), t, 18, GELB);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        l.addView(v, breit(l.getContext(), 24));
        return v;
    }

    static void hinweis(LinearLayout l, String t) {
        l.addView(text(l.getContext(), t, 14, GRAU), breit(l.getContext(), 4));
    }
}
