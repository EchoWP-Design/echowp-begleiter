package de.echowp.begleiter;

import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Semaphore;

/**
 * Haupthandy: hält die Verbindung zur Echo-Anzeige und schickt bei jeder Änderung den ganzen Stand.
 * Läuft als ein Thread im Prozess; Mitleser, Sendedienst und Wächter sorgen gemeinsam dafür, dass er lebt.
 */
final class Sender {
    private static final long PING = 60000, WARTE_MIN = 2000, WARTE_MAX = 300000;
    /** NetworkCapabilities.NET_CAPABILITY_LOCAL_NETWORK, erst ab Android 15 */
    private static final int LOKALES_NETZ = 36;
    private static Sender eins;

    static synchronized Sender starten(Context c) {
        if (eins == null) {
            eins = new Sender(c.getApplicationContext());
            eins.los();
        }
        return eins;
    }

    private final Context ctx;
    private final Einstellungen ein;
    private final Object schloss = new Object();
    private Nachricht.Stand stand = new Nachricht.Stand();
    private boolean neu = true, sofort, neuKoppeln, gruendlich;
    private Network wlan;
    private Kanal gast;
    private Weg gastWeg;
    private PowerManager.WakeLock wach;
    private volatile String status = "Startet …";
    private volatile boolean verbunden;
    private long testBis;
    private Nachricht test;
    private Handyzeit zeit = new Handyzeit();

    private Sender(Context c) {
        ctx = c;
        ein = new Einstellungen(c);
    }

    private void los() {
        long puls = ein.puls(), jetzt = System.currentTimeMillis();
        if (puls > 0 && jetzt - puls > 5 * 60000) Protokoll.schreiben(ctx, "Dienst neu gestartet, letztes Lebenszeichen " + Protokoll.zeit(puls));
        else Protokoll.schreiben(ctx, "Dienst gestartet");
        ein.puls(jetzt);
        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        wach = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "echo:senden");
        wach.setReferenceCounted(false);
        ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkRequest r = new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build();
        cm.registerNetworkCallback(r, new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(Network n) {
                synchronized (schloss) {
                    wlan = n;
                    sofort = true;
                    schloss.notifyAll();
                }
            }

            @Override
            public void onLost(Network n) {
                synchronized (schloss) {
                    if (n.equals(wlan)) wlan = null;
                    schloss.notifyAll();
                }
            }
        });
        // Nur ein Anstoß: Ob der Hotspot wirklich läuft, prüft wege(). Ohne diese Nachricht dauert es bis zu einer Minute.
        BroadcastReceiver hotspot = new BroadcastReceiver() {
            @Override
            public void onReceive(Context x, Intent i) {
                synchronized (schloss) {
                    sofort = true;
                    schloss.notifyAll();
                }
            }
        };
        IntentFilter f = new IntentFilter("android.net.wifi.WIFI_AP_STATE_CHANGED");
        if (Build.VERSION.SDK_INT >= 33) ctx.registerReceiver(hotspot, f, Context.RECEIVER_EXPORTED);
        else ctx.registerReceiver(hotspot, f);
        zeitMessen(pm);
        Thread t = new Thread("echo-sender") {
            @Override
            public void run() {
                schleife();
            }
        };
        t.setDaemon(true);
        t.start();
        Thread h = new Thread("echo-rueckweg") {
            @Override
            public void run() {
                horchen();
            }
        };
        h.setDaemon(true);
        h.start();
    }

    /** Handyzeit: Bildschirm an und entsperrt. Dafür braucht es keine Berechtigung, und welche App läuft, bleibt unbekannt. */
    private void zeitMessen(PowerManager pm) {
        final KeyguardManager sperre = (KeyguardManager) ctx.getSystemService(Context.KEYGUARD_SERVICE);
        synchronized (schloss) {
            zeit = Handyzeit.laden(ein.handyzeit());
            if (pm.isInteractive() && !sperre.isKeyguardLocked()) zeit.an(System.currentTimeMillis());
        }
        BroadcastReceiver b = new BroadcastReceiver() {
            @Override
            public void onReceive(Context x, Intent i) {
                long jetzt = System.currentTimeMillis();
                synchronized (schloss) {
                    if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                        boolean melden = zeit.amStueck(jetzt) > 0;
                        zeit.aus(jetzt);
                        ein.handyzeit(zeit.sichern(jetzt));
                        if (melden) { // Echo soll sofort aufhören zu schimpfen
                            sofort = true;
                            wecken();
                        }
                    } else if (Intent.ACTION_USER_PRESENT.equals(i.getAction()) || !sperre.isKeyguardLocked()) {
                        zeit.an(jetzt);
                    }
                }
            }
        };
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_USER_PRESENT);
        ctx.registerReceiver(b, f); // nur Systemnachrichten
    }

    /**
     * Rückweg: Im Hotspot des Haupthandys kennt die Anzeige dessen Adresse (es ist ihr Router) und ruft selbst an.
     * Das klappt auch dann, wenn dieses Handy seinen Hotspot nicht erkennt oder ein VPN ausgehende Verbindungen umleitet.
     */
    private void horchen() {
        final Semaphore plaetze = new Semaphore(4);
        while (true) {
            try (ServerSocket s = new ServerSocket()) {
                s.setReuseAddress(true);
                s.bind(new InetSocketAddress(InetAddress.getByName("0.0.0.0"), Kanal.PORT_RUECK));
                while (true) {
                    final Socket k = s.accept();
                    if (!k.getInetAddress().isSiteLocalAddress() || !plaetze.tryAcquire()) {
                        k.close();
                        continue;
                    }
                    wach.acquire(20000);
                    Thread t = new Thread("echo-gast") {
                        @Override
                        public void run() {
                            try {
                                empfangen(k);
                            } finally {
                                plaetze.release();
                            }
                        }
                    };
                    t.setDaemon(true);
                    t.start();
                }
            } catch (IOException e) {
                // Anschluss belegt: später noch einmal
                try {
                    Thread.sleep(30000);
                } catch (InterruptedException x) {
                    return;
                }
            }
        }
    }

    private void empfangen(Socket s) {
        try {
            byte[] key = ein.rolle() == Einstellungen.HAUPTHANDY ? ein.schluessel() : null;
            if (key == null) {
                s.close();
                return;
            }
            Kanal k = Kanal.annehmen(s, key, true);
            Weg weg = new Weg(null, s.getLocalAddress(), 0);
            for (Weg w : wege()) if (s.getLocalAddress().equals(w.eigene)) weg = w;
            synchronized (schloss) {
                if (gast != null) gast.close();
                gast = k;
                gastWeg = weg;
                sofort = true;
                wecken();
            }
        } catch (IOException | RuntimeException e) {
            try {
                s.close();
            } catch (IOException ignored) {
                // schon zu
            }
        }
    }

    String status() { return status; }

    boolean verbunden() { return verbunden; }

    void stand(Nachricht.Stand s) {
        synchronized (schloss) {
            stand = s;
            neu = true;
            wecken();
        }
    }

    /** Testnachricht: steht eine Minute lang mit im Stand. */
    void testen() {
        Nachricht n = new Nachricht();
        n.id = "test" + System.currentTimeMillis();
        n.app = "Test";
        n.von = "Echo-Test";
        n.text = "Hallo! Die Verbindung steht.";
        n.zeit = System.currentTimeMillis();
        n.wichtig = true;
        synchronized (schloss) {
            test = n;
            testBis = SystemClock.elapsedRealtime() + 60000;
            neu = true;
            gruendlich = true;
            wecken();
        }
    }

    /** Vom Wächter und nach Änderungen der Kopplung: gleich melden oder neu verbinden. */
    void anstossen(boolean kopplungNeu) {
        synchronized (schloss) {
            if (kopplungNeu) neuKoppeln = gruendlich = true;
            sofort = true;
            wecken();
        }
    }

    private void wecken() {
        wach.acquire(20000);
        schloss.notifyAll();
    }

    private void schleife() {
        long pause = WARTE_MIN;
        while (true) {
            Kanal k = null;
            boolean war = false;
            Weg weg = null;
            try {
                List<Weg> wege = wege();
                byte[] key;
                boolean alles;
                synchronized (schloss) {
                    key = ein.rolle() == Einstellungen.HAUPTHANDY ? ein.schluessel() : null;
                    neuKoppeln = false;
                    if (key != null && gast != null) {
                        k = gast;
                        weg = gastWeg;
                        gast = null;
                    } else if (key == null || wege.isEmpty()) {
                        status = key == null ? "Noch nicht gekoppelt" : "Kein WLAN und kein Hotspot";
                        if (!sofort) schloss.wait(PING);
                        sofort = false;
                        pulsen();
                        continue;
                    }
                    sofort = false;
                    alles = gruendlich;
                    gruendlich = false;
                }
                if (k == null) status = "Suche Echo-Anzeige …";
                IOException grund = null;
                for (Weg w : k == null ? wege : Collections.<Weg>emptyList()) {
                    try {
                        k = verbinden(w, key, alles);
                        weg = w;
                        break;
                    } catch (IOException e) {
                        if (!(grund instanceof Kanal.FalscherCode)) grund = e;
                    }
                }
                if (k == null) {
                    synchronized (schloss) {
                        if (gast == null) throw grund;
                        k = gast;
                        weg = gastWeg;
                        gast = null;
                    }
                }
                war = true;
                pause = WARTE_MIN;
                verbunden = true;
                status = weg.netz == null ? "Verbunden (Hotspot)" : "Verbunden";
                ein.gekoppelt(true);
                Protokoll.schreiben(ctx, "Mit Anzeige verbunden");
                k.wartezeit(10000);
                halten(k, weg);
            } catch (Kanal.FalscherCode e) {
                status = "Kopplungscode passt nicht";
            } catch (IOException e) {
                status = fehler(e, wege());
            } catch (InterruptedException e) {
                return;
            } catch (RuntimeException e) {
                status = "Fehler: " + e.getClass().getSimpleName();
            } finally {
                if (k != null) k.close();
                verbunden = false;
            }
            if (war) Protokoll.schreiben(ctx, "Verbindung getrennt");
            // Neue Nachrichten verkürzen die Wartezeit, aber höchstens alle zwei Sekunden ein Versuch.
            SystemClock.sleep(WARTE_MIN);
            synchronized (schloss) {
                try {
                    if (!sofort && !neu && pause > WARTE_MIN) schloss.wait(pause);
                } catch (InterruptedException e) {
                    return;
                }
                if (neu && !war) neu = false; // der ganze Stand geht beim Verbinden ohnehin mit
            }
            pause = Math.min(pause * 2, WARTE_MAX);
            pulsen();
        }
    }

    private void halten(Kanal k, Weg w) throws IOException, InterruptedException {
        boolean erst = true;
        while (true) {
            Nachricht.Stand s = null;
            Kanal ueberzaehlig;
            synchronized (schloss) {
                if (!erst && !neu && !sofort) schloss.wait(test == null ? PING : 5000);
                if (neuKoppeln || (w.netz != null && !w.netz.equals(wlan))) return;
                if (test != null && SystemClock.elapsedRealtime() > testBis) {
                    test = null;
                    neu = true;
                }
                if (neu || erst) {
                    s = new Nachricht.Stand();
                    if (test != null) s.nachrichten.add(test);
                    s.nachrichten.addAll(stand.nachrichten);
                    s.warten = stand.warten;
                }
                neu = false;
                sofort = false;
                erst = false;
                ueberzaehlig = gast;
            }
            try {
                org.json.JSONObject o = s == null ? Kanal.typ("ping") : Nachricht.packen(s);
                long jetzt = System.currentTimeMillis();
                synchronized (schloss) {
                    o.put("am", zeit.amStueck(jetzt)).put("heute", zeit.heute(jetzt));
                }
                k.senden(o);
                if (!"ok".equals(k.lesen().optString("t"))) throw new IOException("Keine Bestätigung");
            } catch (org.json.JSONException e) {
                throw new IOException(e);
            } catch (IOException e) {
                synchronized (schloss) {
                    neu = true;
                }
                throw e;
            }
            // Die bestehende Verbindung hat gerade geantwortet, ein zweiter Anruf ist überflüssig. Sonst übernimmt ihn die Schleife.
            synchronized (schloss) {
                if (ueberzaehlig != null && gast == ueberzaehlig) {
                    gast.close();
                    gast = null;
                }
            }
            pulsen();
        }
    }

    private void pulsen() {
        ein.puls(System.currentTimeMillis());
    }

    /** Ein Netz, in dem die Anzeige sein kann: das WLAN (gebunden) oder der eigene Hotspot (netz == null). */
    private static final class Weg implements Suche.Quelle {
        final Network netz;
        final InetAddress eigene;
        final int praefix;

        Weg(Network netz, InetAddress eigene, int praefix) {
            this.netz = netz;
            this.eigene = eigene;
            this.praefix = praefix;
        }

        @Override
        public Socket neu() throws IOException {
            Socket s = new Socket();
            try {
                if (netz != null) netz.bindSocket(s);
                else s.bind(new InetSocketAddress(eigene, 0));
                return s;
            } catch (IOException e) {
                s.close();
                throw e;
            }
        }

        /** Im Zweifel ja: Ohne eigene Adresse lässt es sich nicht prüfen. */
        boolean passt(InetAddress a) {
            return eigene == null || Netz.gleiches(a, eigene, praefix);
        }
    }

    /** WLAN zuerst, danach der eigene Hotspot. Für ihn gibt es in Android kein Network, nur die Schnittstelle. */
    private List<Weg> wege() {
        List<Weg> l = new ArrayList<Weg>();
        Network n;
        synchronized (schloss) {
            n = wlan;
        }
        ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (n != null) {
            LinkAddress a = adresse(cm.getLinkProperties(n));
            l.add(a == null ? new Weg(n, null, 0) : new Weg(n, a.getAddress(), a.getPrefixLength()));
        }
        try {
            Set<String> vergeben = new HashSet<String>();
            for (Network x : cm.getAllNetworks()) {
                NetworkCapabilities f = cm.getNetworkCapabilities(x);
                // Neuere Android-Versionen führen auch den eigenen Hotspot als Netz auf. Der soll gerade dabei sein.
                if (Build.VERSION.SDK_INT >= 35 && f != null && f.hasCapability(LOKALES_NETZ)) continue;
                LinkProperties p = cm.getLinkProperties(x);
                if (p != null && p.getInterfaceName() != null) vergeben.add(p.getInterfaceName());
            }
            for (NetworkInterface i : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!Netz.hotspotName(i.getName()) || vergeben.contains(i.getName()) || !i.isUp()) continue;
                for (InterfaceAddress a : i.getInterfaceAddresses()) {
                    if (a.getAddress() instanceof Inet4Address && a.getAddress().isSiteLocalAddress() && a.getNetworkPrefixLength() <= 30) {
                        l.add(new Weg(null, a.getAddress(), a.getNetworkPrefixLength()));
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            // Schnittstellen nicht lesbar: dann nur das WLAN
        }
        return l;
    }

    private static LinkAddress adresse(LinkProperties l) {
        if (l != null) {
            for (LinkAddress a : l.getLinkAddresses()) {
                if (a.getAddress() instanceof Inet4Address && a.getPrefixLength() <= 30) return a;
            }
        }
        return null;
    }

    private static String fehler(IOException e, List<Weg> wege) {
        if (String.valueOf(e.getMessage()).contains("EPERM")) return "Ein VPN sperrt das Heimnetz. VPN ausschalten oder Echo Begleiter davon ausnehmen.";
        StringBuilder b = new StringBuilder("Echo-Anzeige nicht erreichbar");
        for (Weg w : wege) {
            if (w.eigene != null) b.append(w.netz == null ? "\nHotspot: " : "\nDieses Handy: ").append(w.eigene.getHostAddress());
        }
        return b.toString();
    }

    /** @param alles auch jede Adresse einzeln prüfen; nur auf Wunsch der Person, nicht im Dauerbetrieb */
    private Kanal verbinden(Weg w, byte[] key, boolean alles) throws IOException, InterruptedException {
        IOException grund = new IOException("Anzeige nicht gefunden");
        String fest = ein.adresse(), letzte = ein.letzteAdresse();
        // Eine gemerkte Adresse gilt nur in ihrem Netz. Klappt sie nicht mehr, wird neu gesucht.
        for (String s : fest.equals(letzte) ? new String[] {fest} : new String[] {fest, letzte}) {
            if (s.isEmpty()) continue;
            InetAddress a = InetAddress.getByName(s);
            if (!w.passt(a)) continue;
            try {
                return oeffnen(w, a, key);
            } catch (IOException e) {
                grund = e;
            }
        }
        try {
            InetAddress a = suchen(w, key);
            if (a != null) return merken(a, oeffnen(w, a, key));
        } catch (IOException e) {
            grund = e;
        }
        if (alles && w.eigene != null) {
            for (InetAddress a : Suche.anklopfen(Suche.nachbarn(w.eigene), Kanal.PORT, w, 800)) {
                try {
                    return merken(a, oeffnen(w, a, key));
                } catch (IOException e) {
                    grund = e;
                }
            }
        }
        // Von Hand eingetragen und in einem anderen Teilnetz: Der Router kann trotzdem dorthin vermitteln.
        if (!fest.isEmpty() && w.netz != null && !w.passt(InetAddress.getByName(fest))) return oeffnen(w, InetAddress.getByName(fest), key);
        throw grund;
    }

    private Kanal merken(InetAddress a, Kanal k) {
        ein.letzteAdresse(a.getHostAddress());
        return k;
    }

    private InetAddress suchen(Weg w, byte[] key) throws IOException {
        DatagramSocket s = w.netz != null || w.eigene == null ? new DatagramSocket() : new DatagramSocket(0, w.eigene);
        try {
            if (w.netz != null) w.netz.bindSocket(s);
            InetAddress ziel = w.eigene == null ? InetAddress.getByName("255.255.255.255") : Netz.rundruf(w.eigene, w.praefix);
            return Suche.fragen(s, ziel, Suche.PORT, Schluessel.kennung(key), 3000);
        } finally {
            s.close();
        }
    }

    private Kanal oeffnen(Weg w, InetAddress a, byte[] key) throws IOException {
        Socket s = w.neu();
        try {
            s.connect(new InetSocketAddress(a, Kanal.PORT), 4000);
            return Kanal.verbinden(s, key);
        } catch (IOException e) {
            s.close();
            throw e;
        }
    }
}
