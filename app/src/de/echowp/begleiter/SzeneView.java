package de.echowp.begleiter;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

/**
 * Steigendes Wasser mit Blasen und Fisch, dazu Konfetti. Kurz, danach ist die Ansicht wieder leer.
 * Das Wasser hat zwei Schichten: kräftig hinter Echo, nur ein Hauch davor, damit Echo und Schrift klar bleiben.
 */
final class SzeneView extends View {
    private static final long KONFETTI = 4000;
    private static final int[] BUNT = {0xFFD97757, 0xFFFFD36B, 0xFFF3E7D9, 0xFF7FD4FF, 0xFF6FCF7C};
    private final Paint p = new Paint();
    private final boolean bewegt = ValueAnimator.areAnimatorsEnabled();
    private final float dp;
    private final SzeneView hinten;
    private long wasserAb, wasserBis, konfettiAb = -KONFETTI;
    private float von, bis;

    /** @param hinten die Schicht hinter Echo; null, wenn diese es selbst ist */
    SzeneView(Context c, SzeneView hinten) {
        super(c);
        this.hinten = hinten;
        dp = Ui.dp(c, 1);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Füllstand 0 bis 1, vor und nach dem Glas. */
    void wasser(float vorher, float nachher, long ms) {
        von = vorher;
        bis = nachher;
        wasserAb = SystemClock.uptimeMillis();
        wasserBis = wasserAb + ms;
        if (hinten != null) hinten.wasser(vorher, nachher, ms);
        invalidate();
    }

    void konfetti() {
        if (!bewegt) return;
        konfettiAb = SystemClock.uptimeMillis();
        invalidate();
    }

    void leeren() {
        if (wasserBis == 0 && konfettiAb < 0) return;
        if (hinten != null) hinten.leeren();
        wasserBis = 0;
        konfettiAb = -KONFETTI;
        invalidate();
    }

    private static float weich(float a) {
        a = Math.max(0, Math.min(1, a));
        return a * a * (3 - 2 * a);
    }

    private static float zufall(int n) {
        double x = Math.sin(n * 127.1 + 11.7) * 43758.5453;
        return (float) (x - Math.floor(x));
    }

    @Override
    protected void onDraw(Canvas c) {
        long t = SystemClock.uptimeMillis();
        boolean an = false;
        if (t < wasserBis) {
            wasser(c, t);
            an = true;
        }
        if (t - konfettiAb < KONFETTI) {
            konfetti(c, (t - konfettiAb) / 1000f);
            an = true;
        }
        if (an) postInvalidateDelayed(bewegt ? 25 : 500);
    }

    private void klotz(Canvas c, int farbe, float x, float y, float b, float h) {
        p.setColor(farbe);
        c.drawRect(Math.round(x), Math.round(y), Math.round(x + b), Math.round(y + h), p);
    }

    private void wasser(Canvas c, long t) {
        float s = (t - wasserAb) / 1000f, rest = (wasserBis - t) / 1000f, b = getWidth(), h = getHeight();
        float stand = von + (bis - von) * weich(s / 1.4f);
        if (!bewegt) stand = bis;
        else stand *= weich(s / 0.7f) * weich(rest / 0.8f); // erst hereinlaufen, am Ende ablaufen
        float oben = h * (1 - stand * 0.9f), g = 8 * dp;
        for (float x = 0; x < b; x += g) {
            float w = !bewegt ? 0 : (float) (Math.sin(x / b * 9 + s * 2.6) * 7 + Math.sin(x / b * 17 - s * 3.7) * 4) * dp * Math.min(1, stand * 8);
            float y = Math.round((oben + w) / (4 * dp)) * 4 * dp;
            if (hinten == null) {
                klotz(c, 0xFF123F5E, x, y, g, h - y);
                klotz(c, 0xFF184F75, x, y, g, Math.min(h - y, 60 * dp));
                continue;
            }
            klotz(c, 0x303FA0E0, x, y, g, h - y);
            klotz(c, 0xD0BDE8FF, x, y, g, 4 * dp);
            klotz(c, 0x607FD4FF, x, y + 4 * dp, g, 6 * dp);
        }
        if (hinten == null) return;
        for (int i = 0; i < 16 && bewegt; i++) {
            float a = (s * (0.16f + zufall(i) * 0.2f) + zufall(i + 40)) % 1, y = h - a * h, r = (4 + zufall(i + 80) * 8) * dp;
            if (y < oben + 14 * dp) continue;
            float x = zufall(i + 120) * b + (float) Math.sin(s * 2 + i) * 6 * dp;
            klotz(c, 0x80DFF5FF, x, y, r, r);
            klotz(c, 0xD0FFFFFF, x + r * 0.2f, y + r * 0.2f, r * 0.3f, r * 0.3f);
        }
        if (bewegt && stand > 0.2f) fisch(c, b * 1.15f - s * b * 0.3f, h - h * stand * 0.19f + (float) Math.sin(s * 3) * 6 * dp, 4 * dp, s);
    }

    private void fisch(Canvas c, float x, float y, float g, float s) {
        int f = 0xFFFFD36B, d = 0xFFE8A93A;
        klotz(c, f, x + g, y, g * 6, g * 4);
        klotz(c, f, x + 2 * g, y - g, g * 4, g * 6);
        klotz(c, d, x + 4 * g, y, g, g * 4);
        float w = Math.sin(s * 14) > 0 ? g : 0;
        klotz(c, d, x + 7 * g, y + g, g, g * 2);
        klotz(c, d, x + 8 * g, y - g + w, g * 1.5f, g * 6 - 2 * w);
        klotz(c, 0xFF120F0E, x + 2 * g, y + g, g, g);
    }

    private void konfetti(Canvas c, float s) {
        float b = getWidth(), h = getHeight();
        for (int i = 0; i < 90; i++) {
            float seite = i % 2 == 0 ? 0 : 1, kraft = 0.55f + zufall(i) * 0.6f;
            // Zwei Fontänen aus den unteren Ecken
            float x = b * seite + (seite == 0 ? 1 : -1) * b * (0.1f + zufall(i + 200) * 0.75f) * (1 - (float) Math.exp(-s * 1.6f));
            float y = h - h * kraft * 1.5f * s + h * 0.62f * s * s;
            if (y > h || s < zufall(i + 300) * 0.25f) continue;
            float g = (5 + zufall(i + 400) * 6) * dp, drehung = Math.abs((float) Math.sin(s * 7 + i));
            klotz(c, BUNT[i % BUNT.length], x, y, g, Math.max(2 * dp, g * drehung));
        }
    }
}
