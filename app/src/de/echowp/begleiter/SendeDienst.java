package de.echowp.begleiter;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/** Vordergrunddienst auf dem Haupthandy, damit Android den Sender nicht beendet. */
public class SendeDienst extends Service {
    static void starten(Context c) {
        try {
            c.startForegroundService(new Intent(c, SendeDienst.class));
        } catch (RuntimeException e) {
            // Android erlaubt den Start gerade nicht (App im Hintergrund, Akku nicht freigegeben).
            // Der Sender läuft trotzdem im Mitleser weiter; der Wächter versucht es erneut.
        }
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        NotificationChannel k = new NotificationChannel("dienst", "Verbindung zu Echo", NotificationManager.IMPORTANCE_MIN);
        k.setShowBadge(false);
        nm.createNotificationChannel(k);
        PendingIntent auf = PendingIntent.getActivity(this, 0, new Intent(this, StartActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "dienst").setSmallIcon(R.drawable.ic_stat_echo)
                .setContentTitle("Echo passt auf").setContentText("Wichtige Nachrichten gehen an deine Echo-Anzeige.")
                .setContentIntent(auf).setOngoing(true).build();
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
            else startForeground(1, n);
        } catch (RuntimeException e) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (new Einstellungen(this).rolle() != Einstellungen.HAUPTHANDY) {
            stopSelf();
            return START_NOT_STICKY;
        }
        Sender.starten(this);
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }
}
