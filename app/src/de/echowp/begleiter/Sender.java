package de.echowp.begleiter;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.PowerManager;
import android.os.SystemClock;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * Haupthandy: hält die Verbindung zur Echo-Anzeige und schickt bei jeder Änderung den ganzen Stand.
 * Läuft als ein Thread im Prozess; Mitleser, Sendedienst und Wächter sorgen gemeinsam dafür, dass er lebt.
 */
final class Sender {
    private static final long PING = 60000, WARTE_MIN = 2000, WARTE_MAX = 300000;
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
    private PowerManager.WakeLock wach;
    private volatile String status = "Startet …";
    private volatile boolean verbunden;
    private long testBis;
    private Nachricht test;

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
        Thread t = new Thread("echo-sender") {
            @Override
            public void run() {
                schleife();
            }
        };
        t.setDaemon(true);
        t.start();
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
            try {
                Network n;
                byte[] key;
                boolean alles;
                synchronized (schloss) {
                    key = ein.rolle() == Einstellungen.HAUPTHANDY ? ein.schluessel() : null;
                    neuKoppeln = false;
                    if (key == null || wlan == null) {
                        status = key == null ? "Noch nicht gekoppelt" : "Kein WLAN";
                        sofort = false;
                        schloss.wait(PING);
                        pulsen();
                        continue;
                    }
                    n = wlan;
                    sofort = false;
                    alles = gruendlich;
                    gruendlich = false;
                }
                status = "Suche Echo-Anzeige …";
                k = verbinden(n, key, alles);
                war = true;
                pause = WARTE_MIN;
                verbunden = true;
                status = "Verbunden";
                ein.gekoppelt(true);
                Protokoll.schreiben(ctx, "Mit Anzeige verbunden");
                k.wartezeit(10000);
                halten(k, n);
            } catch (Kanal.FalscherCode e) {
                status = "Kopplungscode passt nicht";
            } catch (IOException e) {
                status = fehler(e);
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

    private void halten(Kanal k, Network n) throws IOException, InterruptedException {
        boolean erst = true;
        while (true) {
            Nachricht.Stand s = null;
            synchronized (schloss) {
                if (!erst && !neu && !sofort) schloss.wait(test == null ? PING : 5000);
                if (neuKoppeln || !n.equals(wlan)) return;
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
            }
            try {
                k.senden(s == null ? Kanal.typ("ping") : Nachricht.packen(s));
                if (!"ok".equals(k.lesen().optString("t"))) throw new IOException("Keine Bestätigung");
            } catch (org.json.JSONException e) {
                throw new IOException(e);
            } catch (IOException e) {
                synchronized (schloss) {
                    neu = true;
                }
                throw e;
            }
            pulsen();
        }
    }

    private void pulsen() {
        ein.puls(System.currentTimeMillis());
    }

    private String fehler(IOException e) {
        if (String.valueOf(e.getMessage()).contains("EPERM")) return "Ein VPN sperrt das Heimnetz. VPN ausschalten oder Echo Begleiter davon ausnehmen.";
        Network n;
        synchronized (schloss) {
            n = wlan;
        }
        LinkAddress a = n == null ? null : adresse(n);
        return "Echo-Anzeige nicht erreichbar" + (a == null ? "" : "\nDieses Handy: " + a.getAddress().getHostAddress());
    }

    /** @param alles auch jede Adresse einzeln prüfen; nur auf Wunsch der Person, nicht im Dauerbetrieb */
    private Kanal verbinden(final Network n, byte[] key, boolean alles) throws IOException, InterruptedException {
        String fest = ein.adresse(), letzte = ein.letzteAdresse();
        if (!fest.isEmpty()) return oeffnen(n, InetAddress.getByName(fest), key);
        if (!letzte.isEmpty()) {
            try {
                return oeffnen(n, InetAddress.getByName(letzte), key);
            } catch (IOException e) {
                // Adresse hat sich geändert oder ein anderes Gerät hat sie jetzt: neu suchen
            }
        }
        IOException grund = new IOException("Anzeige nicht gefunden");
        try {
            InetAddress a = suchen(n, key);
            if (a != null) return merken(a, oeffnen(n, a, key));
        } catch (IOException e) {
            grund = e;
        }
        LinkAddress eigene = adresse(n);
        if (!alles || eigene == null) throw grund;
        for (InetAddress a : Suche.anklopfen(Suche.nachbarn(eigene.getAddress()), Kanal.PORT, new Suche.Quelle() {
            @Override
            public Socket neu() throws IOException {
                Socket s = new Socket();
                n.bindSocket(s);
                return s;
            }
        }, 800)) {
            try {
                return merken(a, oeffnen(n, a, key));
            } catch (IOException e) {
                grund = e;
            }
        }
        throw grund;
    }

    private Kanal merken(InetAddress a, Kanal k) {
        ein.letzteAdresse(a.getHostAddress());
        return k;
    }

    private InetAddress suchen(Network n, byte[] key) throws IOException {
        DatagramSocket s = new DatagramSocket();
        try {
            n.bindSocket(s);
            return Suche.fragen(s, rundruf(n), Suche.PORT, Schluessel.kennung(key), 3000);
        } finally {
            s.close();
        }
    }

    private LinkAddress adresse(Network n) {
        ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        LinkProperties l = cm.getLinkProperties(n);
        if (l != null) {
            for (LinkAddress a : l.getLinkAddresses()) {
                if (a.getAddress() instanceof Inet4Address && a.getPrefixLength() <= 30) return a;
            }
        }
        return null;
    }

    private InetAddress rundruf(Network n) throws IOException {
        LinkAddress a = adresse(n);
        if (a == null) return InetAddress.getByName("255.255.255.255");
        byte[] b = a.getAddress().getAddress();
        for (int i = a.getPrefixLength(); i < 32; i++) b[i / 8] |= (byte) (0x80 >> (i % 8));
        return InetAddress.getByAddress(b);
    }

    private Kanal oeffnen(Network n, InetAddress a, byte[] key) throws IOException {
        Socket s = new Socket();
        try {
            n.bindSocket(s);
            s.connect(new InetSocketAddress(a, Kanal.PORT), 4000);
            return Kanal.verbinden(s, key);
        } catch (IOException e) {
            s.close();
            throw e;
        }
    }
}
