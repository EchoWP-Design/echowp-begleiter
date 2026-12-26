package de.echowp.begleiter;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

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

        /** Minuten am Stück (0 = weggelegt) und heute; ältere Versionen des Haupthandys melden immer 0. */
        void handy(int amStueck, int heute);

        void verbindung(boolean da);
    }

    private final Horcher horcher;
    private final byte[] schluessel;
    private final Handler haupt = new Handler(Looper.getMainLooper());
    private final Semaphore plaetze = new Semaphore(4);
    private final ConnectivityManager netze;
    private final Einstellungen ein;
    private final WifiManager.MulticastLock rundruf;
    private final WifiManager.WifiLock wlan;
    private volatile boolean zu;
    private ServerSocket server;
    private DatagramSocket suche;
    private Kanal aktiv;

    Empfaenger(Context c, byte[] schluessel, Horcher h) {
        horcher = h;
        this.schluessel = schluessel;
        ein = new Einstellungen(c);
        netze = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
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
        faden("echo-ruf", new Runnable() {
            @Override
            public void run() {
                rufen();
            }
        });
    }

    /**
     * Solange keine Verbindung steht, ruft die Anzeige selbst an: im Hotspot des Haupthandys ihren Router, im Heim-WLAN die
     * zuletzt bekannte Adresse. Hilft das nicht, klopft sie ab und zu das ganze Heimnetz ab. So klappt es auch, wenn der Router
     * Rundrufe verschluckt, Adressen neu vergibt oder ein VPN dem Haupthandy ausgehende Verbindungen sperrt.
     */
    private void rufen() {
        Network zuletzt = null;
        long abklopfen = 0, abstand = 0;
        while (!zu) {
            try {
                Network n = frei() ? wlan() : null;
                LinkProperties l = n == null ? null : netze.getLinkProperties(n);
                LinkAddress eigene = eigene(l);
                if (eigene != null) {
                    if (!n.equals(zuletzt)) {
                        zuletzt = n;
                        abklopfen = SystemClock.elapsedRealtime() + 15000; // erst die schnellen Wege
                        abstand = 60000;
                    }
                    InetAddress router = router(l);
                    if (router != null) anrufen(n, new InetSocketAddress(router, Kanal.PORT_RUECK));
                    String letzte = ein.letzteAdresse();
                    if (frei() && !letzte.isEmpty()) {
                        InetAddress a = InetAddress.getByName(letzte);
                        if (!a.equals(router) && Netz.gleiches(a, eigene.getAddress(), eigene.getPrefixLength())) anrufen(n, new InetSocketAddress(a, Kanal.PORT_RUECK));
                    }
                    if (frei() && SystemClock.elapsedRealtime() >= abklopfen) {
                        abklopfen(n, eigene.getAddress());
                        abklopfen = SystemClock.elapsedRealtime() + abstand;
                        abstand = Math.min(abstand * 2, 10 * 60000);
                    }
                }
            } catch (IOException | RuntimeException e) {
                // Netz gerade im Wechsel
            } catch (InterruptedException e) {
                return;
            }
            try {
                Thread.sleep(10000);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private void abklopfen(final Network n, InetAddress eigene) throws IOException, InterruptedException {
        Suche.Quelle quelle = new Suche.Quelle() {
            @Override
            public Socket neu() throws IOException {
                Socket s = new Socket();
                try {
                    n.bindSocket(s);
                    return s;
                } catch (IOException e) {
                    s.close();
                    throw e;
                }
            }
        };
        for (InetAddress a : Suche.anklopfen(Suche.nachbarn(eigene), Kanal.PORT_RUECK, quelle, 800)) {
            if (frei()) anrufen(n, new InetSocketAddress(a, Kanal.PORT_RUECK));
        }
    }

    private synchronized boolean frei() {
        return !zu && aktiv == null;
    }

    private Network wlan() {
        for (Network n : netze.getAllNetworks()) {
            NetworkCapabilities f = netze.getNetworkCapabilities(n);
            if (f != null && f.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && !f.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return n;
        }
        return null;
    }

    private static LinkAddress eigene(LinkProperties l) {
        if (l != null) {
            for (LinkAddress a : l.getLinkAddresses()) if (a.getAddress() instanceof Inet4Address) return a;
        }
        return null;
    }

    /** Nur Adressen im Heimnetz: Der Router steht ohnehin fest und würde die gemerkte Adresse unterwegs überschreiben. */
    private void merken(InetAddress a) {
        Network n = wlan();
        if (a instanceof Inet4Address && !a.equals(n == null ? null : router(netze.getLinkProperties(n)))) ein.letzteAdresse(a.getHostAddress());
    }

    private static InetAddress router(LinkProperties l) {
        if (l != null) {
            for (RouteInfo r : l.getRoutes()) {
                InetAddress a = r.getGateway();
                if (r.isDefaultRoute() && a instanceof Inet4Address && a.isSiteLocalAddress()) return a;
            }
        }
        return null;
    }

    /** @param netz an dieses WLAN binden, damit ein VPN nicht stört; null nur im Test */
    void anrufen(Network netz, InetSocketAddress ziel) {
        Socket s = new Socket();
        Kanal k;
        try {
            if (netz != null) netz.bindSocket(s);
            s.connect(ziel, 3000);
            k = Kanal.verbinden(s, schluessel, true);
        } catch (IOException e) {
            // dort ist nicht das Haupthandy
            schliessen(s);
            return;
        }
        synchronized (this) {
            // Hat das Haupthandy inzwischen selbst verbunden, gilt dessen Verbindung.
            if (zu || aktiv != null) {
                k.close();
                return;
            }
            aktiv = k;
        }
        merken(ziel.getAddress());
        zuhoeren(k);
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
        try {
            Kanal k = Kanal.annehmen(s, schluessel);
            synchronized (this) {
                if (zu) return;
                if (aktiv != null) aktiv.close();
                aktiv = k;
            }
            merken(s.getInetAddress());
            zuhoeren(k);
        } catch (IOException e) {
            // falscher Code
        } finally {
            schliessen(s);
        }
    }

    private void zuhoeren(Kanal k) {
        melden(true);
        try {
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
                final int am = Math.max(0, o.optInt("am")), heute = Math.max(0, o.optInt("heute"));
                haupt.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!zu) horcher.handy(am, heute);
                    }
                });
                k.senden(Kanal.typ("ok"));
            }
        } catch (IOException e) {
            // getrennt
        } finally {
            boolean war;
            synchronized (this) {
                war = aktiv == k;
                if (war) aktiv = null;
            }
            k.close();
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
