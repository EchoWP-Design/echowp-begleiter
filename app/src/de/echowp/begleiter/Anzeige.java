package de.echowp.begleiter;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/** Was Echo gerade zeigt. Reine Logik ohne Android-Klassen; die Zeit kommt immer von außen. */
final class Anzeige {
    static final int RUHE = 0, NACHRICHT = 1, FOKUS = 2, NACHT = 3;

    private Nachricht.Stand stand = new Nachricht.Stand();
    private final Set<String> gelesen = new HashSet<String>();
    private final Set<String> bekannt = new HashSet<String>();
    private long fokusBis;
    private boolean nacht;
    private boolean fokusFertig;
    private int uebung = -1;
    private long uebungBis, uebungDauer;
    private int handyAm, handyHeute, gemahntBei;

    /** @return true, wenn eine neue Nachricht dabei ist, die jetzt gezeigt werden darf. */
    boolean neuerStand(Nachricht.Stand s, long jetzt) {
        boolean neu = false;
        Set<String> da = new HashSet<String>();
        stand = s;
        for (Nachricht n : s.nachrichten) {
            da.add(n.id);
            if (bekannt.add(n.id) && darf(n, jetzt)) neu = true;
        }
        behalte(bekannt, da);
        behalte(gelesen, da);
        return neu;
    }

    private static void behalte(Set<String> set, Set<String> da) {
        for (Iterator<String> i = set.iterator(); i.hasNext();) if (!da.contains(i.next())) i.remove();
    }

    private boolean darf(Nachricht n, long jetzt) {
        return !gelesen.contains(n.id) && (n.wichtig || !(nacht || fokus(jetzt) || uebung >= 0));
    }

    Nachricht aktuelle(long jetzt) {
        Nachricht erste = null;
        for (Nachricht n : stand.nachrichten) {
            if (!darf(n, jetzt)) continue;
            if (n.wichtig) return n;
            if (erste == null) erste = n;
        }
        return erste;
    }

    int offen(long jetzt) {
        int z = 0;
        for (Nachricht n : stand.nachrichten) if (darf(n, jetzt)) z++;
        return z;
    }

    /** Vom Haupthandy zurückgehalten plus alles, was wegen Fokus, Übung oder Nacht wartet. */
    int warten(long jetzt) {
        int z = stand.warten;
        for (Nachricht n : stand.nachrichten) if (!gelesen.contains(n.id) && !darf(n, jetzt)) z++;
        return z;
    }

    int zustand(long jetzt) {
        if (aktuelle(jetzt) != null) return NACHRICHT;
        if (fokus(jetzt)) return FOKUS;
        return nacht ? NACHT : RUHE;
    }

    void gelesen(String id) {
        gelesen.add(id);
    }

    boolean fokus(long jetzt) {
        return fokusBis > jetzt;
    }

    void fokusStarten(long jetzt, int minuten) {
        fokusBis = jetzt + minuten * 60000L;
        fokusFertig = false;
    }

    void fokusBeenden() {
        fokusBis = 0;
    }

    /** @return true genau einmal, wenn die Fokuszeit abgelaufen ist. */
    boolean fokusAbgelaufen(long jetzt) {
        if (fokusBis == 0 || fokusBis > jetzt || fokusFertig) return false;
        fokusFertig = true;
        fokusBis = 0;
        return true;
    }

    /** Laufende Übung (Dehnen oder Lesen), sonst -1. Solange kommt nur Wichtiges durch. */
    int uebung() {
        return uebung;
    }

    void uebungStarten(int art, long jetzt, int minuten) {
        uebung = art;
        uebungDauer = minuten * 60000L;
        uebungBis = jetzt + uebungDauer;
    }

    void uebungBeenden() {
        uebung = -1;
    }

    /** @return true genau einmal, wenn die Zeit der Übung um ist. Danach ist sie beendet. */
    boolean uebungAbgelaufen(long jetzt) {
        if (uebung < 0 || uebungBis > jetzt) return false;
        uebung = -1;
        return true;
    }

    /** Anteil der Übung, der schon geschafft ist, 0 bis 1. */
    float uebungAnteil(long jetzt) {
        return uebungDauer == 0 ? 0 : Math.max(0, Math.min(1, 1 - (uebungBis - jetzt) / (float) uebungDauer));
    }

    String uebungRest(long jetzt) {
        return rest(uebungBis, jetzt);
    }

    void handy(int amStueck, int heute) {
        handyAm = amStueck;
        handyHeute = heute;
        if (amStueck == 0) gemahntBei = 0;
    }

    int handyAm() {
        return handyAm;
    }

    int handyHeute() {
        return handyHeute;
    }

    /** Ist das Haupthandy zu lange in der Hand? Im Fokus reichen drei Minuten. grenze 0 = aus. */
    boolean streng(long jetzt, int grenze) {
        if (grenze == 0 || nacht) return false;
        return handyAm >= (fokus(jetzt) ? Math.min(3, grenze) : grenze);
    }

    /** @return true, wenn Echo jetzt etwas sagen soll: beim Erreichen der Grenze und danach alle fünf Minuten. */
    boolean mahnen(long jetzt, int grenze) {
        if (!streng(jetzt, grenze) || (gemahntBei > 0 && handyAm < gemahntBei + 5)) return false;
        gemahntBei = handyAm;
        return true;
    }

    String fokusRest(long jetzt) {
        return rest(fokusBis, jetzt);
    }

    private static String rest(long bis, long jetzt) {
        long s = Math.max(0, (bis - jetzt + 999) / 1000);
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
    }

    boolean nacht() {
        return nacht;
    }

    void nacht(boolean an) {
        nacht = an;
    }

    /** Liegt eine Uhrzeit (Minuten seit Mitternacht) im Zeitraum, auch über Mitternacht hinweg? */
    static boolean imZeitraum(int minute, int von, int bis) {
        if (von == bis) return false;
        return von < bis ? minute >= von && minute < bis : minute >= von || minute < bis;
    }

    /** Wandern gegen Einbrennen: Lage von -1 bis 1 je Achse, jede Minute etwas anders, kehrt erst nach Stunden wieder. */
    static float[] lage(long jetzt) {
        double m = jetzt / 60000L;
        return new float[] {(float) Math.sin(m * 0.61), (float) Math.sin(m * 0.37 + 1)};
    }
}
