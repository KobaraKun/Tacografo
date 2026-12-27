package es.tacografo.descansos;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;

/** Guarda la lista de actividades. Movil y reloj tienen la suya y gana la modificada mas tarde. */
final class Store {
    static final long KEEP = 35L * 24 * Engine.H;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("estado", Context.MODE_PRIVATE); }
    static long version(Context c) { return prefs(c).getLong("v", 0); }
    static String raw(Context c) { return prefs(c).getString("s", ""); }
    static List<Engine.Ev> load(Context c) { return Engine.decode(raw(c)); }

    static synchronized void save(Context c, List<Engine.Ev> list) {
        List<Engine.Ev> l = Engine.normalize(list), kept = new ArrayList<>();
        long cut = System.currentTimeMillis() - KEEP;
        for (int i = 0; i < l.size(); i++)
            if (i == l.size() - 1 || l.get(i + 1).start > cut) kept.add(l.get(i));
        long v = Math.max(System.currentTimeMillis(), version(c) + 1);
        prefs(c).edit().putString("s", Engine.encode(kept)).putLong("v", v).commit();
        Alerts.schedule(c);
        Sync.push(c);
    }

    static synchronized void acceptRemote(Context c, String s, long v) {
        if (s == null || v <= version(c)) return;
        prefs(c).edit().putString("s", s).putLong("v", v).commit();
        Alerts.schedule(c);
    }

    /** Cambia de actividad ahora. Si el cambio anterior fue hace menos de 1 min, lo corrige. */
    static void switchTo(Context c, int type) {
        List<Engine.Ev> l = load(c);
        long now = System.currentTimeMillis();
        if (!l.isEmpty()) {
            Engine.Ev last = l.get(l.size() - 1);
            if (last.type == type) return;
            if (now - last.start < Engine.MIN) { l.remove(l.size() - 1); now = last.start; }
        }
        l.add(new Engine.Ev(type, now));
        save(c, l);
    }

    private Store() { }
}
