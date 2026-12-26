package de.echowp.begleiter;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.View;

/** Eine Zeile unter „Ziele“: Symbol, Name, Fortschritt in Klötzchen und die Serie. */
final class ZielView extends View {
    /** 12 × 12 Punkte je Symbol. */
    private static final String[][] SYMBOL = {{
        "............", ".cccccccccc.", ".c........c.", ".c........c.", ".cbbbbbbbbc.", ".cbbwbbbbbc.",
        "..cbbbbbbc..", "..cbbwbbbc..", "..cbbbbbbc..", "..cbbbbbbc..", "..cccccccc..", "............"}, {
        "o..........o", "oo...oo...oo", ".o..oooo..o.", ".oo.oooo.oo.", "..oo.oo.oo..", "...oooooo...",
        "....oooo....", "....oooo....", "....oooo....", "...oo..oo...", "...o....o...", "..oo....oo.."}, {
        "............", ".cccc..cccc.", ".cccccccccc.", ".cmmccccmmc.", ".cccccccccc.", ".cmmccccmmc.",
        ".cccccccccc.", ".cmmccccmmc.", ".cccccccccc.", "ddcccddcccdd", ".dddddddddd.", "............"}};
    private static final String[] FLAMME = {"...o....", "...oo...", ".o.ooo..", ".ooooo..", ".oogoooo", "ooogggoo", "oogggggo", ".ogggoo."};

    private final Paint p = new Paint(), schrift = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface pixel;
    private final int art;
    private int menge, ziel = 1, serie;
    private boolean fertig;
    private String klein = "";

    ZielView(Context c, int art, Typeface pixel) {
        super(c);
        this.art = art;
        this.pixel = pixel;
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF1B1715);
        g.setStroke(d(2), 0xFF5A473D);
        setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), g, null));
        setFocusable(true);
    }

    void zeigen(int menge, int ziel, boolean fertig, int serie, String klein) {
        this.menge = menge;
        this.ziel = ziel;
        this.fertig = fertig;
        this.serie = serie;
        this.klein = klein;
        setContentDescription(Gewohnheit.NAMEN[art] + ", " + klein + (serie > 0 ? ", Serie " + Gewohnheit.tage(serie) : ""));
        invalidate();
    }

    private int d(float v) {
        return Ui.dp(getContext(), v);
    }

    private static int farbe(char z) {
        switch (z) {
            case 'c': return Ui.CREME;
            case 'b': return 0xFF3F9FE0;
            case 'w': return 0xFFBDE8FF;
            case 'o': return Ui.ORANGE;
            case 'm': return 0xFFB5A398;
            case 'd': return 0xFF3F6F9E;
            case 'g': return 0xFFFFD36B;
            default: return Color.TRANSPARENT;
        }
    }

    private void bild(Canvas c, String[] b, int x, int y, int g) {
        for (int i = 0; i < b.length; i++) {
            for (int k = 0; k < b[i].length(); k++) {
                if (b[i].charAt(k) == '.') continue;
                p.setColor(farbe(b[i].charAt(k)));
                c.drawRect(x + k * g, y + i * g, x + (k + 1) * g, y + (i + 1) * g, p);
            }
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        int h = getHeight(), b = getWidth(), rand = d(14);
        int g = Math.max(2, Math.min(d(4), (h - d(20)) / 12));
        bild(c, SYMBOL[art], rand, (h - 12 * g) / 2, g);
        int x = rand + 12 * g + d(14), rechts = b - rand;

        if (serie > 0) {
            schrift.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); // die Vier der Pixelschrift ist kaum lesbar
            int f = Math.max(2, d(2.5f));
            String s = String.valueOf(serie);
            schrift.setTextSize(d(20));
            schrift.setColor(fertig ? 0xFFFFD36B : Ui.MATT);
            float w = schrift.measureText(s);
            c.drawText(s, b - rand - w, h / 2f + d(8), schrift);
            bild(c, FLAMME, (int) (b - rand - w - d(6) - 8 * f), h / 2 - 4 * f, f);
            rechts = (int) (b - rand - w - d(18) - 8 * f);
        }
        float zeile = Math.min(d(26), h / 3.4f), oben = h / 2f - zeile * 0.75f;
        schrift.setTypeface(pixel);
        schrift.setTextSize(d(18));
        schrift.setColor(fertig ? Ui.GRUEN : Ui.CREME);
        c.drawText(Gewohnheit.NAMEN[art], x, oben + d(5), schrift);
        int n = Math.max(1, ziel), luecke = d(3);
        float w = Math.min(d(36), (rechts - x + luecke) / (float) n);
        for (int i = 0; i < n; i++) {
            p.setColor(i < menge ? (fertig ? Ui.GRUEN : art == Gewohnheit.WASSER ? 0xFF3F9FE0 : Ui.ORANGE) : 0xFF3A302B);
            c.drawRect(x + i * w, h / 2f - d(3), x + (i + 1) * w - luecke, h / 2f + d(6), p);
        }
        schrift.setTypeface(Typeface.DEFAULT);
        schrift.setTextSize(d(14));
        schrift.setColor(Ui.MATT);
        c.drawText(klein, x, h / 2f + zeile * 0.95f + d(3), schrift);
    }
}
