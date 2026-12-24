package de.echowp.begleiter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Entscheidet, was zu Echo durchdarf. Ohne Android-Klassen, damit testbar. */
final class Filter {
    /** Regeln je App. PERSONEN ist die Vorgabe. */
    static final int PERSONEN = 0, ALLES = 1, NIE = 2;
    static final int MAX_NACHRICHTEN = 30, MAX_TEXT = 240, MAX_NAME = 60;

    /** Eine Benachrichtigung, wie sie aus Android kommt. */
    static final class Roh {
        String schluessel = "";
        String paket = "";
        String app = "";
        String titel = "";
        String text = "";
        String gruppe = "";
        long zeit;
        boolean zusammenfassung;
        boolean dauerhaft;
        boolean anruf;
        boolean system;
    }

    private Filter() { }

    static Nachricht.Stand anwenden(List<Roh> alle, Map<String, Integer> regeln, Collection<String> personen, boolean anrufe) {
        Nachricht.Stand s = new Nachricht.Stand();
        Set<String> gruppen = new HashSet<String>();
        for (Roh r : alle) if (!r.zusammenfassung && r.gruppe.length() > 0) gruppen.add(r.paket + "|" + r.gruppe);
        Set<String> gesehen = new HashSet<String>();
        for (Roh r : alle) {
            if (!istNachricht(r)) continue;
            if (r.zusammenfassung && gruppen.contains(r.paket + "|" + r.gruppe)) continue;
            Integer regel = regeln.get(r.paket);
            int g = regel == null ? PERSONEN : regel;
            if (r.anruf && !anrufe) continue;
            if (g == NIE && !r.anruf) continue;
            boolean person = passt(r.titel, personen);
            Nachricht n = new Nachricht();
            n.id = kennung(r);
            if (!gesehen.add(n.id)) continue;
            if (!person && g != ALLES && !r.anruf) {
                s.warten++;
                continue;
            }
            n.app = kurz(r.app, MAX_NAME);
            n.von = kurz(r.titel.length() > 0 ? r.titel : r.app, MAX_NAME);
            n.text = r.anruf ? "ruft an" : kurz(r.text, MAX_TEXT);
            n.zeit = r.zeit;
            n.wichtig = person || r.anruf;
            s.nachrichten.add(n);
        }
        Collections.sort(s.nachrichten, new Comparator<Nachricht>() {
            @Override
            public int compare(Nachricht a, Nachricht b) {
                return Long.compare(b.zeit, a.zeit);
            }
        });
        while (s.nachrichten.size() > MAX_NACHRICHTEN) {
            s.nachrichten.remove(s.nachrichten.size() - 1);
            s.warten++;
        }
        return s;
    }

    static boolean istNachricht(Roh r) {
        if (r.anruf) return true;
        return !r.dauerhaft && !r.system && (r.titel.length() > 0 || r.text.length() > 0);
    }

    /** Alle Wörter eines Eintrags müssen als ganze Wörter im Namen stehen: „Anna“ trifft nicht „Johanna“. */
    static boolean passt(String name, Collection<String> personen) {
        List<String> n = woerter(name);
        for (String p : personen) {
            List<String> w = woerter(p);
            if (!w.isEmpty() && n.containsAll(w)) return true;
        }
        return false;
    }

    private static List<String> woerter(String s) {
        List<String> l = new ArrayList<String>();
        for (String w : s.toLowerCase(Locale.GERMAN).split("[^\\p{L}\\p{M}\\p{N}]+")) if (w.length() > 0) l.add(w);
        return l;
    }

    /** Gleiche Benachrichtigung mit neuem Text zählt als neue Nachricht. Nur ein Prüfwert, kein Klartext. */
    private static String kennung(Roh r) {
        String inhalt = r.anruf ? "anruf" : r.titel + "\n" + r.text;
        try {
            byte[] h = java.security.MessageDigest.getInstance("SHA-256").digest((r.schluessel + "\n" + inhalt).getBytes("UTF-8"));
            return Schluessel.hex(h, 8);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static String kurz(String s, int max) {
        s = s.trim();
        if (s.length() <= max) return s;
        int ende = max - 1;
        if (Character.isHighSurrogate(s.charAt(ende - 1))) ende--;
        return s.substring(0, ende).trim() + "…";
    }
}
