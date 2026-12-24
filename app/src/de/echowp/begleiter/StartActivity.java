package de.echowp.begleiter;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

/** Beim ersten Start: Welche Rolle hat dieses Handy? Danach geht es gleich weiter. */
public class StartActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int r = new Einstellungen(this).rolle();
        if (r == Einstellungen.KEINE && !kannMitlesen()) {
            r = Einstellungen.ANZEIGE;
            new Einstellungen(this).rolle(r);
        }
        if (r != Einstellungen.KEINE) {
            weiter(r);
            return;
        }
        LinearLayout l = Ui.seite(this, "Echo Begleiter");
        l.addView(Ui.text(this, "Welche Aufgabe hat dieses Handy?", 18, Ui.HELL), Ui.breit(this, 8));
        rolle(l, "Hier wohnt Echo", "Dieses Handy steht auf dem Tisch und zeigt Echo mit den wichtigen Nachrichten.",
                "Als Echo-Anzeige nutzen", Einstellungen.ANZEIGE);
        rolle(l, "Hier kommen Nachrichten an", "Dieses Handy bleibt liegen. Es liest die Benachrichtigungen, filtert sie und schickt nur Wichtiges an Echo.",
                "Als Haupthandy nutzen", Einstellungen.HAUPTHANDY);
        Ui.hinweis(l, "Beide Handys müssen im selben WLAN sein. Nachrichten gehen verschlüsselt und direkt von Handy zu Handy, ohne Cloud, und werden nirgends gespeichert.");
    }

    /** Echo-Anzeige.apk hat keinen Benachrichtigungszugriff und damit nur eine Rolle. */
    private boolean kannMitlesen() {
        try {
            getPackageManager().getServiceInfo(MitleserService.name(this), 0);
            return true;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private void rolle(LinearLayout l, String titel, String text, String knopf, final int rolle) {
        LinearLayout k = Ui.karte(this);
        k.addView(Ui.text(this, titel, 20, Ui.GELB));
        k.addView(Ui.text(this, text, 15, Ui.HELL), Ui.breit(this, 6));
        k.addView(Ui.knopf(this, knopf, true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new Einstellungen(StartActivity.this).rolle(rolle);
                weiter(rolle);
            }
        }), Ui.breit(this, 14));
        l.addView(k, Ui.breit(this, 16));
    }

    private void weiter(int rolle) {
        startActivity(new Intent(this, rolle == Einstellungen.ANZEIGE ? AnzeigeActivity.class : SenderActivity.class));
        finish();
    }

    /** Rolle zurücksetzen und Auswahl zeigen. Die Kopplung geht dabei verloren. */
    static void neuWaehlen(Activity a) {
        Einstellungen e = new Einstellungen(a);
        e.kopplung("", new byte[0]);
        e.rolle(Einstellungen.KEINE);
        a.stopService(new Intent(a, SendeDienst.class));
        a.startActivity(new Intent(a, StartActivity.class));
        a.finish();
    }
}
