package de.echowp.begleiter;

/**
 * Wie lange das Haupthandy in der Hand ist: nur Bildschirm an und entsperrt, nie welche App.
 * Reine Logik; die Zeit kommt immer von außen.
 */
final class Handyzeit {
    /** Kürzere Pausen unterbrechen nicht: weglegen und gleich wieder greifen zählt als am Stück. */
    static final long PAUSE = 3 * 60000;

    private long seit, ende, stueck, tag, summe;

    static Handyzeit laden(String s) {
        Handyzeit h = new Handyzeit();
        String[] t = s.split(";");
        if (t.length != 2) return h;
        try {
            long tag = Long.parseLong(t[0]), summe = Long.parseLong(t[1]);
            h.tag = tag;
            h.summe = summe;
        } catch (NumberFormatException e) {
            // beschädigt: von vorn
        }
        return h;
    }

    String sichern(long jetzt) {
        buchen(jetzt);
        return tag + ";" + summe;
    }

    void an(long jetzt) {
        if (seit != 0) return;
        if (jetzt - ende > PAUSE || jetzt < ende) stueck = 0;
        buchen(jetzt);
        seit = jetzt;
    }

    void aus(long jetzt) {
        if (seit == 0) return;
        buchen(jetzt);
        seit = 0;
        ende = jetzt;
    }

    /** Minuten ohne echte Pause, 0 bei weggelegtem Handy. */
    int amStueck(long jetzt) {
        buchen(jetzt);
        return seit == 0 ? 0 : (int) (stueck / 60000);
    }

    /** Minuten am heutigen Tag. */
    int heute(long jetzt) {
        buchen(jetzt);
        return (int) (summe / 60000);
    }

    private void buchen(long jetzt) {
        long t = Gewohnheit.tag(jetzt);
        if (t != tag) {
            tag = t;
            summe = 0;
        }
        if (seit == 0) return;
        long d = Math.max(0, jetzt - seit); // die Uhr kann auch zurückgestellt werden
        stueck += d;
        summe += Math.min(d, Gewohnheit.seitBeginn(jetzt));
        seit = jetzt;
    }

    static String dauer(int minuten) {
        return minuten < 60 ? minuten + " Min." : minuten / 60 + " Std." + (minuten % 60 == 0 ? "" : " " + minuten % 60 + " Min.");
    }
}
