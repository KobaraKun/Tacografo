package es.tacografo.descansos;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
        String w = dias(c, t).worn(LocalDate.now(), t, ZoneId.systemDefault());
        if (x.equals(Store.prefs(c).getString("salidas", "")) && w.equals(Store.prefs(c).getString("llevas", ""))) return;
        Store.prefs(c).edit().putString("salidas", x).putString("llevas", w).commit();
        Sync.settings(c);
    }

    /** La salida puesta a mano en Hoy, si es la de un turno, se apunta en el: asi sale igual en el widget, en Turnos y en la hoja. */
    static void adopt(Context c) {
        SharedPreferences p = Store.prefs(c);
        long at = p.getLong("salida", 0);
        if (at == 0 || !p.getString("salidaRuta", "").isEmpty() || local(at).toLocalDate().isBefore(LocalDate.now())) return;
        Turnos t = load(c);
        if (!t.move(local(at))) return;
        p.edit().remove("salida").remove("salidaPuesta").remove("salidaRuta").commit();
        save(c, t);
        Sync.settings(c);
    }

    /** Con cada aviso o cambio de actividad: las salidas avanzan con los dias y el widget va detras. */
    static void refresh(Context c) {
        adopt(c);
        publish(c, load(c));
        Widget.update(c);
        Coche.apply(c);
        Ask.check(c);
        Modo.check(c);
        Copias.check(c);
        remind(c);
        Resumen.check(c);
    }

    /** Cuando se acaba el cuadrante, un aviso sin sonido para leer el nuevo. Uno por cuadrante, de dia y nunca conduciendo. */
    private static void remind(Context c) {
        SharedPreferences p = Store.prefs(c);
        if (p.getBoolean("familia", false) || ("," + p.getString("estiloOculto", "") + ",").contains(",cuadrante,")) return;
        Turnos t = load(c);
        LocalDate last = t.last(), today = LocalDate.now();
        int h = LocalDateTime.now().getHour();
        if (last == null || last.isAfter(today.plusDays(4)) || last.isBefore(today.minusDays(10)) || h < 10 || h >= 21 || last.toString().equals(p.getString("cuadranteAviso", ""))) return;
        Engine.Status s = Engine.compute(Store.real(c), System.currentTimeMillis(), ZoneId.systemDefault());
        if (!s.empty && s.act == Engine.DRIVE) return;
        p.edit().putString("cuadranteAviso", last.toString()).commit();
        String day = CuadranteActivity.LONG.format(last);
        Alerts.manager(c).notify(12, Alerts.base(c, Alerts.CH_NOW).setContentTitle("¿Tienes el cuadrante nuevo?")
                .setContentText((last.isBefore(today) ? "El tuyo acabó el " : "El tuyo acaba el ") + day + ". Toca para leer la foto.")
                .setContentIntent(android.app.PendingIntent.getActivity(c, 56, new android.content.Intent(c, CuadranteActivity.class), android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true).build());
    }

    // ---- Lo de cada dia: vehiculo, horas extra y nota

    static Dias dias(Context c, Turnos t) {
        SharedPreferences p = Store.prefs(c);
        return Dias.parse(p.getString("dias", ""), p.getString("vehiculos", ""), trucks(c), t, ZoneId.systemDefault());
    }

    static void save(Context c, Dias d) {
        Store.prefs(c).edit().putString("dias", d.days()).putString("vehiculos", d.own()).commit();
        publish(c, load(c));
        Ask.done(c);
    }

    /** Lo que lleva ese dia. Con furgon o camion cambian los botones y las cuentas, tambien en el reloj. */
    static void choose(Context c, LocalDate day, String plate, boolean van) {
        Turnos t = load(c);
        Dias d = dias(c, t);
        d.fix(day, plate);
        save(c, d);
        if (t.drive(day, van)) save(c, t);
    }

    /** Coge otro vehiculo a mitad de jornada: el de antes se queda con sus horas. */
    static void change(Context c, LocalDate day, String plate, boolean van, long at) {
        Turnos t = load(c);
        Dias d = dias(c, t);
        d.change(day, plate, Dias.minutes(day, local(at)));
        save(c, d);
        if (t.drive(day, van)) save(c, t);
    }

    /** Inicio y fin de la jornada de ese dia, en minutos; Dias.NO lo que no se sabe. */
    static int[] shift(Context c, Turnos t, LocalDate day) {
        long now = System.currentTimeMillis();
        java.util.List<Engine.Ev> l = Store.real(c);
        for (Engine.Block b : Engine.blocks(l, Engine.compute(l, now, ZoneId.systemDefault()), now))
            if (b.gap == null && t.day(local(b.from)).equals(day)) return new int[]{Dias.minutes(day, local(b.from)), b.open ? Dias.NO : Dias.minutes(day, local(b.to))};
        Turnos.Shift s = t.on(day);
        LocalDateTime at = s == null || s.free ? null : t.start(s);
        return new int[]{at == null ? Dias.NO : Dias.minutes(day, at), Dias.NO};
    }

    static java.time.LocalDateTime local(long ms) { return java.time.Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDateTime(); }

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
        java.util.List<Card.Vehicle> fresh = new java.util.ArrayList<>();
        for (Card.Vehicle v : in) {
            Card.Vehicle old = m.put(v.first, v);
            if (old == null || old.last != v.last) fresh.add(v);
        }
        StringBuilder b = new StringBuilder();
        for (Card.Vehicle v : m.values()) b.append(v.first).append('|').append(v.last).append('|').append(v.plate.replace('|', ' ')).append('\n');
        Store.prefs(c).edit().putString("camiones", b.toString()).commit();
        Turnos t = load(c);
        Dias d = dias(c, t);
        boolean changed = d.read(fresh, t, ZoneId.systemDefault());
        save(c, d);
        if (changed) save(c, t);
    }

    private Agenda() { }
}
