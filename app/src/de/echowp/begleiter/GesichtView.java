package de.echowp.begleiter;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Echo, der orange Pixel-Roboter. Gleiche Figur wie im Web-Prototyp, gezeichnet auf 200 × 150 Rasterpunkten. */
final class GesichtView extends View {
    static final int NORMAL = 0, FROH = 1, GENERVT = 2, FOKUS = 3, STAUNT = 4, SCHLAEFT = 5;
    private final Paint p = new Paint();
    private int laune = NORMAL;
    private boolean nurAugen, zu, unten, lampe = true, wartet;
    private float schritt, dx, dy;
    private Canvas c;
    private long takte;
    private final Runnable takt = new Runnable() {
        @Override
        public void run() {
            takte++;
            // Alle 0,2 s: Blinzeln etwa alle 4 s, sanftes Wippen jede Sekunde
            boolean z = takte % 21 == 0 && (laune == NORMAL || laune == STAUNT);
            boolean u = !nurAugen && takte / 5 % 2 == 1;
            boolean l = !wartet || takte / 4 % 2 == 0;
            if (z != zu || u != unten || l != lampe) {
                zu = z;
                unten = u;
                lampe = l;
                invalidate();
            }
            postDelayed(this, 200);
        }
    };

    GesichtView(Context c) {
        super(c);
    }

    void laune(int l) {
        if (l != laune) {
            laune = l;
            zu = false;
            invalidate();
        }
    }

    /** Ruhemodus: nur schwach leuchtende Augen, das schont den Bildschirm. */
    void nurAugen(boolean an) {
        if (an != nurAugen) {
            nurAugen = an;
            unten = false;
            invalidate();
        }
    }

    void wartet(boolean an) {
        wartet = an;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        postDelayed(takt, 200);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(takt);
        super.onDetachedFromWindow();
    }

    private void r(int farbe, float x, float y, float b, float h) {
        p.setColor(farbe);
        c.drawRect(dx + x * schritt, dy + y * schritt, dx + (x + b) * schritt, dy + (y + h) * schritt, p);
    }

    /** Beide Augen: gleiche Form links (x = 62) und rechts (x = 114). */
    private void auge(int farbe, float x, float y, float b, float h) {
        r(farbe, 62 + x, y, b, h);
        r(farbe, 114 + x, y, b, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        c = canvas;
        // Ganze Vielfache von halben Rasterpunkten halten die Kanten scharf
        schritt = Math.max(0.5f, (float) Math.floor(Math.min(getWidth() / 200f, getHeight() / 156f) * 2) / 2);
        dx = Math.round((getWidth() - 200 * schritt) / 2);
        dy = Math.round((getHeight() - 153 * schritt) / 2) + (unten ? 3 * schritt : 0);
        int hell = nurAugen ? 0xFF8C6A55 : 0xFFF3E7D9;
        if (!nurAugen) koerper();
        switch (zu ? -1 : laune) {
            case -1:
                auge(hell, 0, 78, 24, 6);
                break;
            case FROH:
                auge(hell, 0, 76, 6, 14);
                auge(hell, 6, 68, 12, 8);
                auge(hell, 18, 76, 6, 14);
                r(hell, 94, 98, 12, 6);
                break;
            case GENERVT:
                auge(hell, 10, 74, 24, 20);
                auge(hell, -2, 66, 36, 5);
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

    private void koerper() {
        int dunkel = 0xFF8F4A35, orange = Ui.ORANGE, licht = 0xFFEB9B78, schirm = 0xFF120F0E;
        r(dunkel, 97, 10, 6, 16);
        r(lampe ? 0xFFFFD36B : 0xFF5A4726, 92, 2, 16, 10);
        r(dunkel, 14, 62, 14, 38);
        r(dunkel, 172, 62, 14, 38);
        r(orange, 34, 26, 132, 110);
        r(orange, 28, 32, 144, 98);
        r(orange, 22, 38, 156, 86);
        r(licht, 34, 26, 132, 6);
        r(licht, 28, 32, 6, 6);
        r(schirm, 42, 42, 116, 78);
        r(schirm, 36, 48, 128, 66);
    }
}
