package de.echowp.begleiter;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Findet die Echo-Anzeige im WLAN: Rundruf mit Kennung, die Anzeige antwortet direkt. */
final class Suche {
    static final int PORT = 47111;
    private static final String FRAGE = "EBG1?", ANTWORT = "EBG1!", FREMD = "EBG1-";

    /** Liefert einen Socket, der bei Bedarf schon an das WLAN gebunden ist. */
    interface Quelle {
        Socket neu() throws IOException;
    }

    private Suche() { }

    /**
     * @param s offener Socket, der bei Bedarf schon an das WLAN gebunden ist
     * @return Adresse der Anzeige oder null, wenn keine antwortet
     * @throws Kanal.FalscherCode es gibt eine Anzeige, aber mit anderem Code
     */
    static InetAddress fragen(DatagramSocket s, InetAddress ziel, int port, String kennung, int ms) throws IOException {
        s.setBroadcast(true);
        byte[] f = (FRAGE + kennung).getBytes("US-ASCII");
        String soll = ANTWORT + kennung;
        boolean fremd = false;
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
                String a = new String(p.getData(), 0, p.getLength(), "US-ASCII");
                if (soll.equals(a)) return p.getAddress();
                if (FREMD.equals(a)) fremd = true;
            }
        }
        if (fremd) throw new Kanal.FalscherCode();
        return null;
    }

    /** Alle anderen Adressen im selben /24-Netz. */
    static List<InetAddress> nachbarn(InetAddress eigene) throws IOException {
        List<InetAddress> l = new ArrayList<InetAddress>();
        byte[] b = eigene.getAddress();
        if (b.length != 4 || !eigene.isSiteLocalAddress()) return l;
        for (int i = 1; i < 255; i++) {
            if (i == (b[3] & 0xff)) continue;
            l.add(InetAddress.getByAddress(new byte[] {b[0], b[1], b[2], (byte) i}));
        }
        return l;
    }

    /** Ersatz, wenn das WLAN Rundrufe verschluckt: Welche dieser Adressen nimmt auf dem Port Verbindungen an? */
    static List<InetAddress> anklopfen(List<InetAddress> ziele, final int port, final Quelle quelle, final int ms) throws InterruptedException {
        final List<InetAddress> da = Collections.synchronizedList(new ArrayList<InetAddress>());
        ExecutorService pool = Executors.newFixedThreadPool(32);
        for (final InetAddress z : ziele) {
            pool.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        Socket s = quelle.neu();
                        try {
                            s.connect(new InetSocketAddress(z, port), ms);
                            da.add(z);
                        } finally {
                            s.close();
                        }
                    } catch (IOException e) {
                        // niemand da
                    }
                }
            });
        }
        pool.shutdown();
        pool.awaitTermination(30, TimeUnit.SECONDS);
        return new ArrayList<InetAddress>(da);
    }

    /** Beantwortet eine Anfrage; blockiert bis zum nächsten Paket. */
    static void antworten(DatagramSocket s, String kennung) throws IOException {
        DatagramPacket p = new DatagramPacket(new byte[64], 64);
        s.receive(p);
        String f = new String(p.getData(), 0, p.getLength(), "US-ASCII");
        if (!f.startsWith(FRAGE)) return;
        byte[] a = (f.equals(FRAGE + kennung) ? ANTWORT + kennung : FREMD).getBytes("US-ASCII");
        s.send(new DatagramPacket(a, a.length, p.getSocketAddress()));
    }
}
