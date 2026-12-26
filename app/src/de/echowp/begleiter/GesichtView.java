package de.echowp.begleiter;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

/**
 * Echo, der orange Pixel-Roboter, gezeichnet auf 200 × 150 Rasterpunkten. Alle Bewegungen hängen nur an der Uhr.
 * Im Ruhemodus bleiben die Augen: wenige Bilder je Sekunde, schwaches Licht.
 */
final class GesichtView extends View {
    static final int NORMAL = 0, FROH = 1, GENERVT = 2, FOKUS = 3, STAUNT = 4, SCHLAEFT = 5, STRENG = 6;
    /** Zubehör für die Gewohnheiten. */
    static final int OHNE = 0, TAUCHEN = 1, STRECKEN = 2, BUCH = 3;
    /** Haltungen beim Dehnen. */
    static final int HOCH = 0, LINKS = 1, RECHTS = 2, KREISEN = 3;

    private static final int DUNKEL = 0xFF8F4A35, LICHT = 0xFFEB9B78, SCHIRM = 0xFF120F0E, LAMPE = 0xFFFFD36B, HELL = 0xFFF3E7D9;

    private final Paint p = new Paint();
    private final boolean bewegt = ValueAnimator.areAnimatorsEnabled();
    private int laune = NORMAL, zubehoer = OHNE, haltung;
    private boolean nurAugen, wartet;
    private long t, letztes, seitLaune = SystemClock.uptimeMillis();
    private float schritt, dx, dy, neigung, weite, blick;
    /** Hände als Abstand von der Schulter; gleiten zur nächsten Haltung. */
    private final float[] hand = {-10, 30, 10, 30};
    private Canvas c;
    private final Runnable takt = new Runnable() {
        @Override
        public void run() {
            invalidate();
            postDelayed(this, nurAugen || !bewegt ? 200 : 33);
        }
    };

    GesichtView(Context c) {
        super(c);
    }

    void laune(int l) {
        if (l != laune) {
            laune = l;
            seitLaune = SystemClock.uptimeMillis();
            invalidate();
        }
    }

    void zubehoer(int z, int haltung) {
        zubehoer = z;
        this.haltung = haltung;
    }

    /** Ruhemodus: nur schwach leuchtende Augen, das schont den Bildschirm. */
    void nurAugen(boolean an) {
        if (an != nurAugen) {
            nurAugen = an;
            invalidate();
        }
    }

    void wartet(boolean an) {
        wartet = an;
    }

    @Override
    protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        removeCallbacks(takt);
        if (v == VISIBLE) post(takt);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(takt);
        super.onDetachedFromWindow();
    }

    private void r(int farbe, float x, float y, float b, float h) {
        p.setColor(farbe);
        if (Math.abs(neigung) < 0.5f) {
            rechteck(x, y, b, h);
            return;
        }
        // Zur Seite lehnen: Zeilen treppenweise verschieben, so bleibt es ein Pixelbild
        for (float z = y; z < y + h; ) {
            float ende = Math.min(y + h, (float) (Math.floor(z / 8) + 1) * 8);
            rechteck(x + Math.round(neigung * (136 - (float) Math.floor(z / 8) * 8) / 136), z, b, ende - z);
            z = ende;
        }
    }

    private void rechteck(float x, float y, float b, float h) {
        c.drawRect(Math.round(dx + x * schritt), Math.round(dy + y * schritt), Math.round(dx + (x + b) * schritt), Math.round(dy + (y + h) * schritt), p);
    }

    /** Beide Augen: gleiche Form links (x = 62) und rechts (x = 114). */
    private void auge(int farbe, float x, float y, float b, float h) {
        r(farbe, 62 + x + blick, y, b, h);
        r(farbe, 114 + x + blick, y, b, h);
    }

    private static float sin(double x) {
        return (float) Math.sin(x);
    }

    private static float zu(float ist, float soll, float dt, float tempo) {
        return ist + (soll - ist) * (1 - (float) Math.exp(-dt / tempo));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        c = canvas;
        t = SystemClock.uptimeMillis();
        float dt = letztes == 0 ? 1000 : Math.min(1000, t - letztes);
        letztes = t;
        long l = t - seitLaune;
        boolean still = nurAugen || !bewegt;

        // Mit Armen oder Buch braucht Echo mehr Platz: sanft herauszoomen
        weite = zu(weite, zubehoer == STRECKEN && !nurAugen ? 1 : 0, dt, 160);
        neigung = zu(neigung, still || zubehoer != STRECKEN ? 0 : haltung == LINKS ? -30 : haltung == RECHTS ? 30 : 0, dt, 260);
        blick = zu(blick, blickZiel(), dt, zubehoer == BUCH ? 60 : 90);

        float breite = 200 + 70 * weite, hoehe = 160 + 55 * weite;
        float s = Math.min(getWidth() / breite, getHeight() / hoehe);
        schritt = Math.max(0.5f, weite > 0.01f && weite < 0.99f ? s : (float) Math.floor(s * 2) / 2);
        float x = 0, y = 0;
        if (!still) {
            y = sin(t / (laune == SCHLAEFT ? 1400.0 : 800.0)) * 2;
            if (l < 420 && laune != SCHLAEFT && laune != FOKUS) y -= sin(Math.PI * l / 420) * 14; // kleiner Hüpfer beim Wechsel
            else if (laune == FROH && zubehoer == OHNE) y -= Math.abs(sin(t / 230.0)) * 7;
            if ((laune == GENERVT || laune == STRENG) && l < 700) x = sin(l / 28.0) * 5 * (1 - l / 700f);
            else if (laune == STRENG) x = sin(t / 45.0) * 0.8f;
            if (zubehoer == TAUCHEN) {
                x = sin(t / 620.0) * 9;
                y += sin(t / 480.0) * 6;
            }
        }
        dx = Math.round((getWidth() - 200 * schritt) / 2 + x * schritt);
        dy = Math.round((getHeight() - 153 * schritt) / 2 + (y + 24 * weite) * schritt);

        if (!nurAugen) {
            if (weite > 0.5f) arme(dt);
            koerper(still);
        }
        augen(l);
        if (nurAugen) return;
        if (zubehoer == TAUCHEN) taucherbrille();
        if (zubehoer == BUCH) {
            lesebrille();
            buch();
        }
        if (still) return;
        if (laune == SCHLAEFT) zzz();
        if (laune == STRENG) dampf();
    }

    private float blickZiel() {
        if (zubehoer == BUCH) return (t / 180 % 9 - 4) * 2.2f; // Zeile für Zeile
        if (!bewegt) return 0;
        if (laune == FOKUS) return Math.round(sin(t / 900.0) * 6);
        if (laune == STRENG && t % 5000 > 3600) return -9; // vorwurfsvoller Seitenblick
        if (laune == NORMAL && !nurAugen) {
            long n = t / 2300 * 7919 % 11;
            return n == 3 || n == 8 ? -11 : n == 5 || n == 10 ? 11 : 0;
        }
        return 0;
    }

    private void augen(long l) {
        int hell = nurAugen ? 0xFF8C6A55 : HELL;
        boolean zu = (laune == NORMAL || laune == STAUNT || laune == STRENG || laune == FOKUS) && (t % 4300 < 150 || t % 12900 > 12750);
        if (zu) {
            auge(hell, 0, 78, 24, 6);
            return;
        }
        if (zubehoer == BUCH) {
            auge(hell, 2, 76, 20, 18);
            return;
        }
        switch (laune) {
            case FROH:
                auge(hell, 0, 76, 6, 14);
                auge(hell, 6, 68, 12, 8);
                auge(hell, 18, 76, 6, 14);
                r(hell, 94, 98, 12, 6);
                r(hell, 88, 94, 6, 4);
                r(hell, 106, 94, 6, 4);
                break;
            case GENERVT:
                auge(hell, 10, 74, 24, 20);
                auge(hell, -2, 66, 36, 5);
                break;
            case STRENG:
                int rot = nurAugen ? 0xFF8C4034 : 0xFFFF6A4D;
                auge(rot, 0, 76, 24, 18);
                // schräge Brauen, zur Mitte hin tiefer
                for (int i = 0; i < 4; i++) {
                    r(rot, 58 + i * 8 + blick, 58 + i * 4, 8, 6);
                    r(rot, 134 - i * 8 + blick, 58 + i * 4, 8, 6);
                }
                r(rot, 88, 106, 24, 5);
                break;
            case FOKUS:
                auge(hell, 0, 76, 24, 18);
                auge(hell, -3, 68, 30, 5);
                break;
            case STAUNT:
                auge(hell, -3, 56, 30, 42);
                r(hell, 94, 102, 12, 10);
                break;
            case SCHLAEFT:
                auge(hell, 0, 82, 6, 6);
                auge(hell, 6, 88, 12, 6);
                auge(hell, 18, 82, 6, 6);
                break;
            default:
                auge(hell, 0, 62, 24, 34);
        }
    }

    private void koerper(boolean still) {
        float w = still ? 0 : sin(t / 600.0) * 2.5f;
        if (laune == STRENG && !still) w = sin(t / 70.0) * 3;
        r(DUNKEL, 97 + w / 2, 10, 6, 16);
        boolean an = !wartet || t / 800 % 2 == 0;
        r(laune == STRENG ? 0xFFFF6A4D : an ? LAMPE : 0xFF5A4726, 92 + w, 2, 16, 10);
        r(DUNKEL, 14, 62, 14, 38);
        r(DUNKEL, 172, 62, 14, 38);
        r(Ui.ORANGE, 34, 26, 132, 110);
        r(Ui.ORANGE, 28, 32, 144, 98);
        r(Ui.ORANGE, 22, 38, 156, 86);
        r(LICHT, 34, 26, 132, 6);
        r(LICHT, 28, 32, 6, 6);
        r(SCHIRM, 42, 42, 116, 78);
        r(SCHIRM, 36, 48, 128, 66);
    }

    /** Arme aus Klötzchen: Schulter am Ohr, Hand je nach Haltung. */
    private void arme(float dt) {
        float k = t / 420f, puls = bewegt ? sin(t / 520.0) * 5 : 0;
        float[] soll;
        switch (haltung) {
            case LINKS:
                soll = new float[] {-14, 42, -60, -88 + puls};
                break;
            case RECHTS:
                soll = new float[] {60, -88 + puls, 14, 42};
                break;
            case KREISEN:
                soll = new float[] {-20 + sin(k) * 16, sin(k + Math.PI / 2) * 24, 20 - sin(k) * 16, sin(k + Math.PI / 2) * 24};
                break;
            default:
                soll = new float[] {2, -92 + puls, -2, -92 + puls};
        }
        for (int i = 0; i < 4; i++) hand[i] = zu(hand[i], soll[i], dt, 220);
        arm(16, hand[0], hand[1], -26);
        arm(184, hand[2], hand[3], 26);
    }

    private void arm(float x, float hx, float hy, float ellbogen) {
        for (int i = 0; i <= 8; i++) {
            float a = i / 8f, bogen = sin(a * Math.PI) * ellbogen;
            float g = i == 8 ? 20 : 14;
            r(i == 8 ? LICHT : DUNKEL, Math.round((x + hx * a + bogen - g / 2) / 4) * 4, Math.round((80 + hy * a - g / 2) / 4) * 4, g, g);
        }
    }

    private void taucherbrille() {
        int rand = 0xFF2E7FB8, glas = 0x557FD4FF;
        r(rand, 36, 74, 16, 10);
        r(rand, 148, 74, 16, 10);
        r(glas, 56, 56, 88, 46);
        r(rand, 52, 52, 96, 6);
        r(rand, 52, 100, 96, 6);
        r(rand, 48, 56, 6, 46);
        r(rand, 146, 56, 6, 46);
        r(0xCCFFFFFF, 60, 62, 12, 4);
        r(0xCCFFFFFF, 60, 66, 4, 8);
        // Schnorchel
        r(LAMPE, 184, 18, 10, 84);
        r(0xFFFF7B6B, 184, 10, 10, 14);
        r(LAMPE, 166, 102, 28, 10);
    }

    private void lesebrille() {
        for (int i = 0; i < 2; i++) {
            float x = i == 0 ? 52 : 106;
            r(LAMPE, x, 64, 42, 4);
            r(LAMPE, x, 100, 42, 4);
            r(LAMPE, x - 4, 68, 4, 32);
            r(LAMPE, x + 42, 68, 4, 32);
        }
        r(LAMPE, 98, 78, 4, 4);
    }

    private void buch() {
        int deckel = 0xFF3F6F9E, papier = 0xFFF3E7D9, zeile = 0xFFB5A398;
        r(deckel, 38, 116, 124, 38);
        r(papier, 44, 112, 54, 36);
        r(papier, 102, 112, 54, 36);
        for (int i = 0; i < 4; i++) {
            r(zeile, 50, 118 + i * 7, i == 3 ? 24 : 42, 3);
            r(zeile, 108, 118 + i * 7, i == 2 ? 30 : 42, 3);
        }
        r(DUNKEL, 98, 112, 4, 42);
        long u = t % 5200;
        if (bewegt && u < 700) { // umblättern: das Blatt wandert von rechts nach links
            float a = (float) Math.cos(Math.PI * u / 700), b = Math.abs(a) * 54;
            r(0xFFFFFFFF, a > 0 ? 102 : 98 - b, 112 - sin(Math.PI * u / 700) * 14, Math.max(3, b), 36);
        }
        r(LICHT, 28, 126, 14, 18);
        r(LICHT, 158, 126, 14, 18);
    }

    private void zzz() {
        for (int i = 0; i < 3; i++) {
            float a = (t / 3600f + i / 3f) % 1, g = 2 + a * 2.5f, x = 160 + a * 26 + sin(a * 9) * 4, y = 34 - a * 44;
            int f = (int) (200 * (1 - a)) << 24 | 0xB5A398;
            r(f, x, y, g * 5, g);
            r(f, x + g * 3, y + g, g, g);
            r(f, x + g * 2, y + g * 2, g, g);
            r(f, x + g, y + g * 3, g, g);
            r(f, x, y + g * 4, g * 5, g);
        }
    }

    /** Dampf aus beiden Ohren. */
    private void dampf() {
        for (int i = 0; i < 6; i++) {
            float a = (t / 900f + i / 3f) % 1, g = 8 + a * 8;
            int f = (int) (170 * (1 - a)) << 24 | 0xE8DDD2, seite = i < 3 ? -1 : 1;
            r(f, (i < 3 ? 12 : 188) + seite * a * 10 - g / 2, 58 - a * 52 - g / 2, g, g);
        }
    }
}
