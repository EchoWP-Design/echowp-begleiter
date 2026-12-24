package de.echowp.begleiter;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.service.notification.NotificationListenerService;

/** Schaut nach Neustart, Update und etwa alle 15 Minuten nach, ob Mitleser und Sender noch leben. */
public class Waechter extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (new Einstellungen(c).rolle() != Einstellungen.HAUPTHANDY) return;
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) Protokoll.schreiben(c, "Handy neu gestartet");
        Sender.starten(c).anstossen(false);
        SendeDienst.starten(c);
        if (!MitleserService.verbunden() && SenderActivity.zugriff(c)) NotificationListenerService.requestRebind(MitleserService.name(c));
        stellen(c);
    }

    static void stellen(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent p = PendingIntent.getBroadcast(c, 0, new Intent(c, Waechter.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + 15 * 60000, p);
    }
}
