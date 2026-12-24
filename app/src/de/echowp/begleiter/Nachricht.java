package de.echowp.begleiter;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Eine Nachricht auf dem Weg zu Echo. Lebt nur im Arbeitsspeicher. */
final class Nachricht {
    String id = "";
    String app = "";
    String von = "";
    String text = "";
    long zeit;
    boolean wichtig;

    /** Kompletter Stand: alles, was gerade durchdarf, und die Zahl der zurückgehaltenen Nachrichten. */
    static final class Stand {
        final List<Nachricht> nachrichten = new ArrayList<Nachricht>();
        int warten;
    }

    static JSONObject packen(Stand s) throws JSONException {
        JSONArray a = new JSONArray();
        for (Nachricht n : s.nachrichten) {
            a.put(new JSONObject().put("id", n.id).put("app", n.app).put("von", n.von)
                    .put("text", n.text).put("zeit", n.zeit).put("w", n.wichtig));
        }
        return Kanal.typ("stand").put("warten", s.warten).put("n", a);
    }

    static Stand auspacken(JSONObject o) {
        Stand s = new Stand();
        s.warten = Math.max(0, o.optInt("warten"));
        JSONArray a = o.optJSONArray("n");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject j = a.optJSONObject(i);
            if (j == null) continue;
            Nachricht n = new Nachricht();
            n.id = j.optString("id");
            n.app = j.optString("app");
            n.von = j.optString("von");
            n.text = j.optString("text");
            n.zeit = j.optLong("zeit");
            n.wichtig = j.optBoolean("w");
            s.nachrichten.add(n);
        }
        return s;
    }
}
