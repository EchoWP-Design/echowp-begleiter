package de.echowp.begleiter;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

import org.json.JSONException;

/**
 * Update-Hinweis wie bei EchoWP-Newsflash und EchoPhysio: höchstens einmal am Tag die neueste Version
 * aus den GitHub-Releases lesen und fragen. Die APK lädt der Browser; die App installiert bewusst nichts selbst
 * (die Berechtigung „Andere Apps installieren“ macht sie für Play Protect verdächtig).
 * Die APK mit Benachrichtigungszugriff sperrt Play Protect aus dem Browser, deshalb zeigt sie den Weg über den PC.
 */
final class Updater {
    private static final String REPO = "EchoWP-Design/echowp-begleiter";
    private static final String API = "https://api.github.com/repos/" + REPO + "/releases?per_page=10";
    static final String ANLEITUNG = "https://github.com/" + REPO + "/blob/main/docs/Anleitung.md#updates";
    private static final long TAG = 24L * 60 * 60 * 1000;
    /** Ein vergessener Dialog darf auf der Anzeige nicht einbrennen. */
    private static final long DIALOG_ZU = 60000;

    private Updater() { }

    /** Hat diese APK den Benachrichtigungszugriff im Manifest? Echo-Anzeige.apk hat ihn nicht. */
    static boolean kannMitlesen(Context c) {
        try {
            c.getPackageManager().getServiceInfo(MitleserService.name(c), 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** @param manuell sofort prüfen und immer eine Rückmeldung geben, sonst still und höchstens einmal am Tag */
    static void pruefen(final Activity a, final boolean manuell) {
        final SharedPreferences p = a.getSharedPreferences("updater", Context.MODE_PRIVATE);
        long her = System.currentTimeMillis() - p.getLong("zuletzt", 0);
        if (!manuell && her >= 0 && her < TAG) return;
        p.edit().putLong("zuletzt", System.currentTimeMillis()).apply();
        if (manuell) Toast.makeText(a, "Suche nach Updates …", Toast.LENGTH_SHORT).show();
        final boolean mitlesen = kannMitlesen(a);
        final String hier = SenderActivity.version(a);
        new Thread("echo-update") {
            @Override
            public void run() {
                String[] neu = null;
                String meldung = null;
                try {
                    neu = Releases.neueste(laden(), mitlesen ? "Echo-Begleiter.apk" : "Echo-Anzeige.apk");
                    if (neu == null || Releases.vergleiche(neu[0], hier) <= 0) {
                        neu = null;
                        meldung = "Du hast die neueste Version (" + hier + ").";
                    }
                } catch (IOException | JSONException | RuntimeException e) {
                    meldung = "GitHub ist gerade nicht erreichbar. Bitte später noch einmal versuchen.";
                }
                final String[] n = neu;
                final String m = meldung;
                a.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (a.isFinishing() || a.isDestroyed()) return;
                        if (n != null) zeigen(a, n, hier, mitlesen);
                        else if (manuell) Toast.makeText(a, m, Toast.LENGTH_LONG).show();
                    }
                });
            }
        }.start();
    }

    static void zeigen(final Activity a, String[] neu, String hier, boolean mitlesen) {
        final String link = mitlesen ? ANLEITUNG : neu[1];
        String wie = mitlesen
                ? "Google Play Protect sperrt diese App, wenn sie aus dem Browser kommt. Das Update geht deshalb vom PC aus mit drei Befehlen."
                : "Tippe auf „Herunterladen“, öffne danach die geladene Datei und bestätige „Aktualisieren“.";
        final AlertDialog d = new AlertDialog.Builder(a).setTitle("Neue Version verfügbar")
                .setMessage("Version " + neu[0] + " ist da (installiert: " + hier + ").\n\n" + wie + " Kopplung und Einstellungen bleiben erhalten.")
                .setPositiveButton(mitlesen ? "Anleitung öffnen" : "Herunterladen", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface x, int w) {
                        try {
                            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link)));
                        } catch (ActivityNotFoundException e) {
                            Toast.makeText(a, "Kein Browser gefunden.", Toast.LENGTH_LONG).show();
                        }
                    }
                }).setNegativeButton("Später", null).show();
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                if (d.isShowing() && !a.isDestroyed()) d.dismiss();
            }
        }, DIALOG_ZU);
    }

    private static String laden() throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(API).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("User-Agent", "Echo-Begleiter-Updater");
        try {
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            InputStream in = c.getInputStream();
            ByteArrayOutputStream aus = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) aus.write(b, 0, n);
            return aus.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }
}
