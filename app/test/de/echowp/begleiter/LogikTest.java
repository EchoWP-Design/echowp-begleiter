package de.echowp.begleiter;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Tests der Logik ohne Handy: tool/test.sh */
public class LogikTest {
    static int gut, schlecht;

    static void ok(String was, boolean b) {
        if (b) gut++; else schlecht++;
        System.out.println((b ? "ok    " : "FAIL  ") + was);
    }

    static Filter.Roh roh(String key, String paket, String titel, String text) {
        Filter.Roh r = new Filter.Roh();
        r.schluessel = key; r.paket = paket; r.app = paket; r.titel = titel; r.text = text; r.zeit = key.hashCode();
        return r;
    }

    public static void main(String[] a) throws Exception {
        code(); filter(); anzeige(); gewohnheit(); handyzeit(); paket(); kanal(); suche();
        System.out.println(gut + " ok, " + schlecht + " Fehler");
        System.exit(schlecht == 0 ? 0 : 1);
    }

    static void code() {
        String c = Schluessel.neuerCode();
        ok("Code lesbar und zurück", Schluessel.saeubern(Schluessel.lesbar(c).toLowerCase()).equals(c));
        ok("Code mit fremdem Zeichen abgelehnt", Schluessel.saeubern("ABCD-EFGH-JKM0").isEmpty());
        ok("Code zu kurz abgelehnt", Schluessel.saeubern("ABCD").isEmpty());
        ok("Codes sind verschieden", !c.equals(Schluessel.neuerCode()));
        ok("Schlüssel wiederholbar, 32 Byte", Arrays.equals(Schluessel.ausCode(c), Schluessel.ausCode(c)) && Schluessel.ausCode(c).length == 32);
    }

    static void filter() {
        List<String> p = Arrays.asList("Anna", "Dr. Max Muster");
        ok("Person trifft mit Emoji", Filter.passt("Anna ❤️", p));
        ok("Teilwort trifft nicht", !Filter.passt("Johanna", p));
        ok("Mehrere Wörter, andere Reihenfolge", Filter.passt("Muster, Max (Dr.)", p));
        ok("Nur ein Wort von mehreren reicht nicht", !Filter.passt("Max", p));
        ok("Leerer Eintrag trifft nichts", !Filter.passt("Anna", Arrays.asList(" ", "!")));

        Map<String, Integer> regeln = new HashMap<String, Integer>();
        regeln.put("mail", Filter.ALLES); regeln.put("shop", Filter.NIE);
        List<Filter.Roh> l = new ArrayList<Filter.Roh>();
        l.add(roh("1", "chat", "Anna", "Hallo"));
        l.add(roh("2", "chat", "Bernd", "Hi"));
        l.add(roh("3", "mail", "Chef", "Termin"));
        l.add(roh("4", "shop", "Anna", "20 %"));
        Filter.Roh musik = roh("5", "musik", "Lied", "x"); musik.dauerhaft = true; l.add(musik);
        Filter.Roh sum = roh("6", "chat", "2 Chats", "3 neue"); sum.zusammenfassung = true; sum.gruppe = "g"; l.add(sum);
        l.get(0).gruppe = "g";
        Nachricht.Stand s = Filter.anwenden(l, regeln, p, true);
        ok("Durch: Anna und Mail", s.nachrichten.size() == 2);
        ok("Wartet: nur Bernd", s.warten == 1);
        for (Nachricht n : s.nachrichten) ok("Wichtig nur bei Person: " + n.von, n.wichtig == n.von.equals("Anna"));

        Filter.Roh ruf = roh("7", "telefon", "Unbekannt", "Eingehender Anruf"); ruf.anruf = true; ruf.dauerhaft = true;
        ok("Anruf kommt durch und ist wichtig", Filter.anwenden(Collections.singletonList(ruf), regeln, p, true).nachrichten.get(0).wichtig);
        ok("Anrufe abschaltbar", Filter.anwenden(Collections.singletonList(ruf), regeln, p, false).nachrichten.isEmpty());

        Filter.Roh allein = roh("8", "mail", "Post", "neu"); allein.zusammenfassung = true; allein.gruppe = "h";
        ok("Zusammenfassung ohne Einzelne zählt", Filter.anwenden(Collections.singletonList(allein), regeln, p, true).nachrichten.size() == 1);

        String id1 = Filter.anwenden(Collections.singletonList(roh("9", "mail", "A", "eins")), regeln, p, true).nachrichten.get(0).id;
        String id2 = Filter.anwenden(Collections.singletonList(roh("9", "mail", "A", "zwei")), regeln, p, true).nachrichten.get(0).id;
        ok("Neuer Text ist neue Nachricht", !id1.equals(id2));

        List<Filter.Roh> viele = new ArrayList<Filter.Roh>();
        for (int i = 0; i < 40; i++) viele.add(roh("v" + i, "mail", "N" + i, "t"));
        s = Filter.anwenden(viele, regeln, p, true);
        ok("Obergrenze, Rest wartet", s.nachrichten.size() == 30 && s.warten == 10);
        ok("Neueste zuerst", s.nachrichten.get(0).zeit >= s.nachrichten.get(29).zeit);
        ok("Kürzen zerreißt kein Emoji", Filter.kurz("abc😀def", 5).equals("abc…"));
    }

    static Nachricht n(String id, boolean w) {
        Nachricht n = new Nachricht();
        n.id = id; n.von = id; n.wichtig = w;
        return n;
    }

    static Nachricht.Stand stand(int warten, Nachricht... n) {
        Nachricht.Stand s = new Nachricht.Stand();
        s.warten = warten; s.nachrichten.addAll(Arrays.asList(n));
        return s;
    }

    static void anzeige() {
        Anzeige z = new Anzeige();
        ok("Start: Ruhe", z.zustand(0) == Anzeige.RUHE);
        ok("Neue Nachricht gemeldet", z.neuerStand(stand(2, n("a", false), n("b", true)), 0));
        ok("Gleicher Stand ist nicht neu", !z.neuerStand(stand(2, n("a", false), n("b", true)), 0));
        ok("Wichtige zuerst", z.aktuelle(0).id.equals("b"));
        z.gelesen("b");
        ok("Nach Gelesen kommt die nächste", z.aktuelle(0).id.equals("a") && z.warten(0) == 2);
        z.fokusStarten(0, 25);
        ok("Fokus hält Normales zurück", z.zustand(1000) == Anzeige.FOKUS && z.warten(1000) == 3);
        ok("Restzeit", z.fokusRest(1000).equals("24:59"));
        ok("Im Fokus kommt Wichtiges durch", z.neuerStand(stand(2, n("a", false), n("c", true)), 1000) && z.aktuelle(1000).id.equals("c"));
        ok("Im Fokus wird Normales nicht gemeldet", !z.neuerStand(stand(2, n("a", false), n("c", true), n("d", false)), 1000));
        ok("Fokus läuft genau einmal ab", z.fokusAbgelaufen(25 * 60000) && !z.fokusAbgelaufen(25 * 60000));
        ok("Danach ist Wartendes da", z.offen(25 * 60000) == 3);
        z.neuerStand(stand(0), 0);
        z.nacht(true);
        ok("Nacht", z.zustand(0) == Anzeige.NACHT);
        ok("Nachts nur Wichtiges", !z.neuerStand(stand(0, n("e", false)), 0) && z.neuerStand(stand(0, n("e", false), n("f", true)), 0));
        ok("Zeitraum über Mitternacht", Anzeige.imZeitraum(23 * 60, 1320, 360) && Anzeige.imZeitraum(60, 1320, 360) && !Anzeige.imZeitraum(720, 1320, 360));
        boolean drin = true, bewegt = true;
        for (long t = 0; t < 2000; t++) {
            float[] l = Anzeige.lage(t * 60000), m = Anzeige.lage((t + 1) * 60000);
            drin &= Math.abs(l[0]) <= 1 && Math.abs(l[1]) <= 1;
            bewegt &= Math.abs(l[0] - m[0]) + Math.abs(l[1] - m[1]) > 0.01;
        }
        ok("Wandern bleibt im Rahmen und steht nie still", drin && bewegt);
    }

    static void gewohnheit() {
        Gewohnheit g = new Gewohnheit();
        boolean[] r = {g.mehr(100, 3), g.mehr(100, 3), g.mehr(100, 3), g.mehr(100, 3)};
        ok("Ziel wird genau einmal erreicht", !r[0] && !r[1] && r[2] && !r[3] && g.menge(100) == 4 && g.serie(100) == 1);
        ok("Neuer Tag fängt bei null an, Serie bleibt", g.menge(101) == 0 && !g.fertig(101) && g.serie(101) == 1);
        ok("Serie wächst am nächsten Tag", g.mehr(101, 1) && g.serie(101) == 2);
        g.weniger(101, 1);
        ok("Zurücknehmen löst den Tag aus der Serie", g.menge(101) == 0 && !g.fertig(101) && g.serie(101) == 1 && g.mehr(101, 1) && g.serie(101) == 2);
        ok("Ausgelassener Tag beendet die Serie", g.serie(103) == 0 && g.beste() == 2);
        ok("Neue Serie, Rekord bleibt", g.mehr(103, 1) && g.serie(103) == 1 && g.beste() == 2);
        g.weniger(103, 1);
        g.weniger(103, 1);
        ok("Nie unter null", g.menge(103) == 0 && g.serie(103) == 0);
        g.mehr(103, 1);
        Gewohnheit h = Gewohnheit.laden(g.sichern());
        ok("Gewohnheit sichern und laden", h.fertig(103) && h.menge(103) == 1 && h.serie(103) == 1 && h.beste() == 2);
        ok("Beschädigtes wird ignoriert", Gewohnheit.laden("1;x;3;4;5").serie(1) == 0 && Gewohnheit.laden("").beste() == 0);
        java.util.Calendar k = java.util.Calendar.getInstance();
        k.clear();
        k.set(2026, 11, 27, 3, 59);
        long nachts = Gewohnheit.tag(k.getTimeInMillis());
        k.set(2026, 11, 26, 20, 0);
        long abends = Gewohnheit.tag(k.getTimeInMillis());
        k.set(2026, 11, 27, 4, 0);
        ok("Ein Tag geht bis 4 Uhr", nachts == abends && Gewohnheit.tag(k.getTimeInMillis()) == abends + 1);

        Anzeige z = new Anzeige();
        z.uebungStarten(Gewohnheit.DEHNEN, 0, 2);
        ok("Übung hält Normales zurück", !z.neuerStand(stand(0, n("a", false)), 0) && z.warten(0) == 1);
        ok("Übung zählt herunter", z.uebungRest(30000).equals("1:30") && Math.abs(z.uebungAnteil(30000) - 0.25f) < 0.001f);
        ok("Übung endet genau einmal", !z.uebungAbgelaufen(119999) && z.uebungAbgelaufen(120000) && !z.uebungAbgelaufen(120000) && z.uebung() == -1 && z.offen(120000) == 1);
    }

    static void handyzeit() {
        java.util.Calendar k = java.util.Calendar.getInstance();
        k.clear();
        k.set(2026, 11, 26, 12, 0);
        long t = k.getTimeInMillis(), min = 60000;
        Handyzeit h = new Handyzeit();
        h.an(t);
        ok("Handyzeit läuft", h.amStueck(t + 10 * min) == 10 && h.heute(t + 10 * min) == 10);
        h.aus(t + 10 * min);
        ok("Weggelegt", h.amStueck(t + 11 * min) == 0 && h.heute(t + 11 * min) == 10);
        h.an(t + 12 * min);
        h.an(t + 13 * min);
        ok("Kurze Pause zählt nicht als Pause", h.amStueck(t + 14 * min) == 12);
        h.aus(t + 14 * min);
        h.an(t + 20 * min);
        ok("Echte Pause setzt zurück", h.amStueck(t + 21 * min) == 1 && h.heute(t + 21 * min) == 13);
        ok("Nach Neustart bleibt der Tag", Handyzeit.laden(h.sichern(t + 21 * min)).heute(t + 22 * min) == 13);
        ok("Um 4 Uhr beginnt der Tag neu", h.heute(t + (16 * 60 + 10) * min) == 10 && h.amStueck(t + (16 * 60 + 10) * min) > 900);
        ok("Dauer lesbar", Handyzeit.dauer(59).equals("59 Min.") && Handyzeit.dauer(120).equals("2 Std.") && Handyzeit.dauer(135).equals("2 Std. 15 Min."));

        Anzeige z = new Anzeige();
        z.handy(19, 50);
        ok("Unter der Grenze bleibt Echo freundlich", !z.streng(0, 20) && !z.mahnen(0, 20));
        z.handy(20, 51);
        ok("An der Grenze mahnt Echo einmal", z.mahnen(0, 20) && !z.mahnen(0, 20) && z.streng(0, 20));
        z.handy(24, 55);
        boolean still = !z.mahnen(0, 20);
        z.handy(25, 56);
        ok("Danach alle fünf Minuten", still && z.mahnen(0, 20));
        ok("Abschaltbar", !z.streng(0, 0) && !z.mahnen(0, 0));
        z.handy(0, 56);
        z.handy(3, 59);
        z.fokusStarten(0, 25);
        ok("Im Fokus schon nach drei Minuten", z.mahnen(0, 20));
        z.nacht(true);
        ok("Nachts nie", !z.streng(0, 20));
    }

    static void paket() throws Exception {
        Nachricht x = n("x", true); x.text = "Grüße 😀\n\"zwei\""; x.zeit = 1234567890123L; x.app = "Chat";
        Nachricht.Stand s = Nachricht.auspacken(Nachricht.packen(stand(4, x)));
        Nachricht y = s.nachrichten.get(0);
        ok("Ein- und Auspacken", s.warten == 4 && y.text.equals(x.text) && y.zeit == x.zeit && y.wichtig && y.app.equals("Chat"));
    }

    static void kanal() throws Exception {
        final byte[] k1 = Schluessel.ausCode("ABCDEFGHJKMN"), k2 = Schluessel.ausCode("ABCDEFGHJKMP");
        ExecutorService ex = Executors.newCachedThreadPool();
        final ServerSocket ss = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
        Callable<Kanal> annehmen = new Callable<Kanal>() {
            @Override public Kanal call() throws Exception {
                Socket s = ss.accept();
                try { return Kanal.annehmen(s, k1); } catch (IOException e) { s.close(); throw e; }
            }
        };
        Future<Kanal> f = ex.submit(annehmen);
        Kanal c = Kanal.verbinden(new Socket(ss.getInetAddress(), ss.getLocalPort()), k1);
        Kanal d = f.get();
        for (int i = 0; i < 3; i++) c.senden(Kanal.typ("ping").put("i", i));
        ok("Kanal: Reihenfolge", d.lesen().getInt("i") == 0 && d.lesen().getInt("i") == 1 && d.lesen().getInt("i") == 2);
        d.senden(Kanal.typ("ok"));
        ok("Kanal: Antwort", c.lesen().getString("t").equals("ok"));
        c.close();
        boolean zu = false;
        try { d.lesen(); } catch (IOException e) { zu = true; }
        ok("Kanal: Abbruch wird bemerkt", zu);

        f = ex.submit(annehmen);
        boolean falsch = false;
        try { Kanal.verbinden(new Socket(ss.getInetAddress(), ss.getLocalPort()), k2); } catch (Kanal.FalscherCode e) { falsch = true; }
        ok("Falscher Code: Haupthandy merkt es", falsch);
        falsch = false;
        try { f.get(); } catch (ExecutionException e) { falsch = e.getCause() instanceof Kanal.FalscherCode; }
        ok("Falscher Code: Anzeige lehnt ab", falsch);

        f = ex.submit(annehmen);
        boolean abgelehnt = false;
        try { Kanal.verbinden(new Socket(ss.getInetAddress(), ss.getLocalPort()), k1, true); } catch (IOException e) { abgelehnt = true; }
        ok("Rückweg: Der Anruf der Anzeige lässt sich nicht zu ihr zurückleiten", abgelehnt);
        try { f.get(); } catch (ExecutionException e) { /* erwartet */ }
        // Mitschnitt: der Klartext darf nicht über die Leitung gehen
        final ServerSocket mitte = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
        final java.io.ByteArrayOutputStream band = new java.io.ByteArrayOutputStream();
        f = ex.submit(annehmen);
        ex.submit(new Callable<Void>() {
            @Override public Void call() throws Exception {
                final Socket x = mitte.accept(), y = new Socket(ss.getInetAddress(), ss.getLocalPort());
                new Thread() { @Override public void run() { try { int b; while ((b = y.getInputStream().read()) >= 0) x.getOutputStream().write(b); } catch (IOException e) { } } }.start();
                int b;
                while ((b = x.getInputStream().read()) >= 0) { band.write(b); y.getOutputStream().write(b); }
                return null;
            }
        });
        c = Kanal.verbinden(new Socket(mitte.getInetAddress(), mitte.getLocalPort()), k1);
        c.senden(Kanal.typ("GEHEIMTEXT"));
        ok("Durch die Mitte lesbar nur am Ziel", f.get().lesen().getString("t").equals("GEHEIMTEXT") && !band.toString("ISO-8859-1").contains("GEHEIM"));
        ex.shutdownNow();
    }

    static void suche() throws Exception {
        final DatagramSocket s = new DatagramSocket(0, InetAddress.getLoopbackAddress());
        Thread t = new Thread() { @Override public void run() { try { while (true) Suche.antworten(s, "abc"); } catch (IOException e) { } } };
        t.setDaemon(true); t.start();
        DatagramSocket c = new DatagramSocket();
        ok("Suche findet Anzeige", Suche.fragen(c, s.getLocalAddress(), s.getLocalPort(), "abc", 900) != null);
        boolean falsch = false;
        try { Suche.fragen(c, s.getLocalAddress(), s.getLocalPort(), "xyz", 300); } catch (Kanal.FalscherCode e) { falsch = true; }
        ok("Tippfehler im Code wird erkannt", falsch);
        java.net.InetAddress hier = java.net.InetAddress.getByName("127.0.0.1"), leer = java.net.InetAddress.getByName("127.0.0.2");
        java.net.ServerSocket offen = new java.net.ServerSocket(0, 5, hier);
        Suche.Quelle q = new Suche.Quelle() { @Override public java.net.Socket neu() { return new java.net.Socket(); } };
        ok("Anklopfen findet nur die offene Adresse", Suche.anklopfen(java.util.Arrays.asList(leer, hier), offen.getLocalPort(), q, 500).equals(java.util.Arrays.asList(hier)));
        offen.close();
        ok("Nachbarn im Heimnetz ohne sich selbst", Suche.nachbarn(java.net.InetAddress.getByName("192.168.178.50")).size() == 253);
        java.net.InetAddress heim = java.net.InetAddress.getByName("192.168.178.50"), spot = java.net.InetAddress.getByName("10.20.30.1");
        ok("Netz: gleiches Teilnetz", Netz.gleiches(heim, java.net.InetAddress.getByName("192.168.178.20"), 24));
        ok("Netz: anderes Teilnetz", !Netz.gleiches(heim, java.net.InetAddress.getByName("192.168.179.50"), 24) && !Netz.gleiches(heim, spot, 24));
        ok("Netz: Rundruf", Netz.rundruf(spot, 24).getHostAddress().equals("10.20.30.255") && Netz.rundruf(heim, 22).getHostAddress().equals("192.168.179.255"));
        ok("Netz: Hotspot-Namen", Netz.hotspotName("wlan1") && Netz.hotspotName("ap0") && Netz.hotspotName("swlan0") && Netz.hotspotName("ap_br_wlan2") && Netz.hotspotName("softap0") && Netz.hotspotName("mlan1"));
        ok("Netz: Mobilfunk, VPN und USB sind kein Hotspot", !Netz.hotspotName("rmnet_data0") && !Netz.hotspotName("tun0") && !Netz.hotspotName("rndis0") && !Netz.hotspotName("lo") && !Netz.hotspotName("p2p0"));
        String r = "[{'tag_name':'v1.9.0','assets':[{'name':'A.apk','browser_download_url':'https://github.com/x/A9'}]},"
                + "{'tag_name':'v1.10.0','assets':[{'name':'A.apk','browser_download_url':'https://github.com/x/A10'}]},"
                + "{'tag_name':'v2.0.0','draft':true,'assets':[{'name':'A.apk','browser_download_url':'https://github.com/x/A20'}]},"
                + "{'tag_name':'v3.0.0','assets':[{'name':'B.apk','browser_download_url':'https://github.com/x/B'}]},"
                + "{'tag_name':'v4.0.0','assets':[{'name':'A.apk','browser_download_url':'http://boese.example/A'}]},{'tag_name':'test'}]";
        String[] neu = Releases.neueste(r.replace('\'', '"'), "A.apk");
        ok("Update: neueste passende Version", neu[0].equals("1.10.0") && neu[1].endsWith("/A10"));
        ok("Update: ohne Release keine Meldung", Releases.neueste("[]", "A.apk") == null);
        ok("Update: Versionen zahlenweise", Releases.vergleiche("1.2.0", "1.10.0") < 0 && Releases.vergleiche("1.1.0", "1.1.0") == 0);
        ok("Keine Suche in fremden Netzen", Suche.nachbarn(java.net.InetAddress.getByName("8.8.8.8")).isEmpty());
        s.close(); c.close();
    }
}
