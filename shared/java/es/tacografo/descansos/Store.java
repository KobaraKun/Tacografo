package es.tacografo.descansos;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;

/** Guarda la lista de actividades. Movil y reloj tienen la suya y gana la modificada mas tarde. */
final class Store {
    static final long KEEP = Engine.KEEP;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("estado", Context.MODE_PRIVATE); }
    static long version(Context c) { return prefs(c).getLong("v", 0); }
    static String raw(Context c) { return prefs(c).getString("s", ""); }
    /** Datos reales: avisos, reloj y actualizaciones usan siempre estos. */
    static List<Engine.Ev> real(Context c) { return Engine.decode(raw(c)); }

    // Modo prueba: otra lista y un reloj que se puede adelantar. Nunca toca los datos reales.
    private static SharedPreferences trial(Context c) { return c.getSharedPreferences("prueba", Context.MODE_PRIVATE); }
    static boolean testing(Context c) { return trial(c).getBoolean("on", false); }
    static void setTesting(Context c, boolean on) { Alerts.hush(c); trial(c).edit().clear().putBoolean("on", on).commit(); }
    static void advance(Context c, long ms) { trial(c).edit().putLong("off", trial(c).getLong("off", 0) + ms).commit(); }

    /** Lo que se ve en pantalla: datos y hora de prueba o reales. */
    static long now(Context c) { return System.currentTimeMillis() + (testing(c) ? trial(c).getLong("off", 0) : 0); }
    static List<Engine.Ev> load(Context c) { return testing(c) ? Engine.decode(trial(c).getString("s", "")) : real(c); }
    static String stamp(Context c) { return (testing(c) ? "p" + trial(c).getLong("v", 0) : "r" + version(c)) + settled(c, testing(c))
            + (testing(c) ? trial(c) : prefs(c)).getLong("callado", -1)
            + "/" + (testing(c) ? trial(c) : prefs(c)).getLong("salida", 0) + exitName(c, testing(c))
            + prefs(c).getString("salidas", "").hashCode() + prefs(c).getString("llevas", "").hashCode(); }

    /** Descanso largo: el que empezo a esa hora no hace sonar nada. */
    static boolean quiet(Context c, long rest, boolean trial) { return (trial ? trial(c) : prefs(c)).getLong("callado", -1) == rest; }
    static void setQuiet(Context c, long rest) {
        (testing(c) ? trial(c) : prefs(c)).edit().putLong("callado", rest).commit();
        Alerts.hush(c);
        Alerts.schedule(c);
        Sync.settings(c);
    }

    /** Descansos reducidos que el conductor da por compensados (hora de inicio). */
    static java.util.Set<Long> settled(Context c, boolean trial) {
        java.util.Set<Long> r = new java.util.TreeSet<>();
        for (String x : (trial ? trial(c) : prefs(c)).getString("compensados", "").split(","))
            if (!x.isEmpty()) r.add(Long.parseLong(x));
        return r;
    }
    static void settle(Context c, long rest) {
        java.util.Set<Long> r = settled(c, testing(c));
        r.add(rest);
        StringBuilder b = new StringBuilder();
        for (long x : r) b.append(x).append(',');
        (testing(c) ? trial(c) : prefs(c)).edit().putString("compensados", b.toString()).commit();
        Alerts.schedule(c);
        Sync.settings(c);
    }

    // ---- Mis rutas: nombre y hora de salida, y la proxima salida elegida.

    static final class Route {
        final String name; final int minute;
        Route(String name, int minute) { this.name = name; this.minute = minute; }
        String time() { return String.format(java.util.Locale.ROOT, "%02d:%02d", minute / 60, minute % 60); }
    }

    static List<Route> routes(Context c) {
        List<Route> r = new ArrayList<>();
        for (String x : prefs(c).getString("rutas", "").split("\n")) {
            int i = x.indexOf(' ');
            if (i > 0) r.add(new Route(x.substring(i + 1), Integer.parseInt(x.substring(0, i))));
        }
        return r;
    }
    static void setRoutes(Context c, List<Route> l) {
        l.sort((a, b) -> a.minute != b.minute ? a.minute - b.minute : a.name.compareToIgnoreCase(b.name));
        StringBuilder b = new StringBuilder();
        for (Route r : l) b.append(r.minute).append(' ').append(r.name.replace('\n', ' ')).append('\n');
        prefs(c).edit().putString("rutas", b.toString()).commit();
    }

    /** at 0: aun no se sabe. */
    static void setExit(Context c, long at, String name) {
        (testing(c) ? trial(c) : prefs(c)).edit().putLong("salida", at).putLong("salidaPuesta", now(c)).putString("salidaRuta", name).commit();
        Alerts.schedule(c);
        Sync.settings(c);
    }
    static String exitName(Context c, boolean trial) { return (trial ? trial(c) : prefs(c)).getString("salidaRuta", ""); }

    /** La salida elegida, mientras no haya empezado otra jornada despues de elegirla. */
    static long exit(Context c, Engine.Status s, boolean trial) {
        SharedPreferences p = trial ? trial(c) : prefs(c);
        long at = p.getLong("salida", 0);
        return at > 0 && (s.empty || s.dayStart <= p.getLong("salidaPuesta", 0)) ? at : 0;
    }

    /** La proxima salida: la elegida a mano y, si no, la del cuadrante. */
    static final class Exit {
        long at; String name = "", route = "";
        /** Sin hora puesta (at es el inicio del dia), supuesta por el giro de las rutas, sacada del cuadrante. */
        boolean untimed, expected, auto;
        /** 0: camion; 1: furgon, sin tacografo; 2: suele ser furgon, pero ese dia va con camion. */
        int van;
    }

    /** null si no se sabe. En el reloj, "salidas" llega del movil. */
    static Exit next(Context c, Engine.Status s, long now, boolean trial) {
        long chosen = exit(c, s, trial);
        Exit e = new Exit();
        if (chosen <= now) {
            java.time.ZoneId z = java.time.ZoneId.systemDefault();
            boolean open = !s.empty && s.dayStart >= 0;
            // Lo que empieza hasta 5 h despues de abrir la jornada es esta misma jornada, que se ha adelantado.
            long from = open ? Math.max(now, s.dayStart + 5 * Engine.H) : now;
            java.time.LocalDate day = java.time.Instant.ofEpochMilli(open ? s.dayStart : now).atZone(z).toLocalDate();
            for (String x : prefs(c).getString("salidas", "").split("\n")) {
                String[] p = x.split("\\|", 6);
                if (p.length < 5) continue;
                long at = Long.parseLong(p[0]);
                java.time.LocalDate d = java.time.Instant.ofEpochMilli(at).atZone(z).toLocalDate();
                e.untimed = p[1].equals("0");
                if (e.untimed ? (open ? !d.isAfter(day) : d.isBefore(day)) : at <= from) continue;
                e.at = at; e.route = p[2]; e.expected = p[3].equals("1"); e.name = p[4]; e.auto = true;
                return e;
            }
            e.untimed = false;
        }
        if (chosen == 0) return null;
        e.at = chosen;
        e.name = exitName(c, trial);
        return e;
    }

    /** Descansando con la jornada ya cerrada: lo de antes de ese descanso es de ayer, aunque no hayan pasado las horas. */
    private static boolean gone(Engine.Status s, long at) { return !s.empty && s.act == Engine.REST && s.dayStart < 0 && at <= s.actStart; }

    /** La salida del cuadrante a la que corresponde la jornada en marcha o, descansando, la de hoy; null si no hay. */
    static Exit current(Context c, Engine.Status s, long now) {
        long ref = !s.empty && s.dayStart >= 0 ? s.dayStart : now;
        Exit e = null;
        for (String x : prefs(c).getString("salidas", "").split("\n")) {
            String[] p = x.split("\\|", 6);
            if (p.length < 6) continue;
            long at = Long.parseLong(p[0]);
            if (at > ref + 5 * Engine.H || at <= ref - 20 * Engine.H || e != null && at < e.at || gone(s, at)) continue;
            e = new Exit();
            e.at = at; e.untimed = p[1].equals("0"); e.route = p[2]; e.name = p[4]; e.auto = true;
            e.van = Integer.parseInt(p[5]);
        }
        return e;
    }

    /** Las letras del vehiculo de la jornada en marcha o, descansando, del de hoy; "" si no se sabe. */
    static String plate(Context c, Engine.Status s, long now) {
        Exit e = current(c, s, now);
        java.time.ZoneId z = java.time.ZoneId.systemDefault();
        java.time.LocalDate day = java.time.Instant.ofEpochMilli(!s.empty && s.dayStart >= 0 ? s.dayStart : now).atZone(z).toLocalDate();
        for (String x : prefs(c).getString("llevas", "").split("\n")) {
            String[] p = x.split("\\|", 3);
            if (p.length < 2) continue;
            long at = Long.parseLong(p[0]);
            if (gone(s, at)) continue;
            if (e != null ? at == e.at : java.time.Instant.ofEpochMilli(at).atZone(z).toLocalDate().equals(day)) return p[1];
        }
        return "";
    }

    /** Como va hoy, segun el cuadrante (ver Exit.van). Con conduccion ya marcada manda lo marcado. */
    static int van(Context c, Engine.Status s, long now, boolean trial) {
        Exit e = trial ? null : current(c, s, now);
        return e == null || e.van == 1 && (s.act == Engine.DRIVE || s.act == Engine.AVAIL) && !s.empty ? 0 : e.van;
    }

    /** Los descansos largos que dejara el cuadrante; en pruebas, ninguno. */
    static List<long[]> ahead(Context c, boolean trial) { return trial ? new ArrayList<>() : Engine.ahead(prefs(c).getString("salidas", "")); }

    /** El estado con todo lo que se sabe: compensados y cuadrante. */
    static Engine.Status status(Context c, List<Engine.Ev> l, long now, boolean trial) {
        return Engine.compute(l, now, java.time.ZoneId.systemDefault(), settled(c, trial), ahead(c, trial));
    }

    static Engine.Plan plan(Context c, List<Engine.Ev> l, Engine.Status s, long now, boolean trial) {
        Exit e = next(c, s, now, trial);
        return e == null || e.untimed ? null : Engine.plan(l, s, e.at, now, java.time.ZoneId.systemDefault(), s.act == Engine.REST && quiet(c, s.actStart, trial), ahead(c, trial));
    }

    static String nextName(Context c, Engine.Status s, long now, boolean trial) {
        Exit e = next(c, s, now, trial);
        return e == null ? "" : e.name;
    }

    static void save(Context c, List<Engine.Ev> list) { save(c, list, testing(c)); }

    private static synchronized void save(Context c, List<Engine.Ev> list, boolean trial) {
        Alerts.hush(c); // al cambiar de actividad, la alarma ya no hace falta
        if (trial) {
            trial(c).edit().putString("s", Engine.encode(Engine.normalize(list))).putLong("v", trial(c).getLong("v", 0) + 1).commit();
            return;
        }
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
        Alerts.hush(c);
        prefs(c).edit().putString("s", s).putLong("v", v).commit();
        Alerts.schedule(c);
    }

    /** Cambia de actividad ahora. Si el cambio anterior fue hace menos de 1 min, lo corrige. */
    static void switchTo(Context c, int type) { switchTo(c, type, load(c), now(c), testing(c)); }

    /** Desde la notificacion: siempre sobre los datos reales, aunque la pantalla este en modo prueba. */
    static void switchReal(Context c, int type) { switchTo(c, type, real(c), System.currentTimeMillis(), false); }

    private static void switchTo(Context c, int type, List<Engine.Ev> l, long now, boolean trial) {
        if (!l.isEmpty()) {
            Engine.Ev last = l.get(l.size() - 1);
            if (last.type == type) return;
            if (now - last.start < Engine.MIN) { l.remove(l.size() - 1); now = last.start; }
        }
        // El modo en equipo dura la jornada: tras el descanso diario se vuelve solo a conductor solo.
        l.add(new Engine.Ev(type, now, Engine.compute(l, now, java.time.ZoneId.systemDefault()).crewNow));
        save(c, l, trial);
    }

    /** Pone o quita el modo en equipo en toda la jornada abierta o solo desde ahora. */
    static void setCrew(Context c, boolean on, boolean wholeDay) {
        long now = now(c);
        List<Engine.Ev> l = load(c), out = new ArrayList<>();
        Engine.Status s = Engine.compute(l, now, java.time.ZoneId.systemDefault());
        if (s.empty || s.dayStart < 0) return;
        for (Engine.Ev e : l) out.add(wholeDay && e.start >= s.dayStart ? new Engine.Ev(e.type, e.start, on) : e);
        if (!wholeDay) out.add(new Engine.Ev(s.act, now, on));
        save(c, out);
    }

    private Store() { }
}
