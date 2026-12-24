package de.echowp.begleiter;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Oberfläche auf dem Haupthandy: Einrichtung, Filter, Test und Protokoll. */
public class SenderActivity extends Activity {
    private static final String[] REGELN = {"Nur wichtige Personen", "Alles durchlassen", "Nie (auch nicht zählen)"};
    private final Handler hand = new Handler();
    private Einstellungen ein;
    private TextView status, protokoll;
    private LinearLayout schritte, personen, apps;
    private String schrittStand = "", appStand = "";
    private final Runnable takt = new Runnable() {
        @Override
        public void run() {
            zeigen();
            hand.postDelayed(this, 1500);
        }
    };

    static boolean zugriff(Context c) {
        if (Build.VERSION.SDK_INT >= 27) {
            NotificationManager nm = (NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
            return nm.isNotificationListenerAccessGranted(MitleserService.name(c));
        }
        String s = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(c.getPackageName() + "/");
    }

    private boolean akkuFrei() {
        return ((PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName());
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ein = new Einstellungen(this);
        LinearLayout l = Ui.seite(this, "Echo Begleiter");

        LinearLayout k = Ui.karte(this);
        status = Ui.text(this, "", 18, Ui.HELL);
        k.addView(status);
        k.addView(Ui.knopf(this, "Testnachricht an Echo", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Sender.starten(SenderActivity.this).testen();
            }
        }), Ui.breit(this, 12));
        l.addView(k, Ui.breit(this, 4));

        Ui.abschnitt(l, "Einrichtung");
        schritte = spalte(l);

        Ui.abschnitt(l, "Wichtige Personen");
        Ui.hinweis(l, "Kommen immer durch, auch bei Fokus und nachts. Namen so eintragen, wie sie in der Benachrichtigung stehen. Ein Vorname genügt. Auch Gruppennamen gehen.");
        personen = spalte(l);
        l.addView(Ui.knopf(this, "Person oder Gruppe hinzufügen", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                personDialog();
            }
        }), Ui.breit(this, 8));

        Ui.abschnitt(l, "Apps");
        l.addView(schalter("Eingehende Anrufe anzeigen", ein.anrufe(), new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean an) {
                ein.anrufe(an);
                MitleserService.neuAuswerten();
            }
        }), Ui.breit(this, 4));
        Ui.hinweis(l, "Eine App erscheint hier, sobald sie eine Nachricht bekommen hat. Antippen ändert die Regel.");
        apps = spalte(l);

        Ui.abschnitt(l, "Laufzeit-Protokoll");
        Ui.hinweis(l, "Zeigt, ob das Handy den Dienst zwischendurch beendet hat. Enthält keine Namen und keine Texte.");
        protokoll = Ui.text(this, "", 13, Ui.HELL);
        protokoll.setTextIsSelectable(true);
        l.addView(protokoll, Ui.breit(this, 8));

        l.addView(Ui.knopf(this, "Rolle dieses Handys ändern", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(SenderActivity.this).setMessage("Rolle neu wählen? Die Kopplung wird dabei gelöscht.")
                        .setPositiveButton("Neu wählen", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                StartActivity.neuWaehlen(SenderActivity.this);
                            }
                        }).setNegativeButton("Abbrechen", null).show();
            }
        }), Ui.breit(this, 28));
        TextView v = Ui.text(this, "Version " + version(this), 13, Ui.GRAU);
        v.setGravity(Gravity.CENTER);
        l.addView(v, Ui.breit(this, 12));
        l.addView(Ui.knopf(this, "Nach Updates suchen", false, new View.OnClickListener() {
            @Override
            public void onClick(View k) {
                Updater.pruefen(SenderActivity.this, true);
            }
        }), Ui.breit(this, 12));
        zeigePersonen();
        if (b == null) Updater.pruefen(this, false);
    }

    static String version(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "?";
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Sender.starten(this).anstossen(false);
        SendeDienst.starten(this);
        Waechter.stellen(this);
        if (!MitleserService.verbunden() && zugriff(this)) android.service.notification.NotificationListenerService.requestRebind(MitleserService.name(this));
        takt.run();
    }

    @Override
    protected void onPause() {
        hand.removeCallbacks(takt);
        super.onPause();
    }

    private LinearLayout spalte(LinearLayout l) {
        LinearLayout s = new LinearLayout(this);
        s.setOrientation(LinearLayout.VERTICAL);
        l.addView(s, Ui.breit(this, 0));
        return s;
    }

    private Switch schalter(String t, boolean an, CompoundButton.OnCheckedChangeListener h) {
        Switch s = new Switch(this);
        s.setText(t);
        s.setTextSize(16);
        s.setTextColor(Ui.HELL);
        s.setMinHeight(Ui.dp(this, 48));
        s.setChecked(an);
        s.setOnCheckedChangeListener(h);
        return s;
    }

    private void zeigen() {
        Sender s = Sender.starten(this);
        status.setText((s.verbunden() ? "● " : "○ ") + s.status());
        status.setTextColor(s.verbunden() ? Ui.GRUEN : Ui.HELL);
        protokoll.setText(ein.protokoll());

        String neu = zugriff(this) + "|" + akkuFrei() + "|" + ein.gekoppelt() + "|" + ein.adresse() + "|" + mitteilungen();
        if (!neu.equals(schrittStand)) {
            schrittStand = neu;
            zeigeSchritte();
        }
        Map<String, Integer> r = ein.regeln();
        if (!r.toString().equals(appStand)) {
            appStand = r.toString();
            zeigeApps(r);
        }
    }

    private boolean mitteilungen() {
        return Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private void zeigeSchritte() {
        schritte.removeAllViews();
        schritt("1. Mit Echo koppeln", ein.gekoppelt(), "Code eingeben, der auf der Echo-Anzeige steht." + (ein.adresse().isEmpty() ? "" : " Feste Adresse: " + ein.adresse()), "Code eingeben", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                codeDialog();
            }
        });
        schritt("2. Benachrichtigungszugriff", zugriff(this), "„Echo Begleiter“ einschalten. Ist der Schalter grau: App-Infos öffnen, oben rechts auf die drei Punkte tippen, „Eingeschränkte Einstellungen zulassen“, dann noch einmal.", "Zugriff öffnen", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                oeffnen(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            }
        });
        schritte.addView(Ui.knopf(this, "App-Infos öffnen", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                oeffnen(appInfos());
            }
        }), Ui.breit(this, 8));
        schritt("3. Akku ohne Beschränkung", akkuFrei(), "Damit Android den Dienst nicht schlafen legt.", "Freigeben", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                oeffnen(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
            }
        });
        if (xiaomi()) {
            schritt("4. Autostart erlauben (Xiaomi, POCO)", null, "„Echo Begleiter“ in der Liste einschalten. Ob es klappt, zeigt das Laufzeit-Protokoll unten.", "Autostart öffnen", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    oeffnen(new Intent().setComponent(new ComponentName("com.miui.securitycenter",
                            "com.miui.permcenter.autostart.AutoStartManagementActivity")));
                }
            });
        }
        if (!mitteilungen()) {
            schritt("Eigene Mitteilung erlauben", false, "Android zeigt damit an, dass der Dienst läuft.", "Erlauben", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
                }
            });
        }
    }

    static boolean xiaomi() {
        String m = (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase(Locale.ROOT);
        return m.contains("xiaomi") || m.contains("poco") || m.contains("redmi");
    }

    private void schritt(String titel, Boolean fertig, String text, String knopf, View.OnClickListener k) {
        LinearLayout z = Ui.karte(this);
        z.addView(Ui.text(this, (fertig != null && fertig ? "✓ " : "") + titel, 17, fertig != null && fertig ? Ui.GRUEN : Ui.HELL));
        if (fertig == null || !fertig) z.addView(Ui.text(this, text, 14, Ui.GRAU), Ui.breit(this, 4));
        z.addView(Ui.knopf(this, fertig != null && fertig ? "Ändern" : knopf, false, k), Ui.breit(this, 10));
        schritte.addView(z, Ui.breit(this, 8));
    }

    private Intent appInfos() {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
    }

    private void oeffnen(Intent i) {
        try {
            startActivity(i);
        } catch (ActivityNotFoundException | SecurityException e) {
            startActivity(appInfos());
        }
    }

    private EditText feld(LinearLayout l, String hinweis, String wert, int typ) {
        EditText f = new EditText(this);
        f.setHint(hinweis);
        f.setText(wert);
        f.setInputType(typ);
        f.setSingleLine(true);
        l.addView(f, Ui.breit(this, 8));
        return f;
    }

    private LinearLayout dialogBereich() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(Ui.dp(this, 24), Ui.dp(this, 8), Ui.dp(this, 24), 0);
        return l;
    }

    private void codeDialog() {
        LinearLayout l = dialogBereich();
        final EditText code = feld(l, "Code, z. B. ABCD-EFGH-JKMN", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        final EditText adr = feld(l, "Adresse, steht unter dem Code (freiwillig)", ein.adresse(), InputType.TYPE_CLASS_PHONE);
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Mit Echo koppeln").setView(l)
                .setPositiveButton("Koppeln", null).setNegativeButton("Abbrechen", null).show();
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String a = adr.getText().toString().trim();
                if (!a.isEmpty() && !a.matches("\\d{1,3}(\\.\\d{1,3}){3}")) {
                    adr.setError("Zum Beispiel 192.168.178.50, sonst leer lassen");
                    return;
                }
                String e = code.getText().toString().trim();
                final String c = Schluessel.saeubern(e);
                if (e.isEmpty() && ein.schluessel() != null) {
                    ein.adresse(a);
                    Sender.starten(SenderActivity.this).anstossen(true);
                    d.dismiss();
                    return;
                }
                if (c.isEmpty()) {
                    code.setError("12 Zeichen, wie auf der Echo-Anzeige");
                    return;
                }
                ein.adresse(a);
                ein.letzteAdresse("");
                d.dismiss();
                new Thread() {
                    @Override
                    public void run() {
                        ein.kopplung(c, Schluessel.ausCode(c));
                        Sender.starten(SenderActivity.this).anstossen(true);
                    }
                }.start();
            }
        });
    }

    private void personDialog() {
        LinearLayout l = dialogBereich();
        final EditText f = feld(l, "Name", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        new AlertDialog.Builder(this).setTitle("Person oder Gruppe").setView(l)
                .setPositiveButton("Hinzufügen", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        String n = f.getText().toString().trim();
                        if (n.isEmpty()) return;
                        Set<String> s = ein.personen();
                        s.add(n);
                        speichern(s);
                    }
                }).setNegativeButton("Abbrechen", null).show();
    }

    private void speichern(Set<String> s) {
        ein.personen(s);
        zeigePersonen();
        MitleserService.neuAuswerten();
    }

    private void zeigePersonen() {
        personen.removeAllViews();
        for (final String n : ein.personen()) {
            zeile(personen, n, "Entfernen", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Set<String> s = ein.personen();
                    s.remove(n);
                    speichern(s);
                }
            });
        }
    }

    private void zeile(LinearLayout l, String links, String rechts, View.OnClickListener k) {
        LinearLayout z = new LinearLayout(this);
        z.setGravity(Gravity.CENTER_VERTICAL);
        z.setMinimumHeight(Ui.dp(this, 48));
        TextView a = Ui.text(this, links, 16, Ui.HELL), b = Ui.text(this, rechts, 14, Ui.GELB);
        z.addView(a, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        b.setGravity(Gravity.END);
        b.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), 0, Ui.dp(this, 12));
        z.addView(b);
        z.setOnClickListener(k);
        l.addView(z, Ui.breit(this, 0));
    }

    private void zeigeApps(final Map<String, Integer> regeln) {
        apps.removeAllViews();
        final Map<String, String> namen = new HashMap<String, String>();
        for (String p : regeln.keySet()) namen.put(p, MitleserService.appName(getPackageManager(), p));
        List<String> l = new ArrayList<String>(regeln.keySet());
        Collections.sort(l, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                return namen.get(a).compareToIgnoreCase(namen.get(b));
            }
        });
        for (final String p : l) {
            final int r = regeln.get(p);
            zeile(apps, namen.get(p), r == Filter.NIE ? "Nie" : r == Filter.ALLES ? "Alles" : "Nur Personen", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    new AlertDialog.Builder(SenderActivity.this).setTitle(namen.get(p))
                            .setSingleChoiceItems(REGELN, r, new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface d, int w) {
                                    ein.regel(p, w);
                                    d.dismiss();
                                    zeigen();
                                    MitleserService.neuAuswerten();
                                }
                            }).show();
                }
            });
        }
    }
}
