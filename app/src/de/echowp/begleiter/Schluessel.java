package de.echowp.begleiter;

import java.security.SecureRandom;

import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** Kopplungscode und daraus abgeleitete Schlüssel. Ohne Android-Klassen, damit testbar. */
final class Schluessel {
    /** Ohne I, L, O, U und 0, 1: nichts zum Verwechseln beim Abtippen. */
    static final String ZEICHEN = "ABCDEFGHJKMNPQRSTVWXYZ23456789";
    static final int LAENGE = 12;
    private static final int RUNDEN = 150000;

    private Schluessel() { }

    static String neuerCode() {
        SecureRandom r = new SecureRandom();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < LAENGE; i++) b.append(ZEICHEN.charAt(r.nextInt(ZEICHEN.length())));
        return b.toString();
    }

    /** Eingabe säubern: Leerzeichen und Striche weg, Großbuchstaben. */
    static String saeubern(String eingabe) {
        StringBuilder b = new StringBuilder();
        for (char c : eingabe.toUpperCase(java.util.Locale.ROOT).toCharArray()) {
            if (ZEICHEN.indexOf(c) >= 0) b.append(c);
            else if (c != ' ' && c != '-' && c != '\n') return "";
        }
        return b.length() == LAENGE ? b.toString() : "";
    }

    static String lesbar(String code) {
        return code.substring(0, 4) + "-" + code.substring(4, 8) + "-" + code.substring(8);
    }

    /** Dauert absichtlich spürbar lange; nicht auf dem Oberflächen-Thread aufrufen. */
    static byte[] ausCode(String code) {
        try {
            PBEKeySpec s = new PBEKeySpec(code.toCharArray(), "EchoWP-Begleiter v1".getBytes("UTF-8"), RUNDEN, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(s).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static byte[] ableiten(byte[] schluessel, String zweck, byte[]... teile) {
        try {
            Mac m = Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(schluessel, "HmacSHA256"));
            m.update(zweck.getBytes("UTF-8"));
            for (byte[] t : teile) m.update(t);
            return m.doFinal();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Kennung für die Suche im WLAN. Verrät nichts über den Code. */
    static String kennung(byte[] schluessel) {
        return hex(ableiten(schluessel, "suche"), 8);
    }

    static String hex(byte[] b, int bytes) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < bytes; i++) s.append(String.format("%02x", b[i] & 0xff));
        return s.toString();
    }
}
