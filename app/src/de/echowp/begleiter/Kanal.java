package de.echowp.begleiter;

import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.BufferedOutputStream;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Verschlüsselte Verbindung zwischen den beiden Handys (AES-256-GCM).
 * Beide Seiten schicken 16 Zufallsbytes; daraus und aus dem gekoppelten Schlüssel entstehen je
 * Verbindung zwei neue Schlüssel (eine je Richtung). Der Zähler als Nonce verhindert Wiederholungen.
 */
final class Kanal implements Closeable {
    static final int PORT = 47110;
    static final int MAX = 256 * 1024;
    private static final byte[] KENNUNG = {'E', 'B', 'G', '1'};

    /** Die Gegenstelle kennt den Kopplungscode nicht. */
    static final class FalscherCode extends IOException {
        FalscherCode() { super("Kopplungscode passt nicht"); }
    }

    private final Socket socket;
    private final DataInputStream ein;
    private final DataOutputStream aus;
    private SecretKeySpec sendeSchluessel, leseSchluessel;
    private long gesendet, gelesen;

    private Kanal(Socket s) throws IOException {
        socket = s;
        s.setTcpNoDelay(true);
        ein = new DataInputStream(s.getInputStream());
        aus = new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
    }

    /** Seite des Haupthandys. */
    static Kanal verbinden(Socket s, byte[] schluessel) throws IOException {
        Kanal k = new Kanal(s);
        s.setSoTimeout(10000);
        k.handschlag(schluessel, true);
        k.senden(typ("hallo"));
        JSONObject a;
        try {
            a = k.lesen();
        } catch (java.net.SocketTimeoutException e) {
            throw e;
        } catch (IOException e) {
            throw new FalscherCode();
        }
        if (!"hallo".equals(a.optString("t"))) throw new FalscherCode();
        return k;
    }

    /** Seite der Echo-Anzeige. Antwortet erst, wenn die Gegenstelle den Code bewiesen hat. */
    static Kanal annehmen(Socket s, byte[] schluessel) throws IOException {
        Kanal k = new Kanal(s);
        s.setSoTimeout(10000);
        k.handschlag(schluessel, false);
        if (!"hallo".equals(k.lesen().optString("t"))) throw new FalscherCode();
        k.senden(typ("hallo"));
        return k;
    }

    static JSONObject typ(String t) {
        try {
            return new JSONObject().put("t", t);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private void handschlag(byte[] schluessel, boolean sender) throws IOException {
        byte[] meins = new byte[16], deins = new byte[16], kopf = new byte[4];
        new SecureRandom().nextBytes(meins);
        aus.write(KENNUNG);
        aus.write(meins);
        aus.flush();
        ein.readFully(kopf);
        if (!Arrays.equals(kopf, KENNUNG)) throw new IOException("Unbekannte Gegenstelle");
        ein.readFully(deins);
        byte[] a = sender ? meins : deins, b = sender ? deins : meins;
        SecretKeySpec hin = new SecretKeySpec(Schluessel.ableiten(schluessel, "hin", a, b), "AES");
        SecretKeySpec her = new SecretKeySpec(Schluessel.ableiten(schluessel, "her", a, b), "AES");
        sendeSchluessel = sender ? hin : her;
        leseSchluessel = sender ? her : hin;
    }

    private static Cipher chiffre(int modus, SecretKeySpec k, long zaehler) throws GeneralSecurityException {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        byte[] iv = ByteBuffer.allocate(12).putInt(0).putLong(zaehler).array();
        c.init(modus, k, new GCMParameterSpec(128, iv));
        return c;
    }

    synchronized void senden(JSONObject o) throws IOException {
        try {
            byte[] d = chiffre(Cipher.ENCRYPT_MODE, sendeSchluessel, gesendet++).doFinal(o.toString().getBytes("UTF-8"));
            aus.writeInt(d.length);
            aus.write(d);
            aus.flush();
        } catch (GeneralSecurityException e) {
            throw new IOException("Verschlüsseln fehlgeschlagen", e);
        }
    }

    /** Nur von einem Thread aus aufrufen. */
    JSONObject lesen() throws IOException {
        int n = ein.readInt();
        if (n < 16 || n > MAX) throw new IOException("Ungültige Länge");
        byte[] d = new byte[n];
        ein.readFully(d);
        try {
            return new JSONObject(new String(chiffre(Cipher.DECRYPT_MODE, leseSchluessel, gelesen++).doFinal(d), "UTF-8"));
        } catch (GeneralSecurityException e) {
            throw new FalscherCode();
        } catch (JSONException e) {
            throw new IOException("Unlesbare Nachricht");
        }
    }

    void wartezeit(int ms) throws IOException {
        socket.setSoTimeout(ms);
    }

    @Override
    public void close() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // schon zu
        }
    }
}
