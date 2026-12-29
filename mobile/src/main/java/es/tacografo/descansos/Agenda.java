package es.tacografo.descansos;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;
import java.time.ZoneId;

/** Guarda el cuadrante en el movil y saca de el las proximas salidas, que tambien van al reloj. */
final class Agenda {
    static Turnos load(Context c) {
        SharedPreferences p = Store.prefs(c);
        return Turnos.parse(p.getString("turnos", ""), p.getString("servicios", ""));
    }

    static String name(Context c) { return Store.prefs(c).getString("nombre", ""); }
    static void setName(Context c, String s) { Store.prefs(c).edit().putString("nombre", s.trim()).commit(); }

    static void save(Context c, Turnos t) {
        Store.prefs(c).edit().putString("turnos", t.days()).putString("servicios", t.services()).commit();
        publish(c, t);
        Alerts.schedule(c);
    }

    private static void publish(Context c, Turnos t) {
        String x = t.exits(LocalDate.now(), ZoneId.systemDefault());
        if (x.equals(Store.prefs(c).getString("salidas", ""))) return;
        Store.prefs(c).edit().putString("salidas", x).commit();
        Sync.settings(c);
    }

    /** Con cada aviso o cambio de actividad: las salidas avanzan con los dias y el widget va detras. */
    static void refresh(Context c) {
        if (!Store.prefs(c).getString("turnos", "").isEmpty()) publish(c, load(c));
        Widget.update(c);
    }

    private Agenda() { }
}
