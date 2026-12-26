package de.echowp.begleiter;

import java.util.Calendar;

/** Eine tägliche Gewohnheit mit Serie. Reine Logik; der Tag kommt immer von außen. */
final class Gewohnheit {
    static final int WASSER = 0, DEHNEN = 1, LESEN = 2;
    static final String[] NAMEN = {"Wasser", "Dehnen", "Lesen"};
    /** Wählbare Tagesziele: Gläser, Minuten, Minuten. */
    static final int[][] AUSWAHL = {{4, 6, 8, 10, 12}, {1, 2, 5, 10}, {5, 10, 15, 20, 30}};
    static final int[] VORGABE = {8, 2, 15};
    private static final long NIE = -10;

    private long tag = NIE, letzter = NIE;
    private int menge, serie, beste;

    /** Laufende Nummer des Tages. Ein Tag geht bis 4 Uhr morgens, damit das Glas nach Mitternacht noch zählt. */
    static long tag(long jetzt) {
        return Math.floorDiv(verschoben(jetzt), 86400000L);
    }

    /** Millisekunden seit Beginn dieses Tages. */
    static long seitBeginn(long jetzt) {
        return Math.floorMod(verschoben(jetzt), 86400000L);
    }

    private static long verschoben(long jetzt) {
        Calendar k = Calendar.getInstance();
        k.setTimeInMillis(jetzt);
        return jetzt + k.get(Calendar.ZONE_OFFSET) + k.get(Calendar.DST_OFFSET) - 4 * 3600000L;
    }

    static Gewohnheit laden(String s) {
        Gewohnheit g = new Gewohnheit();
        String[] t = s.split(";");
        if (t.length != 5) return g;
        try {
            long tag = Long.parseLong(t[0]), letzter = Long.parseLong(t[1]);
            int menge = Integer.parseInt(t[2]), serie = Integer.parseInt(t[3]), beste = Integer.parseInt(t[4]);
            g.tag = tag;
            g.letzter = letzter;
            g.menge = menge;
            g.serie = serie;
            g.beste = beste;
        } catch (NumberFormatException e) {
            // beschädigt: von vorn
        }
        return g;
    }

    String sichern() {
        return tag + ";" + letzter + ";" + menge + ";" + serie + ";" + beste;
    }

    int menge(long heute) {
        return tag == heute ? menge : 0;
    }

    boolean fertig(long heute) {
        return letzter == heute;
    }

    /** Tage in Folge. Wer heute noch nicht fertig ist, behält die Serie von gestern bis zum Tagesende. */
    int serie(long heute) {
        return letzter == heute || letzter == heute - 1 ? serie : 0;
    }

    int beste() {
        return Math.max(beste, serie);
    }

    /** @return true, wenn das Tagesziel damit gerade erreicht ist. */
    boolean mehr(long heute, int ziel) {
        menge = menge(heute) + 1;
        tag = heute;
        if (menge < ziel || fertig(heute)) return false;
        beste = beste();
        serie = serie(heute) + 1;
        letzter = heute;
        return true;
    }

    /** Vertippt: eins zurück. Fällt der Tag damit unter das Ziel, zählt er nicht mehr zur Serie. */
    void weniger(long heute, int ziel) {
        if (menge(heute) == 0) return;
        menge--;
        if (menge < ziel && fertig(heute)) {
            serie--;
            letzter = serie > 0 ? heute - 1 : NIE;
        }
    }

    static String tage(int n) {
        return n == 1 ? "1 Tag" : n + " Tage";
    }
}
