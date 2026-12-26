package de.echowp.begleiter;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.*;
import android.os.*;
import android.service.notification.*;
import android.view.View;
import java.io.*;
import java.net.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;

/** Beide Rollen im simulierten Android (Robolectric), mit echten Verbindungen und Bildern in target/bild. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "w412dp-h915dp-port-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class GeraeteTest {
    static void bild(Activity a, String n) throws Exception {
        shadowOf(Looper.getMainLooper()).idle();
        View v = a.getWindow().getDecorView();
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        new File("target/bild").mkdirs();
        try (FileOutputStream o = new FileOutputStream("target/bild/" + n + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
    static void warte(String was, java.util.function.BooleanSupplier s) throws Exception {
        for (int i = 0; i < 150; i++) { shadowOf(Looper.getMainLooper()).idle(); if (s.getAsBoolean()) return; Thread.sleep(50); }
        fail("Nicht passiert: " + was);
    }
    static Object feld(Object o, String n) { try { java.lang.reflect.Field f = o.getClass().getDeclaredField(n); f.setAccessible(true); return f.get(o); } catch (Exception e) { throw new RuntimeException(e); } }
    static void setze(Object o, String n, Object v) throws Exception { java.lang.reflect.Field f = o.getClass().getDeclaredField(n); f.setAccessible(true); f.set(o, v); }
    static String text(Object a, String n) { return ((android.widget.TextView) feld(a, n)).getText().toString(); }

    static Nachricht.Stand stand(int w, String... p) {
        Nachricht.Stand s = new Nachricht.Stand(); s.warten = w;
        for (int i = 0; i + 1 < p.length; i += 2) { Nachricht n = new Nachricht(); n.id = p[i] + p[i + 1]; n.von = p[i]; n.text = p[i + 1]; n.app = "Chat"; n.wichtig = i == 0; s.nachrichten.add(n); }
        return s;
    }

    static void lauf(MitleserService m) { shadowOf(((Handler) feld(m, "hand")).getLooper()).idleFor(java.time.Duration.ofMillis(300)); }

    void anzeige(String art) throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Einstellungen e = new Einstellungen(c);
        e.rolle(Einstellungen.ANZEIGE);
        e.nachtAutomatik(false);
        ActivityController<AnzeigeActivity> k = Robolectric.buildActivity(AnzeigeActivity.class).setup();
        AnzeigeActivity a = k.get();
        warte("Code da", () -> !e.code().isEmpty() && feld(a, "empfaenger") != null);
        warte("Code sichtbar", () -> text(a, "text").equals(Schluessel.lesbar(e.code()) + "\n" + Empfaenger.eigeneAdresse()));
        bild(a, art + "-1-koppeln");
        Kanal kanal = null;
        for (int i = 0; i < 60 && kanal == null; i++) { try { kanal = Kanal.verbinden(new Socket("127.0.0.1", Kanal.PORT), e.schluessel()); } catch (ConnectException x) { Thread.sleep(50); } }
        warte("verbunden", () -> e.gekoppelt());
        assertEquals("Adresse des Haupthandys gemerkt", "127.0.0.1", e.letzteAdresse());
        bild(a, art + "-2-gekoppelt");
        kanal.senden(Nachricht.packen(stand(3, "Anna", "Bin gut angekommen! Bringst du noch Brot mit?", "Chef", "Besprechung um 15:30")));
        assertEquals("ok", kanal.lesen().optString("t"));
        warte("Nachricht", () -> text(a, "wer").equals("Anna"));
        bild(a, art + "-3-nachricht");
        ((View) feld(a, "gelesen")).performClick();
        assertEquals("Chef", text(a, "wer"));
        setze(a, "hellBis", 0L);
        ((Runnable) feld(a, "takt")).run();
        assertEquals("Chef", text(a, "wer"));
        bild(a, art + "-3b-nachricht-gedimmt");
        setze(a, "hellBis", System.currentTimeMillis() + 60000);
        kanal.senden(Nachricht.packen(stand(3))); kanal.lesen();
        warte("weg", () -> text(a, "wer").equals("Alles ruhig"));
        bild(a, art + "-4-ruhig");
        ((View) feld(a, "wurzel")).performClick();
        bild(a, art + "-5-genervt");
        setze(a, "hinweisBis", 0L);
        Anzeige z = (Anzeige) feld(a, "zustand");
        z.fokusStarten(System.currentTimeMillis(), 25);
        ((Runnable) feld(a, "takt")).run();
        bild(a, art + "-6-fokus");
        z.fokusBeenden();
        setze(a, "hellBis", 0L);
        ((Runnable) feld(a, "takt")).run();
        assertEquals(0.08f, a.getWindow().getAttributes().screenBrightness, 0.001f);
        bild(a, art + "-7-ruhemodus");
        z.nacht(true);
        ((Runnable) feld(a, "takt")).run();
        assertEquals(0.01f, a.getWindow().getAttributes().screenBrightness, 0.001f);
        bild(a, art + "-8-nacht");
        z.nacht(false);
        kanal.close();
        warte("getrennt gemerkt", () -> text(a, "lage").contains("kein"));
        k.pause().stop().destroy();
    }

    @Test public void hochkant() throws Exception { anzeige("hoch"); }

    @Test @Config(qualifiers = "w915dp-h412dp-land-420dpi") public void quer() throws Exception { anzeige("quer"); }

    @Test public void start() throws Exception {
        bild(Robolectric.buildActivity(StartActivity.class).setup().get(), "start");
    }

    /** Echo-Anzeige.apk: ohne Mitleser geht es ohne Rollenwahl gleich zur Anzeige. */
    @Test public void nurAnzeige() {
        Context c = RuntimeEnvironment.getApplication();
        shadowOf(c.getPackageManager()).removeService(MitleserService.name(c));
        StartActivity a = Robolectric.buildActivity(StartActivity.class).setup().get();
        assertEquals(AnzeigeActivity.class.getName(), shadowOf(a).getNextStartedActivity().getComponent().getClassName());
        assertEquals(Einstellungen.ANZEIGE, new Einstellungen(c).rolle());
    }

    /** Weg ohne Android-Network wie beim eigenen Hotspot: Suche per Rundruf, dann Handschlag; eine Adresse aus einem anderen Netz stört nicht. */
    @Test public void hotspotWeg() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Einstellungen e = new Einstellungen(c);
        byte[] key = Schluessel.ausCode("ABCDEFGHJKMN");
        e.adresse("192.168.178.50");
        boolean[] da = {false};
        Empfaenger echo = new Empfaenger(c, key, new Empfaenger.Horcher() {
            @Override public void stand(Nachricht.Stand s) { }
            @Override public void verbindung(boolean v) { da[0] |= v; }
        });
        try {
            Class<?> wk = Class.forName("de.echowp.begleiter.Sender$Weg");
            java.lang.reflect.Constructor<?> neu = wk.getDeclaredConstructor(android.net.Network.class, java.net.InetAddress.class, int.class);
            neu.setAccessible(true);
            Object weg = neu.newInstance(null, java.net.InetAddress.getByName("127.0.0.1"), 8);
            java.lang.reflect.Constructor<Sender> sk = Sender.class.getDeclaredConstructor(Context.class);
            sk.setAccessible(true);
            java.lang.reflect.Method v = Sender.class.getDeclaredMethod("verbinden", wk, byte[].class, boolean.class);
            v.setAccessible(true);
            Kanal k = (Kanal) v.invoke(sk.newInstance(c), weg, key, false);
            warte("Echo sieht das Handy", () -> da[0]);
            assertEquals("127.0.0.1", e.letzteAdresse());
            k.close();
        } finally {
            echo.beenden();
        }
    }

    /** Rückweg: Die Anzeige ruft beim Haupthandy an und bekommt den Stand, obwohl dieses sie nicht erreicht. */
    @Test public void rueckweg() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        byte[] key = Schluessel.ausCode("ABCDEFGHJKMN");
        java.lang.reflect.Constructor<Sender> sk = Sender.class.getDeclaredConstructor(Context.class);
        sk.setAccessible(true);
        Sender s = sk.newInstance(c);
        java.lang.reflect.Field wach = Sender.class.getDeclaredField("wach");
        wach.setAccessible(true);
        wach.set(s, ((android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE)).newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "echo:test"));
        Einstellungen e = new Einstellungen(c);
        e.rolle(Einstellungen.HAUPTHANDY);
        e.kopplung("ABCDEFGHJKMN", key);
        java.lang.reflect.Method annehmen = Sender.class.getDeclaredMethod("empfangen", Socket.class);
        annehmen.setAccessible(true);
        java.lang.reflect.Method schleife = Sender.class.getDeclaredMethod("schleife");
        schleife.setAccessible(true);
        ServerSocket ss = new ServerSocket(0, 5, java.net.InetAddress.getLoopbackAddress());
        boolean[] da = {false};
        Nachricht.Stand[] stand = {null};
        Empfaenger echo = new Empfaenger(c, key, new Empfaenger.Horcher() {
            @Override public void stand(Nachricht.Stand x) { stand[0] = x; }
            @Override public void verbindung(boolean v) { da[0] = v; }
        });
        Thread a = new Thread(() -> { try { annehmen.invoke(s, ss.accept()); } catch (Exception x) { throw new RuntimeException(x); } });
        Thread b = new Thread(() -> { try { schleife.invoke(s); } catch (Exception x) { throw new RuntimeException(x); } });
        Thread r = new Thread(() -> echo.anrufen(null, (InetSocketAddress) ss.getLocalSocketAddress()));
        for (Thread t : new Thread[] {a, b, r}) { t.setDaemon(true); t.start(); }
        try {
            warte("Echo ist verbunden und hat den Stand", () -> da[0] && stand[0] != null);
            warte("Haupthandy ist verbunden", s::verbunden);
            assertTrue(s.status(), s.status().startsWith("Verbunden"));
        } finally {
            echo.beenden();
            b.interrupt();
            ss.close();
        }
    }

    /** Update-Hinweis: Anzeige lädt direkt, Haupthandy öffnet die Anleitung; ein vergessener Dialog geht von selbst zu. */
    @Test public void updateHinweis() throws Exception {
        for (boolean mitlesen : new boolean[] {false, true}) {
            Activity a = Robolectric.buildActivity(Activity.class).setup().get();
            Updater.zeigen(a, new String[] {"9.0.0", "https://github.com/x/Echo-Anzeige.apk"}, "1.1.0", mitlesen);
            android.app.AlertDialog d = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
            assertTrue(d.isShowing());
            d.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
            shadowOf(android.os.Looper.getMainLooper()).idle();
            assertEquals(mitlesen ? Updater.ANLEITUNG : "https://github.com/x/Echo-Anzeige.apk", shadowOf(a).getNextStartedActivity().getDataString());
            Updater.zeigen(a, new String[] {"9.0.0", "x"}, "1.1.0", mitlesen);
            d = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
            shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(61));
            assertFalse(d.isShowing());
        }
    }

    static Notification.Builder nb(Context c, String t, String x) { return new Notification.Builder(c, "x").setSmallIcon(1).setContentTitle(t).setContentText(x); }
    static StatusBarNotification sbn(String p, int id, Notification n) { return new StatusBarNotification(p, p, id, null, 1000 + id, 0, 0, n, android.os.Process.myUserHandle(), System.currentTimeMillis()); }

    /** Haupthandy ganz: Benachrichtigung -> Filter -> Sender -> verschlüsselter Kanal -> Gegenstelle. */
    @Test public void haupthandy() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Einstellungen e = new Einstellungen(c);
        e.rolle(Einstellungen.HAUPTHANDY);
        e.adresse("127.0.0.1");
        byte[] key = Schluessel.ausCode("ABCDEFGHJKMN");
        e.kopplung("ABCDEFGHJKMN", key);
        e.personen(new TreeSet<>(Arrays.asList("Anna")));
        ServerSocket ss = new ServerSocket(); ss.setReuseAddress(true); ss.bind(new InetSocketAddress(Kanal.PORT));
        ss.setSoTimeout(15000);

        ServiceController<MitleserService> sc = Robolectric.buildService(MitleserService.class).create();
        MitleserService m = sc.get();
        ShadowNotificationListenerService sm = org.robolectric.shadow.api.Shadow.extract(m);
        sm.addActiveNotification(sbn("com.chat", 1, nb(c, "Anna", "Hallo Papa").build()));
        sm.addActiveNotification(sbn("com.chat", 2, nb(c, "Bernd", "Hi").build()));
        sm.addActiveNotification(sbn("com.musik", 3, nb(c, "Lied", "Band").setOngoing(true).build()));
        Person p = new Person.Builder().setName("Anna").build();
        sm.addActiveNotification(sbn("com.chat", 4, new Notification.Builder(c, "x").setSmallIcon(1).setStyle(
                new Notification.MessagingStyle(new Person.Builder().setName("Ich").build()).setConversationTitle("Klettergruppe").setGroupConversation(true)
                        .addMessage("Samstag?", 1, p)).build()));
        m.onListenerConnected(); lauf(m);
        for (ConnectivityManager.NetworkCallback cb : shadowOf((ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE)).getNetworkCallbacks()) cb.onAvailable(ShadowNetwork.newInstance(7));
        Kanal k = Kanal.annehmen(ss.accept(), key);
        k.wartezeit(10000);
        Nachricht.Stand s = null;
        for (int i = 0; i < 5; i++) { org.json.JSONObject o = k.lesen(); k.senden(Kanal.typ("ok")); if (o.optString("t").equals("stand")) { s = Nachricht.auspacken(o); if (!s.nachrichten.isEmpty()) break; } }
        assertEquals(1, s.nachrichten.size());
        assertEquals("Hallo Papa", s.nachrichten.get(0).text);
        assertEquals("Bernd und die Gruppe warten", 2, s.warten);
        // Regel ändern wirkt sofort
        e.regel("com.chat", Filter.ALLES);
        MitleserService.neuAuswerten(); lauf(m);
        s = Nachricht.auspacken(k.lesen()); k.senden(Kanal.typ("ok"));
        assertEquals(3, s.nachrichten.size());
        boolean gruppe = false;
        for (Nachricht n : s.nachrichten) gruppe |= n.von.equals("Klettergruppe") && n.text.equals("Samstag?");
        assertTrue(gruppe);
        // Abbruch: Sender verbindet sich selbst neu und schickt den ganzen Stand noch einmal
        k.close();
        MitleserService.neuAuswerten(); lauf(m);
        k = Kanal.annehmen(ss.accept(), key);
        s = Nachricht.auspacken(k.lesen()); k.senden(Kanal.typ("ok"));
        assertEquals(3, s.nachrichten.size());

        ActivityController<SenderActivity> ac = Robolectric.buildActivity(SenderActivity.class).setup();
        SenderActivity a = ac.get();
        k.wartezeit(5000);
        warte("Status", () -> text(a, "status").contains("Verbunden") );
        bild(a, "sender-1");
        android.widget.ScrollView sv = (android.widget.ScrollView) ((View) feld(a, "apps")).getParent().getParent();
        sv.scrollTo(0, 2100); bild(a, "sender-2");
        assertFalse(e.protokoll().contains("Anna"));
        System.out.println(e.protokoll());
        ServiceController<SendeDienst> d = Robolectric.buildService(SendeDienst.class).create().startCommand(0, 1);
        assertNotNull(shadowOf(d.get()).getLastForegroundNotification());
        ss.close(); k.close();
    }

    @Test public void waechterUndRolle() {
        Context c = RuntimeEnvironment.getApplication();
        new Waechter().onReceive(c, new Intent(Intent.ACTION_BOOT_COMPLETED));
        assertNull(shadowOf((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).getNextScheduledAlarm());
    }
}
