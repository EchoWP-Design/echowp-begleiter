package de.echowp.begleiter;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Liest die Liste der GitHub-Releases. Ohne Android-Klassen, damit testbar. */
final class Releases {
    private static final Pattern TAG = Pattern.compile("^v(\\d{1,4}\\.\\d{1,4}\\.\\d{1,4})$");

    private Releases() { }

    /** Vergleicht Versionen wie 1.2.0 und 1.10.1 zahlenweise: negativ, 0 oder positiv. */
    static int vergleiche(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < 3; i++) {
            int p = Integer.parseInt(x[i]), q = Integer.parseInt(y[i]);
            if (p != q) return p < q ? -1 : 1;
        }
        return 0;
    }

    /** Neueste Version, die diese APK enthält: {Version, Link}, oder null. */
    static String[] neueste(String json, String apk) throws JSONException {
        JSONArray l = new JSONArray(json);
        String[] best = null;
        for (int i = 0; i < l.length(); i++) {
            JSONObject r = l.getJSONObject(i);
            if (r.optBoolean("draft") || r.optBoolean("prerelease")) continue;
            Matcher m = TAG.matcher(r.optString("tag_name"));
            JSONArray dateien = r.optJSONArray("assets");
            if (!m.matches() || dateien == null) continue;
            for (int k = 0; k < dateien.length(); k++) {
                JSONObject d = dateien.getJSONObject(k);
                String link = d.optString("browser_download_url");
                if (!apk.equals(d.optString("name")) || !link.startsWith("https://github.com/")) continue;
                if (best == null || vergleiche(m.group(1), best[0]) > 0) best = new String[] {m.group(1), link};
            }
        }
        return best;
    }
}
