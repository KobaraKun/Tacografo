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

    /** Cambia entre furgon y camion solo el dia de esa salida. */
    static void swapVan(Context c, Store.Exit e) {
        Turnos t = load(c);
        java.time.LocalDateTime at = java.time.Instant.ofEpochMilli(e.at).atZone(ZoneId.systemDefault()).toLocalDateTime();
        for (int i = 0; i < 2; i++) {
            Turnos.Shift s = t.on(at.toLocalDate().plusDays(i));
            if (s == null || s.free || !(e.untimed ? i == 0 : at.equals(t.start(s)))) continue;
            s.van = e.van == 1 ? 0 : 1;
            t.days.put(s.date, s);
            s.expected = false;
            save(c, t);
            return;
        }
    }

    // ---- Camiones que apunta la tarjeta: "desde|hasta|matricula"

    static java.util.List<Card.Vehicle> trucks(Context c) {
        java.util.List<Card.Vehicle> l = new java.util.ArrayList<>();
        for (String x : Store.prefs(c).getString("camiones", "").split("\n")) {
            String[] p = x.split("\\|", 3);
            if (p.length == 3) l.add(new Card.Vehicle(Long.parseLong(p[0]), Long.parseLong(p[1]), p[2]));
        }
        return l;
    }

    static void addTrucks(Context c, java.util.List<Card.Vehicle> in) {
        java.util.TreeMap<Long, Card.Vehicle> m = new java.util.TreeMap<>();
        for (Card.Vehicle v : trucks(c)) if (v.last > System.currentTimeMillis() - Store.KEEP) m.put(v.first, v);
        for (Card.Vehicle v : in) m.put(v.first, v);
        StringBuilder b = new StringBuilder();
        for (Card.Vehicle v : m.values()) b.append(v.first).append('|').append(v.last).append('|').append(v.plate.replace('|', ' ')).append('\n');
        Store.prefs(c).edit().putString("camiones", b.toString()).commit();
    }

    private Agenda() { }
}
