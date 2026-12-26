package de.echowp.begleiter;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Dauerhafte Einstellungen. Hier landen nie Inhalte von Nachrichten. */
final class Einstellungen {
    static final int KEINE = 0, HAUPTHANDY = 1, ANZEIGE = 2;
    private final SharedPreferences p;

    Einstellungen(Context c) {
        p = c.getApplicationContext().getSharedPreferences("echo", Context.MODE_PRIVATE);
    }

    int rolle() { return p.getInt("rolle", KEINE); }

    void rolle(int r) { p.edit().putInt("rolle", r).apply(); }

    String code() { return p.getString("code", ""); }

    /** Schlüssel zum Code; wird einmal berechnet und dann gemerkt. */
    byte[] schluessel() {
        String s = p.getString("schluessel", "");
        return s.isEmpty() ? null : Base64.decode(s, Base64.NO_WRAP);
    }

    void kopplung(String code, byte[] schluessel) {
        p.edit().putString("code", code).putString("schluessel", Base64.encodeToString(schluessel, Base64.NO_WRAP))
                .putBoolean("gekoppelt", false).apply();
    }

    boolean gekoppelt() { return p.getBoolean("gekoppelt", false); }

    void gekoppelt(boolean ja) { p.edit().putBoolean("gekoppelt", ja).apply(); }

    /** Von Hand eingetragene Adresse, sonst leer. */
    String adresse() { return p.getString("adresse", ""); }

    void adresse(String a) { p.edit().putString("adresse", a).apply(); }

    String letzteAdresse() { return p.getString("letzte", ""); }

    void letzteAdresse(String a) { p.edit().putString("letzte", a).apply(); }

    boolean anrufe() { return p.getBoolean("anrufe", true); }

    void anrufe(boolean an) { p.edit().putBoolean("anrufe", an).apply(); }

    Set<String> personen() { return new TreeSet<String>(p.getStringSet("personen", new TreeSet<String>())); }

    void personen(Set<String> s) { p.edit().putStringSet("personen", new TreeSet<String>(s)).apply(); }

    /** Apps, die schon einmal eine Nachricht hatten, mit ihrer Regel. */
    synchronized Map<String, Integer> regeln() {
        Map<String, Integer> m = new HashMap<String, Integer>();
        for (Map.Entry<String, ?> e : p.getAll().entrySet()) {
            if (e.getKey().startsWith("app:") && e.getValue() instanceof Integer) m.put(e.getKey().substring(4), (Integer) e.getValue());
        }
        return m;
    }

    void regel(String paket, int r) { p.edit().putInt("app:" + paket, r).apply(); }

    boolean nachtAutomatik() { return p.getBoolean("nachtAuto", true); }

    void nachtAutomatik(boolean an) { p.edit().putBoolean("nachtAuto", an).apply(); }

    /** Minuten seit Mitternacht. */
    int nachtVon() { return p.getInt("nachtVon", 22 * 60); }

    int nachtBis() { return p.getInt("nachtBis", 6 * 60); }

    void nachtZeit(boolean von, int minute) { p.edit().putInt(von ? "nachtVon" : "nachtBis", minute).apply(); }

    Gewohnheit gewohnheit(int i) { return Gewohnheit.laden(p.getString("gewohnheit" + i, "")); }

    void gewohnheit(int i, Gewohnheit g) { p.edit().putString("gewohnheit" + i, g.sichern()).apply(); }

    int ziel(int i) { return p.getInt("ziel" + i, Gewohnheit.VORGABE[i]); }

    void ziel(int i, int wert) { p.edit().putInt("ziel" + i, wert).apply(); }

    /** Strenger Blick ab so vielen Minuten Handyzeit am Stück, 0 = aus. */
    int streng() { return p.getInt("streng", 20); }

    void streng(int minuten) { p.edit().putInt("streng", minuten).apply(); }

    String handyzeit() { return p.getString("handyzeit", ""); }

    void handyzeit(String s) { p.edit().putString("handyzeit", s).apply(); }

    String protokoll() { return p.getString("protokoll", ""); }

    void protokoll(String s) { p.edit().putString("protokoll", s).apply(); }

    long puls() { return p.getLong("puls", 0); }

    void puls(long t) { p.edit().putLong("puls", t).apply(); }
}
