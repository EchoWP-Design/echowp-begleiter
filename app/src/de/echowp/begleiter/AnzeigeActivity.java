package de.echowp.begleiter;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.TimePicker;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Die Echo-Anzeige: Gesicht im Vollbild, aktuelle Nachricht, Fokus und Nachtuhr. */
public class AnzeigeActivity extends Activity implements Empfaenger.Horcher {
    private static final String[] BLICK = {"Schon wieder?", "Hier gibt es nichts zu scrollen.", "Ich sage Bescheid, wenn was ist.", "Wolltest du nicht weglegen?"};
    private static final String[] HALTUNG = {"Arme hoch", "Nach links", "Nach rechts", "Schultern kreisen"};
    private static final long HELL_KURZ = 30000, HELL_NACHRICHT = 120000;
    /** Überlebt das Drehen und kurzes Verlassen, wird aber nie gespeichert. */
    private static final Anzeige zustand = new Anzeige();

    private final Handler hand = new Handler(Looper.getMainLooper());
    private Einstellungen ein;
    private Empfaenger empfaenger;
    private boolean verbunden, sichtbar;
    private FrameLayout wurzel;
    private LinearLayout inhalt, sagen, leiste, oben;
    private GesichtView gesicht;
    private LinearLayout mitte, ziele, tasten;
    private SzeneView szene;
    private final ZielView[] zeilen = new ZielView[3];
    private TextView uhr, lage, wartet, wer, text, gelesen, abbruch, zieleText, bFokus, bZiele, bNacht;
    private Typeface pixel;
    private String hinweisWer, hinweisText;
    private int hinweisLaune, hinweisZubehoer, blick;
    private boolean zieleOffen;
    private long hinweisBis, hellBis;
    private Boolean nachtSoll;
    private float helligkeit = -2;
    private AlertDialog dialog;

    private final Runnable takt = new Runnable() {
        @Override
        public void run() {
            zeigen();
            long j = System.currentTimeMillis();
            hand.postDelayed(this, zustand.fokus(j) || hinweisBis > j || hellBis > j ? 500 : 1000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ein = new Einstellungen(this);
        pixel = Ui.pixel(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            getWindow().getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        bauen();
    }

    @Override
    protected void onStart() {
        super.onStart();
        sichtbar = true;
        hellBis = System.currentTimeMillis() + HELL_KURZ;
        if (ein.schluessel() == null) neuerCode();
        else lauschen();
        takt.run();
    }

    @Override
    protected void onStop() {
        sichtbar = false;
        hand.removeCallbacks(takt);
        if (empfaenger != null) empfaenger.beenden();
        empfaenger = null;
        verbunden = false;
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (dialog != null) dialog.dismiss();
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        bauen();
        zeigen();
    }

    @Override
    public void onWindowFocusChanged(boolean da) {
        super.onWindowFocusChanged(da);
        if (da) vollbild();
    }

    private void vollbild() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    private void neuerCode() {
        new Thread() {
            @Override
            public void run() {
                String c = Schluessel.neuerCode();
                ein.kopplung(c, Schluessel.ausCode(c));
                hand.post(new Runnable() {
                    @Override
                    public void run() {
                        lauschen();
                        zeigen();
                    }
                });
            }
        }.start();
    }

    private void lauschen() {
        if (empfaenger != null) empfaenger.beenden();
        verbunden = false;
        empfaenger = sichtbar ? new Empfaenger(this, ein.schluessel(), this) : null;
    }

    @Override
    public void stand(Nachricht.Stand s) {
        if (zustand.neuerStand(s, System.currentTimeMillis())) {
            hinweisBis = 0;
            zieleOffen = false;
            hellBis = System.currentTimeMillis() + HELL_NACHRICHT;
        }
        zeigen();
    }

    @Override
    public void handy(int amStueck, int heute) {
        long j = System.currentTimeMillis();
        int grenze = ein.streng();
        boolean war = zustand.streng(j, grenze);
        zustand.handy(amStueck, heute);
        // Nachrichten, Übungen und eine offene Zieleliste gehen vor; gemahnt wird dann mit der nächsten Meldung.
        if (zustand.aktuelle(j) != null || zustand.uebung() >= 0 || zieleOffen || zustand.nacht()) return;
        if (zustand.mahnen(j, grenze)) {
            hinweis("Handy weg!", zustand.fokus(j) && amStueck < grenze ? "Du wolltest dich konzentrieren."
                    : Handyzeit.dauer(amStueck) + " am Stück,\n" + Handyzeit.dauer(heute) + " heute.", GesichtView.STRENG, 15000);
        } else if (war && amStueck == 0) {
            hinweis("Danke!", "So ist es besser.", GesichtView.FROH, 5000);
        }
    }

    @Override
    public void verbindung(boolean da) {
        verbunden = da;
        if (!da) zustand.handy(0, zustand.handyHeute());
        if (da && !ein.gekoppelt()) {
            ein.gekoppelt(true);
            hinweis("Gekoppelt", "Leg dein Handy ruhig weg.", GesichtView.FROH, 8000);
        }
        zeigen();
    }

    /* ---------- Aufbau ---------- */

    private void bauen() {
        boolean quer = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        wurzel = new FrameLayout(this);
        wurzel.setBackgroundColor(Color.BLACK);
        inhalt = new LinearLayout(this);
        inhalt.setOrientation(LinearLayout.VERTICAL);
        inhalt.setPadding(dp(quer ? 40 : 24), dp(28), dp(quer ? 40 : 24), dp(24));
        wurzel.addView(inhalt, new FrameLayout.LayoutParams(-1, -1));
        wurzel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                antippen();
            }
        });

        oben = new LinearLayout(this);
        oben.setGravity(Gravity.CENTER_VERTICAL);
        uhr = Ui.text(this, "", 26, Ui.CREME);
        uhr.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        oben.addView(uhr, new LinearLayout.LayoutParams(0, -2, 1));
        wartet = Ui.text(this, "", 14, Ui.MATT);
        wartet.setPadding(dp(8), 0, dp(12), 0);
        oben.addView(wartet);
        lage = Ui.text(this, "", 14, Ui.MATT);
        oben.addView(lage);
        inhalt.addView(oben, new LinearLayout.LayoutParams(-1, dp(40)));

        mitte = new LinearLayout(this);
        mitte.setOrientation(quer ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        gesicht = new GesichtView(this);
        gesicht.setContentDescription("Echo");
        mitte.addView(gesicht, quer ? new LinearLayout.LayoutParams(0, -1, 1) : new LinearLayout.LayoutParams(-1, 0, 5));
        sagen = new LinearLayout(this);
        sagen.setOrientation(LinearLayout.VERTICAL);
        sagen.setGravity(Gravity.CENTER);
        wer = Ui.text(this, "", 18, 0xFFEB9B78);
        wer.setTypeface(pixel);
        wer.setGravity(Gravity.CENTER);
        sagen.addView(wer, new LinearLayout.LayoutParams(-1, -2));
        text = Ui.text(this, "", 24, Ui.CREME);
        text.setGravity(Gravity.CENTER);
        text.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        text.setMaxLines(6);
        text.setEllipsize(TextUtils.TruncateAt.END);
        sagen.addView(text, Ui.breit(this, 8));
        gelesen = pixelKnopf("Gelesen", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Nachricht n = zustand.aktuelle(System.currentTimeMillis());
                if (n != null) zustand.gelesen(n.id);
                else if (zustand.uebung() >= 0) {
                    geschafft(zustand.uebung());
                    return;
                }
                hellBis = System.currentTimeMillis() + HELL_KURZ;
                zeigen();
            }
        });
        faerben(gelesen, true);
        abbruch = pixelKnopf("Abbruch", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                zustand.uebungBeenden();
                hellBis = System.currentTimeMillis() + HELL_KURZ;
                zeigen();
            }
        });
        tasten = new LinearLayout(this);
        tasten.setGravity(Gravity.CENTER);
        tasten.addView(gelesen, new LinearLayout.LayoutParams(-2, dp(52)));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-2, dp(52));
        ap.leftMargin = dp(12);
        tasten.addView(abbruch, ap);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-2, -2);
        gp.topMargin = dp(16);
        sagen.addView(tasten, gp);
        mitte.addView(sagen, quer ? new LinearLayout.LayoutParams(0, -1, 1.1f) : new LinearLayout.LayoutParams(-1, 0, 4));
        inhalt.addView(mitte, new LinearLayout.LayoutParams(-1, 0, 1));
        zieleBauen(quer);

        leiste = new LinearLayout(this);
        bFokus = pixelKnopf("Fokus", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fokusTippen();
            }
        });
        bZiele = pixelKnopf("Ziele", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                zieleOffen = !zieleOffen;
                hinweisBis = 0;
                hellBis = System.currentTimeMillis() + HELL_KURZ;
                zeigen();
            }
        });
        bNacht = pixelKnopf("Nacht", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                zustand.nacht(!zustand.nacht());
                hinweisBis = 0;
                hellBis = System.currentTimeMillis() + (zustand.nacht() ? 5000 : HELL_KURZ);
                zeigen();
            }
        });
        TextView mehr = pixelKnopf("Mehr", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mehr();
            }
        });
        for (TextView k : new TextView[] {bFokus, bZiele, bNacht, mehr}) {
            k.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(52), 1);
            lp.setMargins(dp(4), 0, dp(4), 0);
            leiste.addView(k, lp);
        }
        inhalt.addView(leiste, new LinearLayout.LayoutParams(-1, -2));
        SzeneView hinten = new SzeneView(this, null);
        wurzel.addView(hinten, 0, new FrameLayout.LayoutParams(-1, -1));
        szene = new SzeneView(this, hinten);
        wurzel.addView(szene, new FrameLayout.LayoutParams(-1, -1));
        setContentView(wurzel);
        vollbild();
    }

    private void zieleBauen(boolean quer) {
        ziele = new LinearLayout(this);
        ziele.setOrientation(LinearLayout.VERTICAL);
        ziele.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < zeilen.length; i++) {
            final int art = i;
            zeilen[i] = new ZielView(this, i, pixel);
            zeilen[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    zielTippen(art);
                }
            });
            zeilen[i].setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    Gewohnheit g = ein.gewohnheit(art);
                    g.weniger(Gewohnheit.tag(System.currentTimeMillis()), menge(art));
                    ein.gewohnheit(art, g);
                    hellBis = System.currentTimeMillis() + HELL_KURZ;
                    zeigen();
                    return true;
                }
            });
            LinearLayout.LayoutParams p = quer ? new LinearLayout.LayoutParams(-1, 0, 1) : new LinearLayout.LayoutParams(-1, dp(112));
            p.bottomMargin = dp(quer ? 6 : 14);
            ziele.addView(zeilen[i], p);
        }
        zieleText = Ui.text(this, "", 14, Ui.MATT);
        zieleText.setGravity(Gravity.CENTER);
        ziele.addView(zieleText, new LinearLayout.LayoutParams(-1, -2));
        ziele.setPadding(dp(4), 0, dp(4), dp(quer ? 6 : 0));
        inhalt.addView(ziele, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }

    private TextView pixelKnopf(String t, View.OnClickListener k) {
        TextView v = Ui.text(this, t, 16, Ui.CREME);
        v.setTypeface(pixel);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(18), 0, dp(18), 0);
        v.setSingleLine(true);
        v.setOnClickListener(k);
        faerben(v, false);
        return v;
    }

    private void faerben(TextView v, boolean an) {
        if (Boolean.valueOf(an).equals(v.getTag())) return;
        v.setTag(an);
        GradientDrawable g = new GradientDrawable();
        g.setColor(an ? Ui.ORANGE : 0xFF1B1715);
        g.setStroke(dp(2), an ? Ui.ORANGE : 0xFF5A473D);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), g, null));
        v.setTextColor(an ? 0xFF120F0E : Ui.CREME);
    }

    /* ---------- Bedienung ---------- */

    private void hinweis(String w, String t, int laune, long ms) {
        long j = System.currentTimeMillis();
        szene.leeren();
        hinweisWer = w;
        hinweisText = t;
        hinweisLaune = laune;
        hinweisZubehoer = GesichtView.OHNE;
        zieleOffen = false;
        hinweisBis = j + ms;
        hellBis = Math.max(hellBis, j + ms);
        zeigen();
    }

    private void antippen() {
        long j = System.currentTimeMillis();
        boolean dunkel = hellBis <= j;
        hellBis = j + HELL_KURZ;
        if (ein.gekoppelt()) Updater.pruefen(this, false); // jetzt schaut jemand hin; ein Dialog stört sonst die ruhige Anzeige
        // Der erste Tipp weckt nur auf, der zweite nervt Echo.
        if (!dunkel && zustand.aktuelle(j) == null && zustand.uebung() < 0 && hinweisBis <= j && !zieleOffen && ein.gekoppelt()) hinweis("Echo", BLICK[blick++ % BLICK.length], GesichtView.GENERVT, 3500);
        zeigen();
    }

    /** So oft am Tag muss die Gewohnheit erledigt werden: Gläser zählen einzeln, eine Übung genügt. */
    private int menge(int art) {
        return art == Gewohnheit.WASSER ? ein.ziel(art) : 1;
    }

    private void zielTippen(int art) {
        if (art == Gewohnheit.WASSER) {
            geschafft(art);
            return;
        }
        zieleOffen = false;
        hinweisBis = 0;
        long j = System.currentTimeMillis();
        zustand.uebungStarten(art, j, ein.ziel(art));
        hellBis = j + HELL_KURZ;
        zeigen();
    }

    /** Ein Glas getrunken oder eine Übung beendet: zählen und feiern. */
    private void geschafft(int art) {
        long heute = Gewohnheit.tag(System.currentTimeMillis());
        int ziel = menge(art);
        Gewohnheit g = ein.gewohnheit(art);
        float vorher = Math.min(1, g.menge(heute) / (float) ziel);
        boolean erreicht = g.mehr(heute, ziel);
        ein.gewohnheit(art, g);
        zustand.uebungBeenden();
        String serie = "Serie: " + Gewohnheit.tage(g.serie(heute)) + (g.serie(heute) > 1 && g.serie(heute) == g.beste() ? ", Rekord!" : "");
        if (art == Gewohnheit.WASSER) {
            long ms = erreicht ? 8000 : 5500;
            hinweis(erreicht ? "Ziel erreicht!" : "Wasser", erreicht ? serie : "Glas " + g.menge(heute) + " von " + ziel, GesichtView.FROH, ms);
            hinweisZubehoer = GesichtView.TAUCHEN;
            szene.wasser(vorher, Math.min(1, g.menge(heute) / (float) ziel), ms);
        } else {
            hinweis(art == Gewohnheit.DEHNEN ? "Gut gedehnt!" : "Gut gelesen!", serie, GesichtView.FROH, 6000);
        }
        if (erreicht) szene.konfetti();
        zeigen();
    }

    private void fokusTippen() {
        if (zustand.fokus(System.currentTimeMillis())) {
            zustand.fokusBeenden();
            hinweis("Fokus beendet", "Alles Wartende kommt jetzt.", GesichtView.NORMAL, 3000);
            return;
        }
        final int[] min = {15, 25, 50, 120};
        zeigeDialog(new AlertDialog.Builder(this).setTitle("Fokus: nur wichtige Personen und Anrufe")
                .setItems(new String[] {"15 Minuten", "25 Minuten", "50 Minuten", "2 Stunden"}, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        zustand.fokusStarten(System.currentTimeMillis(), min[w]);
                        hinweisBis = 0;
                        zeigen();
                    }
                }));
    }

    private void zeigeDialog(AlertDialog.Builder b) {
        hellBis = System.currentTimeMillis() + HELL_KURZ;
        dialog = b.show();
    }

    private static String uhrzeit(int minute) {
        return String.format(Locale.GERMANY, "%02d:%02d", minute / 60, minute % 60);
    }

    private void mehr() {
        final boolean auto = ein.nachtAutomatik();
        final int streng = ein.streng();
        zeigeDialog(new AlertDialog.Builder(this).setTitle("Echo Begleiter " + SenderActivity.version(this)).setItems(new String[] {
                "Kopplungscode zeigen", "Tagesziele ändern", "Strenger Blick: " + (streng == 0 ? "aus" : "ab " + streng + " Minuten"), "Nachtuhr automatisch: " + (auto ? "an" : "aus"),
                "Nacht beginnt um " + uhrzeit(ein.nachtVon()), "Nacht endet um " + uhrzeit(ein.nachtBis()),
                "Neuen Code erzeugen", "Nach Updates suchen", "Rolle dieses Handys ändern"}, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        if (w == 0) codeZeigen();
                        else if (w == 1) tagesziele();
                        else if (w == 2) strengWaehlen();
                        else if (w == 3) {
                            ein.nachtAutomatik(!auto);
                            nachtSoll = null;
                            mehr();
                        } else if (w == 4 || w == 5) zeitWaehlen(w == 4);
                        else if (w == 7) Updater.pruefen(AnzeigeActivity.this, true);
                        else sicher(w == 6);
                    }
                }));
    }

    private void tagesziele() {
        zeigeDialog(new AlertDialog.Builder(this).setTitle("Tagesziele").setItems(new String[] {
                "Wasser: " + zielText(Gewohnheit.WASSER, ein.ziel(0)), "Dehnen: " + zielText(Gewohnheit.DEHNEN, ein.ziel(1)),
                "Lesen: " + zielText(Gewohnheit.LESEN, ein.ziel(2))}, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, final int art) {
                        final int[] wahl = Gewohnheit.AUSWAHL[art];
                        String[] t = new String[wahl.length];
                        for (int i = 0; i < t.length; i++) t[i] = zielText(art, wahl[i]);
                        zeigeDialog(new AlertDialog.Builder(AnzeigeActivity.this).setTitle(Gewohnheit.NAMEN[art] + " am Tag").setItems(t, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface x, int w) {
                                ein.ziel(art, wahl[w]);
                                tagesziele();
                            }
                        }));
                    }
                }).setPositiveButton("Fertig", null));
    }

    private static String zielText(int art, int n) {
        return n + (art == Gewohnheit.WASSER ? " Gläser" : n == 1 ? " Minute" : " Minuten");
    }

    private void strengWaehlen() {
        final int[] min = {10, 20, 30, 45, 60, 0};
        zeigeDialog(new AlertDialog.Builder(this).setTitle("Echo schaut streng, wenn das Haupthandy so lange am Stück benutzt wird")
                .setItems(new String[] {"10 Minuten", "20 Minuten", "30 Minuten", "45 Minuten", "60 Minuten", "Aus"}, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        ein.streng(min[w]);
                    }
                }));
    }

    private void codeZeigen() {
        if (ein.code().isEmpty()) return;
        zeigeDialog(new AlertDialog.Builder(this).setTitle(Schluessel.lesbar(ein.code()))
                .setMessage("Diesen Code auf dem Haupthandy eingeben.\nAdresse dieses Handys: " + Empfaenger.eigeneAdresse())
                .setPositiveButton("Zu", null));
    }

    private void zeitWaehlen(final boolean von) {
        int m = von ? ein.nachtVon() : ein.nachtBis();
        dialog = new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            @Override
            public void onTimeSet(TimePicker p, int h, int min) {
                ein.nachtZeit(von, h * 60 + min);
                nachtSoll = null;
            }
        }, m / 60, m % 60, true);
        dialog.show();
    }

    private void sicher(final boolean code) {
        zeigeDialog(new AlertDialog.Builder(this).setMessage("Die jetzige Kopplung wird dabei gelöscht.")
                .setPositiveButton(code ? "Neuer Code" : "Rolle ändern", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        zustand.neuerStand(new Nachricht.Stand(), 0);
                        if (code) neuerCode();
                        else StartActivity.neuWaehlen(AnzeigeActivity.this);
                    }
                }).setNegativeButton("Abbrechen", null));
    }

    /* ---------- Anzeige ---------- */

    private void nachtAutomatik() {
        if (!ein.nachtAutomatik()) return;
        Calendar k = Calendar.getInstance();
        boolean soll = Anzeige.imZeitraum(k.get(Calendar.HOUR_OF_DAY) * 60 + k.get(Calendar.MINUTE), ein.nachtVon(), ein.nachtBis());
        // Nur beim Wechsel eingreifen, damit der Knopf „Nacht“ dazwischen gilt.
        if (nachtSoll == null || nachtSoll != soll) zustand.nacht(soll);
        nachtSoll = soll;
    }

    void zeigen() {
        long j = System.currentTimeMillis();
        nachtAutomatik();
        if (zustand.fokusAbgelaufen(j)) {
            int n = zustand.offen(j);
            hinweis("Fokus geschafft", n == 0 ? "Nichts verpasst." : n == 1 ? "Eine Nachricht hat gewartet." : n + " Nachrichten haben gewartet.", GesichtView.FROH, 10000);
            return;
        }
        int fertig = zustand.uebung();
        if (zustand.uebungAbgelaufen(j)) {
            geschafft(fertig);
            return;
        }
        int uebung = zustand.uebung();
        if (hinweisBis <= j) szene.leeren(); // Wasser und Konfetti gehören zum Hinweis
        String zeit = new SimpleDateFormat("HH:mm", Locale.GERMANY).format(new Date(j));
        // Beim Dehnen schaut man zu, deshalb bleibt es hell. Beim Lesen darf Echo nach einer Weile dunkler werden.
        boolean hell = hellBis > j || uebung == Gewohnheit.DEHNEN;
        if (!hell) zieleOffen = false;
        int z = zustand.zustand(j), w = zustand.warten(j);
        Nachricht n = zustand.aktuelle(j);
        boolean koppeln = !ein.gekoppelt();
        boolean ruhig = !hell && !koppeln;

        uhr.setText(zeit);
        wartet.setText(w == 0 ? "" : w == 1 ? "1 wartet" : w + " warten");
        lage.setText(verbunden ? "● Handy" : "○ kein Handy");
        lage.setTextColor(verbunden ? Ui.MATT : 0xFFEB9B78);
        faerben(bFokus, zustand.fokus(j));
        faerben(bNacht, zustand.nacht());
        gesicht.wartet(w > 0);
        gesicht.nurAugen(ruhig);
        tasten.setVisibility(View.GONE);
        abbruch.setVisibility(View.GONE);
        faerben(bZiele, zieleOffen);
        boolean liste = zieleOffen && !koppeln;
        mitte.setVisibility(liste ? View.GONE : View.VISIBLE);
        ziele.setVisibility(liste ? View.VISIBLE : View.GONE);
        if (liste) zieleZeigen(j);
        int zubehoer = GesichtView.OHNE, haltung = 0;

        if (koppeln) {
            String c = ein.code();
            sage(GesichtView.NORMAL, "Kopplungscode", c.isEmpty() ? "…" : Schluessel.lesbar(c) + "\n" + Empfaenger.eigeneAdresse(), 28);
            wer.setText("Code am Haupthandy eingeben");
        } else if (hinweisBis > j) {
            sage(hinweisLaune, hinweisWer, hinweisText, 24);
            zubehoer = hinweisZubehoer;
        } else if (n != null) {
            int mehr = zustand.offen(j) - 1;
            sage(n.wichtig ? GesichtView.FROH : GesichtView.STAUNT, n.von, n.text.isEmpty() ? n.app : n.text, n.text.length() > 90 ? 20 : 26);
            gelesen.setText(mehr > 0 ? "Gelesen (+" + mehr + ")" : "Gelesen");
            tasten.setVisibility(View.VISIBLE);
        } else if (uebung >= 0) {
            if (uebung == Gewohnheit.DEHNEN) {
                haltung = (int) (Math.min(0.999f, zustand.uebungAnteil(j)) * 8) % 4;
                sage(GesichtView.FROH, HALTUNG[haltung], zustand.uebungRest(j), 60);
                zubehoer = GesichtView.STRECKEN;
            } else {
                sage(GesichtView.NORMAL, ruhig ? "" : "Lesezeit", zustand.uebungRest(j), 60);
                zubehoer = GesichtView.BUCH;
            }
            gelesen.setText("Fertig");
            abbruch.setVisibility(View.VISIBLE);
            tasten.setVisibility(ruhig ? View.GONE : View.VISIBLE);
        } else if (z == Anzeige.FOKUS) {
            sage(GesichtView.FOKUS, "Fokus", zustand.fokusRest(j), 60);
        } else if (z == Anzeige.NACHT) {
            sage(GesichtView.SCHLAEFT, hell ? "Gute Nacht" : "", zeit, 76);
        } else if (ruhig) {
            sage(zustand.streng(j, ein.streng()) ? GesichtView.STRENG : GesichtView.NORMAL, "", zeit, 60);
        } else {
            sage(GesichtView.NORMAL, "Alles ruhig", verbunden ? ruheText(j) : "Ich warte auf dein Handy.", 24);
        }
        gesicht.zubehoer(zubehoer, haltung);
        int matt = ruhig ? 0xFF8C7B70 : Ui.CREME;
        text.setTextColor(zustand.nacht() && !hell && n == null ? 0xFF6E4A3A : matt);
        // Im Ruhemodus verschwindet alles, was sonst stundenlang an derselben Stelle leuchtet.
        oben.setVisibility(ruhig ? View.INVISIBLE : View.VISIBLE);
        leiste.setVisibility(ruhig || koppeln ? View.INVISIBLE : View.VISIBLE);
        gelesen.setAlpha(hell ? 1 : 0.6f);
        schonen(j, ruhig, hell || koppeln, n != null);
    }

    /** Jede Minute etwas anderes: ein offenes Tagesziel oder der alte Rat. */
    private String ruheText(long j) {
        long heute = Gewohnheit.tag(j);
        int i = (int) (j / 60000 % 4);
        if (i == 3 || ein.gewohnheit(i).fertig(heute)) return "Leg das Handy ruhig weg.";
        if (i == Gewohnheit.DEHNEN) return "Kurz dehnen?";
        if (i == Gewohnheit.LESEN) return "Lust auf ein paar Seiten?";
        int n = Math.max(1, ein.ziel(i) - ein.gewohnheit(i).menge(heute));
        return n == 1 ? "Noch ein Glas Wasser." : "Noch " + n + " Gläser Wasser.";
    }

    private void zieleZeigen(long j) {
        long heute = Gewohnheit.tag(j);
        for (int i = 0; i < zeilen.length; i++) {
            Gewohnheit g = ein.gewohnheit(i);
            boolean fertig = g.fertig(heute);
            String klein = i == Gewohnheit.WASSER ? g.menge(heute) + " von " + zielText(i, ein.ziel(i)).replace("Gläser", "Gläsern")
                    : fertig ? "geschafft" : zielText(i, ein.ziel(i)) + ", antippen startet";
            if (g.beste() > g.serie(heute)) klein += " · Rekord " + g.beste();
            zeilen[i].zeigen(g.menge(heute), menge(i), fertig, g.serie(heute), klein);
        }
        int h = zustand.handyHeute();
        zieleText.setText((h > 0 ? "Handy heute: " + Handyzeit.dauer(h) + "\n" : "") + "Vertippt? Lange drücken nimmt eins zurück.");
    }

    private void sage(int laune, String w, String t, float groesse) {
        gesicht.laune(laune);
        wer.setText(w);
        wer.setVisibility(w.isEmpty() ? View.GONE : View.VISIBLE);
        text.setText(t);
        text.setTextSize(groesse);
    }

    /** Einbrennschutz: alles wandert minütlich, im Ruhemodus weiter und kleiner; dazu wird abgedunkelt. */
    private void schonen(long j, boolean ruhig, boolean hell, boolean nachricht) {
        float[] l = Anzeige.lage(j);
        float m = !ruhig ? 1f : nachricht ? 0.8f : 0.6f;
        float w = nachricht ? 0.08f : 0.16f;
        float x = ruhig ? wurzel.getWidth() * w : dp(10), y = ruhig ? wurzel.getHeight() * w : dp(10);
        inhalt.setScaleX(m);
        inhalt.setScaleY(m);
        inhalt.setTranslationX(Math.round(l[0] * x));
        inhalt.setTranslationY(Math.round(l[1] * y));
        float h = zustand.nacht() ? (hell ? 0.15f : nachricht ? 0.05f : 0.01f)
                : hell ? WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE : nachricht ? 0.2f : 0.08f;
        if (h != helligkeit) {
            helligkeit = h;
            WindowManager.LayoutParams p = getWindow().getAttributes();
            p.screenBrightness = h;
            getWindow().setAttributes(p);
        }
    }
}
