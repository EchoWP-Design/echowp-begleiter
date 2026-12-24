package de.echowp.begleiter;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Collections;
import java.util.concurrent.Semaphore;

import org.json.JSONObject;

/** Echo-Anzeige: wartet im WLAN auf das gekoppelte Haupthandy. Läuft nur, solange Echo sichtbar ist. */
final class Empfaenger {
    interface Horcher {
        void stand(Nachricht.Stand s);

        void verbindung(boolean da);
    }

    private final Horcher horcher;
    private final byte[] schluessel;
    private final Handler haupt = new Handler(Looper.getMainLooper());
    private final Semaphore plaetze = new Semaphore(4);
    private final WifiManager.MulticastLock rundruf;
    private final WifiManager.WifiLock wlan;
    private volatile boolean zu;
    private ServerSocket server;
    private DatagramSocket suche;
    private Kanal aktiv;

    Empfaenger(Context c, byte[] schluessel, Horcher h) {
        horcher = h;
        this.schluessel = schluessel;
        WifiManager w = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        rundruf = w.createMulticastLock("echo:suche");
        wlan = w.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "echo:anzeige");
        rundruf.acquire();
        wlan.acquire();
        faden("echo-server", new Runnable() {
            @Override
            public void run() {
                server();
            }
        });
        faden("echo-suche", new Runnable() {
            @Override
            public void run() {
                suche();
            }
        });
    }

    private static void faden(String name, Runnable r) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        t.start();
    }

    private void server() {
        while (!zu) {
            ServerSocket s = null;
            try {
                s = new ServerSocket();
                s.setReuseAddress(true);
                synchronized (this) {
                    if (zu) return;
                    server = s;
                }
                s.bind(new InetSocketAddress(Kanal.PORT));
                while (!zu) {
                    final Socket k = s.accept();
                    if (!plaetze.tryAcquire()) {
                        k.close();
                        continue;
                    }
                    faden("echo-gast", new Runnable() {
                        @Override
                        public void run() {
                            try {
                                bedienen(k);
                            } finally {
                                plaetze.release();
                            }
                        }
                    });
                }
            } catch (IOException e) {
                pause();
            } finally {
                schliessen(s);
            }
        }
    }

    private void suche() {
        String kennung = Schluessel.kennung(schluessel);
        while (!zu) {
            DatagramSocket s = null;
            try {
                s = new DatagramSocket(null);
                s.setReuseAddress(true);
                synchronized (this) {
                    if (zu) return;
                    suche = s;
                }
                s.bind(new InetSocketAddress(Suche.PORT));
                while (!zu) Suche.antworten(s, kennung);
            } catch (IOException e) {
                pause();
            } finally {
                if (s != null) s.close();
            }
        }
    }

    private void bedienen(Socket s) {
        Kanal k = null;
        try {
            k = Kanal.annehmen(s, schluessel);
            synchronized (this) {
                if (zu) return;
                if (aktiv != null) aktiv.close();
                aktiv = k;
            }
            melden(true);
            // Das Haupthandy meldet sich jede Minute, im Tiefschlaf etwa alle 15 Minuten.
            k.wartezeit(35 * 60000);
            while (!zu) {
                JSONObject o = k.lesen();
                if ("stand".equals(o.optString("t"))) {
                    final Nachricht.Stand st = Nachricht.auspacken(o);
                    haupt.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!zu) horcher.stand(st);
                        }
                    });
                }
                k.senden(Kanal.typ("ok"));
            }
        } catch (IOException e) {
            // getrennt oder falscher Code
        } finally {
            boolean war;
            synchronized (this) {
                war = k != null && aktiv == k;
                if (war) aktiv = null;
            }
            schliessen(s);
            if (war) melden(false);
        }
    }

    private void melden(final boolean da) {
        haupt.post(new Runnable() {
            @Override
            public void run() {
                if (!zu) horcher.verbindung(da);
            }
        });
    }

    private void pause() {
        try {
            if (!zu) Thread.sleep(3000);
        } catch (InterruptedException ignored) {
            // gleich weiter
        }
    }

    private static void schliessen(java.io.Closeable c) {
        try {
            if (c != null) c.close();
        } catch (IOException ignored) {
            // schon zu
        }
    }

    void beenden() {
        synchronized (this) {
            zu = true;
            schliessen(server);
            if (suche != null) suche.close();
            if (aktiv != null) aktiv.close();
        }
        if (rundruf.isHeld()) rundruf.release();
        if (wlan.isHeld()) wlan.release();
    }

    /** Eigene Adresse im WLAN, für die Eingabe von Hand. */
    static String eigeneAdresse() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.getName().startsWith("wlan")) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses())) if (a instanceof Inet4Address) return a.getHostAddress();
            }
        } catch (IOException | RuntimeException e) {
            // unten
        }
        return "kein WLAN";
    }
}
