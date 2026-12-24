package de.echowp.begleiter;

import android.app.Notification;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Parcelable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Liest auf dem Haupthandy die Benachrichtigungen und gibt nur Erlaubtes an den Sender weiter. */
public class MitleserService extends NotificationListenerService {
    private static MitleserService aktiv;
    private HandlerThread thread;
    private Handler hand;
    private Map<String, Integer> regeln;
    private final Map<String, String> namen = new HashMap<String, String>();
    private final Runnable auswerten = new Runnable() {
        @Override
        public void run() {
            auswerten();
        }
    };

    static boolean verbunden() { return aktiv != null; }

    /** Nach Änderungen am Filter neu auswerten. */
    static void neuAuswerten() {
        MitleserService m = aktiv;
        if (m != null) m.bald();
    }

    static ComponentName name(android.content.Context c) {
        return new ComponentName(c, MitleserService.class);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        thread = new HandlerThread("echo-mitleser");
        thread.start();
        hand = new Handler(thread.getLooper());
    }

    @Override
    public void onDestroy() {
        aktiv = null;
        thread.quitSafely();
        super.onDestroy();
    }

    @Override
    public void onListenerConnected() {
        if (new Einstellungen(this).rolle() != Einstellungen.HAUPTHANDY) return;
        aktiv = this;
        Protokoll.schreiben(this, "Benachrichtigungszugriff aktiv");
        Sender.starten(this);
        SendeDienst.starten(this);
        Waechter.stellen(this);
        bald();
    }

    @Override
    public void onListenerDisconnected() {
        if (aktiv == null) return;
        aktiv = null;
        Protokoll.schreiben(this, "Benachrichtigungszugriff getrennt");
        requestRebind(name(this));
    }

    @Override
    public void onNotificationPosted(StatusBarNotification s) {
        if (aktiv == null || s.getPackageName().equals(getPackageName())) return;
        bald();
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification s) {
        if (aktiv != null) bald();
    }

    private void bald() {
        hand.removeCallbacks(auswerten);
        hand.postDelayed(auswerten, 250);
    }

    private void auswerten() {
        Einstellungen ein = new Einstellungen(this);
        if (ein.rolle() != Einstellungen.HAUPTHANDY) return;
        StatusBarNotification[] alle;
        try {
            alle = getActiveNotifications();
        } catch (RuntimeException e) {
            return; // Zugriff gerade entzogen
        }
        if (alle == null) return;
        regeln = ein.regeln();
        List<Filter.Roh> l = new ArrayList<Filter.Roh>();
        for (StatusBarNotification s : alle) {
            if (s == null || s.getPackageName().equals(getPackageName())) continue;
            try {
                Filter.Roh r = roh(s);
                l.add(r);
                if (Filter.istNachricht(r) && !regeln.containsKey(r.paket)) {
                    ein.regel(r.paket, Filter.PERSONEN);
                    regeln.put(r.paket, Filter.PERSONEN);
                }
            } catch (RuntimeException e) {
                // Fehlerhafte Benachrichtigung einer anderen App: überspringen
            }
        }
        Sender.starten(this).stand(Filter.anwenden(l, regeln, ein.personen(), ein.anrufe()));
    }

    private Filter.Roh roh(StatusBarNotification s) {
        Notification n = s.getNotification();
        Bundle x = n.extras;
        Filter.Roh r = new Filter.Roh();
        r.schluessel = s.getKey();
        r.paket = s.getPackageName();
        r.app = appName(r.paket);
        r.zeit = s.getPostTime();
        r.gruppe = n.getGroup() == null ? "" : n.getGroup();
        r.zusammenfassung = (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0;
        r.dauerhaft = s.isOngoing() || x.getInt(Notification.EXTRA_PROGRESS_MAX) > 0 || x.containsKey(Notification.EXTRA_MEDIA_SESSION);
        String k = n.category == null ? "" : n.category;
        r.system = k.equals(Notification.CATEGORY_SERVICE) || k.equals(Notification.CATEGORY_SYSTEM)
                || k.equals(Notification.CATEGORY_TRANSPORT) || k.equals(Notification.CATEGORY_PROGRESS)
                || k.equals(Notification.CATEGORY_STATUS) || k.equals(Notification.CATEGORY_NAVIGATION);
        // android.callType: 1 = eingehend, 2 = läuft, 3 = wird geprüft; ältere Apps nur am Vollbild erkennbar
        int typ = x.getInt("android.callType");
        r.anruf = k.equals(Notification.CATEGORY_CALL) && (typ == 1 || typ == 3 || (typ == 0 && n.fullScreenIntent != null));

        r.titel = text(x, Notification.EXTRA_TITLE);
        if (x.getBoolean("android.isGroupConversation") || (r.titel.isEmpty() && x.containsKey(Notification.EXTRA_CONVERSATION_TITLE))) {
            String t = text(x, Notification.EXTRA_CONVERSATION_TITLE);
            if (!t.isEmpty()) r.titel = t;
        }
        Parcelable[] m = x.getParcelableArray(Notification.EXTRA_MESSAGES);
        if (m != null && m.length > 0 && m[m.length - 1] instanceof Bundle) r.text = text((Bundle) m[m.length - 1], "text");
        if (r.text.isEmpty()) r.text = text(x, Notification.EXTRA_TEXT);
        if (r.text.isEmpty()) r.text = text(x, Notification.EXTRA_BIG_TEXT);
        return r;
    }

    private static String text(Bundle b, String k) {
        CharSequence c = b.getCharSequence(k);
        return c == null ? "" : c.toString().trim();
    }

    private String appName(String paket) {
        String n = namen.get(paket);
        if (n == null) {
            n = appName(getPackageManager(), paket);
            namen.put(paket, n);
        }
        return n;
    }

    static String appName(PackageManager pm, String paket) {
        try {
            return pm.getApplicationLabel(pm.getApplicationInfo(paket, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return paket;
        }
    }
}
