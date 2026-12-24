package de.echowp.begleiter;

import android.content.Context;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Kurzes Laufzeit-Protokoll: Wann lief der Dienst, wann war er weg? Nie Namen oder Texte aus Nachrichten. */
final class Protokoll {
    private static final int ZEILEN = 60;

    private Protokoll() { }

    static synchronized void schreiben(Context c, String was) {
        Einstellungen e = new Einstellungen(c);
        String[] alt = e.protokoll().split("\n");
        StringBuilder b = new StringBuilder(zeit(System.currentTimeMillis())).append("  ").append(was);
        for (int i = 0; i < alt.length && i < ZEILEN - 1; i++) if (!alt[i].isEmpty()) b.append('\n').append(alt[i]);
        e.protokoll(b.toString());
    }

    static String zeit(long t) {
        return new SimpleDateFormat("dd.MM. HH:mm", Locale.GERMANY).format(new Date(t));
    }
}
