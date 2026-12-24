package de.echowp.begleiter;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;

/** Findet die Echo-Anzeige im WLAN: Rundruf mit Kennung, die Anzeige antwortet direkt. */
final class Suche {
    static final int PORT = 47111;
    private static final String FRAGE = "EBG1?", ANTWORT = "EBG1!";

    private Suche() { }

    /** @param s offener Socket, der bei Bedarf schon an das WLAN gebunden ist */
    static InetAddress fragen(DatagramSocket s, InetAddress ziel, int port, String kennung, int ms) throws IOException {
        s.setBroadcast(true);
        byte[] f = (FRAGE + kennung).getBytes("US-ASCII");
        String soll = ANTWORT + kennung;
        long ende = System.nanoTime() + ms * 1000000L;
        for (int versuch = 0; versuch < 3; versuch++) {
            s.send(new DatagramPacket(f, f.length, ziel, port));
            long bis = Math.min(ende, System.nanoTime() + ms * 1000000L / 3);
            long rest;
            while ((rest = (bis - System.nanoTime()) / 1000000L) > 0) {
                s.setSoTimeout((int) rest);
                DatagramPacket p = new DatagramPacket(new byte[64], 64);
                try {
                    s.receive(p);
                } catch (SocketTimeoutException e) {
                    break;
                }
                if (soll.equals(new String(p.getData(), 0, p.getLength(), "US-ASCII"))) return p.getAddress();
            }
        }
        return null;
    }

    /** Beantwortet eine Anfrage; blockiert bis zum nächsten Paket. */
    static void antworten(DatagramSocket s, String kennung) throws IOException {
        DatagramPacket p = new DatagramPacket(new byte[64], 64);
        s.receive(p);
        if (!(FRAGE + kennung).equals(new String(p.getData(), 0, p.getLength(), "US-ASCII"))) return;
        byte[] a = (ANTWORT + kennung).getBytes("US-ASCII");
        s.send(new DatagramPacket(a, a.length, p.getSocketAddress()));
    }
}
