package es.tacografo.descansos;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** El cuadrante guardado: que toca cada dia y a que hora sale cada servicio. Sin Android, para poder probarlo. */
final class Turnos {
    static final class Shift {
        final LocalDate date; String route = "", service = ""; boolean free;
        /** Hora puesta solo para este dia; -1 si vale la del servicio. */
        int minute = -1;
        /** Solo ese dia: 1 furgon, 0 camion; -1 lo de siempre en ese servicio. */
        int van = -1;
        /** No sale de un cuadrante: se supone por el giro de las rutas. */
        boolean expected;
        /** Si es prevista: el servicio que suele tocar ese dia en esa ruta, y cuantas veces de las ultimas. */
        String maybe = ""; int seen, of;
        /** Marcado a mano del dia tal al dia cual. Lo que habia antes, para poder deshacerlo: "-" nada, "L" libre, "T" y el servicio. */
        String was = "";
        Shift(LocalDate date) { this.date = date; }
        /** 1 vacaciones, 2 baja, 3 festivo; 0 si trabaja o es un dia libre normal. */
        int mark() { if (free) for (int i = 1; i < MARKS.length; i++) if (MARKS[i].equals(service)) return i; return 0; }
        /** Lo que cabe en una casilla. */
        String brief() { return mark() == 1 ? "Vacac." : service.isEmpty() ? free ? "Libre" : maybe.isEmpty() ? "R" + route : Dias.brief(maybe) : Dias.brief(service); }
        boolean same(Shift o) { return o != null && free == o.free && service.equals(o.service); }
        String title() { return free ? service.isEmpty() ? "Libre" : service : service.isEmpty() ? maybe.isEmpty() ? "Por saber" : "Posiblemente " + maybe : service; }
    }

    /** Enseñar el servicio posible en las semanas previstas. */
    static boolean guesses = true;
    static final String[] MARKS = {"Libre", "Vacaciones", "Baja", "Festivo"};

    /** Hora normal y hora de los sabados; -1 si no esta puesta. */
    static final class Hours {
        int normal = -1, saturday = -1;
        /** Empieza la noche de antes del dia que pone el cuadrante; se hace con furgon, sin tacografo. */
        boolean before, van;
        /** Matricula de siempre en ese servicio; vacia si cambia. */
        String plate = "";
    }

    /** Dias libres habituales de cada ruta (lunes = 0), hasta que los cuadrantes guardados digan otra cosa. */
    private static final int[][] FREE = {{}, {3, 4}, {1, 2, 6}, {6}, {5, 6}};

    final TreeMap<LocalDate, Shift> days = new TreeMap<>();
    final Map<String, Hours> services = new LinkedHashMap<>();

    /** La foto a veces pega la «y» a la palabra de antes: «Faroy Molino». */
    static String tidy(String s) { return s.replaceAll("(\\p{L}{3}[aeiouáéíóú])y (?=\\p{Lu})", "$1 y "); }

    static Turnos parse(String days, String services) {
        Turnos t = new Turnos();
        for (String x : days.split("\n")) {
            String[] p = x.split("\\|", 7);
            if (p.length < 5) continue;
            try {
                Shift s = new Shift(LocalDate.parse(p[0]));
                s.route = p[1]; s.free = p[2].equals("1"); s.minute = Integer.parseInt(p[3]); s.service = tidy(p[4]);
                if (p.length > 5) s.van = Integer.parseInt(p[5]);
                if (p.length > 6) s.was = p[6];
                t.days.put(s.date, s);
            } catch (RuntimeException ignored) { }
        }
        for (String x : services.split("\n")) {
            String[] p = x.split("\\|", 5);
            if (p.length < 3) continue;
            try {
                Hours h = new Hours();
                h.normal = Integer.parseInt(p[0]); h.saturday = Integer.parseInt(p[1]);
                if (p.length > 3) { h.before = p[3].contains("n"); h.van = p[3].contains("f"); }
                if (p.length > 4) h.plate = p[4];
                Hours old = t.services.get(tidy(p[2]));
                if (old == null || old.normal < 0) t.services.put(tidy(p[2]), h);
            } catch (RuntimeException ignored) { }
        }
        return t;
    }

    private static String clean(String s) { return s.replace('\n', ' ').replace('|', ' ').trim(); }

    String days() {
        StringBuilder b = new StringBuilder();
        for (Shift s : days.values()) b.append(s.date).append('|').append(clean(s.route)).append('|').append(s.free ? 1 : 0).append('|').append(s.minute).append('|').append(clean(s.service)).append('|').append(s.van).append(s.was.isEmpty() ? "" : "|" + clean(s.was)).append('\n');
        return b.toString();
    }

    String services() {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Hours> e : services.entrySet()) b.append(e.getValue().normal).append('|').append(e.getValue().saturday).append('|').append(clean(e.getKey())).append('|')
                .append(e.getValue().before ? "n" : "").append(e.getValue().van ? "f" : "").append('|').append(clean(e.getValue().plate)).append('\n');
        return b.toString();
    }

    static LocalDate monday(LocalDate d) { return d.minusDays(d.getDayOfWeek().getValue() - 1); }

    private static int route(String r) { return r.matches("[1-4]") ? r.charAt(0) - '0' : 0; }

    private boolean free(int route, int day) {
        double yes = 0, all = 1.5;
        for (int x : FREE[route]) if (x == day) yes = 1.5;
        for (Shift s : days.values()) if (s.was.isEmpty() && s.mark() == 0 && route(s.route) == route && s.date.getDayOfWeek().getValue() - 1 == day) { all++; if (s.free) yes++; }
        return yes * 2 > all;
    }

    /** Lo que toca ese dia; null si no se sabe nada. Sin cuadrante, las rutas giran cada semana: 4, 1, 2, 3. */
    Shift on(LocalDate d) {
        Shift s = days.get(d);
        if (s != null) return s;
        Map.Entry<LocalDate, Shift> e = days.floorEntry(monday(d).plusDays(6));
        while (e != null && !e.getValue().was.isEmpty() && route(e.getValue().route) == 0) e = days.lowerEntry(e.getKey()); // unas vacaciones no cortan el giro
        if (e == null || route(e.getValue().route) == 0) return null;
        long weeks = (monday(d).toEpochDay() - monday(e.getKey()).toEpochDay()) / 7;
        if (weeks > 8) return null;
        int r = (int) ((route(e.getValue().route) - 1 + weeks) % 4) + 1;
        s = new Shift(d);
        s.route = "" + r; s.expected = true; s.free = free(r, d.getDayOfWeek().getValue() - 1);
        if (!s.free && guesses) guess(s, r);
        return s;
    }

    /** Lo que suele tocar: el servicio mas repetido ese dia de la semana en las ultimas seis veces de esa ruta. Si cambia demasiado, nada. */
    private void guess(Shift s, int r) {
        Map<String, Integer> n = new java.util.LinkedHashMap<>(); // de lo mas reciente a lo mas antiguo: en un empate manda lo reciente
        for (Map.Entry<LocalDate, Shift> e : days.headMap(s.date, false).descendingMap().entrySet()) {
            Shift x = e.getValue();
            String was = x.was.startsWith("T") ? x.was.substring(1) : "", what = x.was.isEmpty() && !x.free ? x.service : was;
            if (e.getKey().getDayOfWeek() != s.date.getDayOfWeek() || route(x.route) != r || what.isEmpty()) continue;
            n.merge(what, 1, Integer::sum);
            if (++s.of == 6) break;
        }
        for (Map.Entry<String, Integer> e : n.entrySet()) if (e.getValue() > s.seen) { s.seen = e.getValue(); s.maybe = e.getKey(); }
        if (s.seen * 5 < s.of * 2) s.maybe = "";
    }

    /** El ultimo dia que se sabe por el cuadrante; null sin cuadrante. */
    LocalDate last() {
        for (Map.Entry<LocalDate, Shift> e : days.descendingMap().entrySet()) if (!e.getValue().was.equals("-")) return e.getKey();
        return null;
    }

    /** Esa semana ya esta en el cuadrante, no solo supuesta. */
    boolean sure(LocalDate monday) {
        java.util.Collection<Shift> l = days.subMap(monday, monday.plusDays(7)).values();
        for (Shift s : l) if (s.was.isEmpty() || !s.was.equals("-")) return true;
        return l.size() == 7; // marcada entera, tambien se sabe
    }

    /** Marca del dia tal al dia cual, los dos incluidos. what: 0 libre, 1 vacaciones, 2 baja, 3 festivo; -1 quita la marca y vuelve lo de antes. */
    void mark(LocalDate from, LocalDate to, int what) {
        for (LocalDate d = from; !d.isAfter(to) && d.isBefore(from.plusDays(400)); d = d.plusDays(1)) {
            Shift old = days.get(d), s = new Shift(d);
            if (old != null) s.route = old.route;
            if (what < 0) {
                if (old == null || old.was.isEmpty()) continue;
                if (old.was.equals("-")) { days.remove(d); continue; }
                s.free = old.was.equals("L");
                if (!s.free) s.service = old.was.substring(1);
            } else {
                s.free = true;
                s.service = what == 0 ? "" : MARKS[what];
                s.was = old == null ? "-" : hidden(old);
            }
            days.put(d, s);
        }
    }

    /** Lo que hay que apuntar en was al marcar encima de ese dia. */
    static String hidden(Shift old) { return !old.was.isEmpty() ? old.was : old.free ? "L" : "T" + old.service; }

    /** Si ese dia ya esta marcado, la marca se queda y el cuadrante nuevo se guarda debajo. */
    Shift under(Shift s) {
        Shift old = days.get(s.date);
        if (old == null || old.was.isEmpty() || s.same(old)) return s;
        Shift r = new Shift(s.date);
        r.route = s.route; r.free = old.free; r.service = old.service; r.was = hidden(s);
        return r;
    }

    /** Dias de vacaciones de ese año; con weekdays, solo de lunes a viernes. */
    int holidays(int year, boolean weekdays) {
        int n = 0;
        for (Shift s : days.subMap(LocalDate.of(year, 1, 1), LocalDate.of(year + 1, 1, 1)).values()) if (s.mark() == 1 && (!weekdays || s.date.getDayOfWeek().getValue() < 6)) n++;
        return n;
    }

    /** Las semanas seguidas del cuadrante desde esta, o desde la siguiente si esta no esta; como mucho cinco. */
    List<LocalDate> sheet(LocalDate today) {
        List<LocalDate> r = new ArrayList<>();
        LocalDate m = monday(today);
        if (!sure(m)) m = m.plusWeeks(1);
        for (; r.size() < 5 && sure(m); m = m.plusWeeks(1)) r.add(m);
        return r;
    }

    /** Los servicios de esas semanas que aun no tienen hora, sin contar los dias que ya han pasado. */
    List<String> noHour(List<LocalDate> weeks, LocalDate today) {
        List<String> r = new ArrayList<>();
        for (LocalDate m : weeks) for (Shift s : days.subMap(m, m.plusWeeks(1)).values())
            if (!s.date.isBefore(today) && !s.free && minute(s) < 0 && !r.contains(s.title())) r.add(s.title());
        return r;
    }

    /** «domingo noche» si se sale el dia de antes; vacio si no. */
    String eve(Shift s) {
        if (s.free || !before(s)) return "";
        return s.date.minusDays(1).getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL, new java.util.Locale("es")) + (minute(s) >= 20 * 60 ? " noche" : " tarde");
    }

    int minute(Shift s) {
        if (s.free) return -1;
        if (s.minute >= 0) return s.minute;
        Hours h = services.get(s.service);
        return h == null ? -1 : s.date.getDayOfWeek() == DayOfWeek.SATURDAY && h.saturday >= 0 ? h.saturday : h.normal;
    }

    /** La noche anterior solo vale para horas de tarde o noche: si un dia sale a las 0:10, ya es el dia del cuadrante. */
    boolean before(Shift s) {
        Hours h = services.get(s.service);
        return h != null && h.before && minute(s) >= 12 * 60;
    }

    /** Cuando sale de verdad; null si libra o no hay hora. */
    LocalDateTime start(Shift s) {
        int m = minute(s);
        return m < 0 ? null : (before(s) ? s.date.minusDays(1) : s.date).atTime(m / 60, m % 60);
    }

    /** El turno que sale mas cerca de esa hora: el de ese dia o el del siguiente, si es de los que salen la noche antes. */
    private Shift near(LocalDateTime at) {
        Shift best = null;
        long far = 8 * 60 + 1;
        for (LocalDate d : new LocalDate[]{at.toLocalDate(), at.toLocalDate().plusDays(1)}) {
            Shift s = days.get(d);
            if (s == null || s.free || s.service.isEmpty()) continue;
            LocalDateTime x = start(s);
            long gap = x == null ? d.equals(at.toLocalDate()) ? 8 * 60 : far : Math.abs(java.time.Duration.between(x, at).toMinutes());
            if (gap < far) { far = gap; best = s; }
        }
        return best;
    }

    /** Una salida puesta a mano pasa a ser la hora de su turno, solo ese dia. false si no es de ninguno. */
    boolean move(LocalDateTime at) {
        Shift s = near(at);
        if (s == null) return false;
        int old = s.minute;
        s.minute = at.getHour() * 60 + at.getMinute();
        if (!at.equals(start(s))) { s.minute = old; return false; }
        s.minute = -1;
        if (!at.equals(start(s))) s.minute = at.getHour() * 60 + at.getMinute();
        return true;
    }

    /** Si ese dia sale a una hora que no es la de siempre. */
    boolean moved(LocalDateTime at) { Shift s = near(at); return s != null && s.minute >= 0 && at.equals(start(s)); }

    /** Vuelve a la hora de siempre. */
    void unmove(LocalDateTime at) { if (moved(at)) near(at).minute = -1; }

    /** 1 si es dia de trabajo, 0 si es libre, -1 si no se sabe. busy: con la jornada en marcha, aunque se libre.
     *  El que sale la noche anterior empieza a trabajar dos horas antes de salir. */
    int work(boolean busy, LocalDateTime now) {
        Shift s = on(now.toLocalDate());
        if (busy || s != null && !s.free) return 1;
        LocalDateTime at = early(now);
        return at != null && !at.isAfter(now) ? 1 : s == null ? -1 : 0;
    }

    /** Cuando hay que volver a mirarlo. */
    LocalDateTime change(LocalDateTime now) {
        LocalDateTime at = early(now), end = now.toLocalDate().plusDays(1).atStartOfDay();
        return at != null && at.isAfter(now) && at.isBefore(end) ? at : end;
    }

    private LocalDateTime early(LocalDateTime now) {
        Shift n = on(now.toLocalDate().plusDays(1));
        LocalDateTime at = n == null || n.free ? null : start(n);
        return at == null ? null : at.minusHours(2);
    }

    boolean van(Shift s) {
        Hours h = services.get(s.service);
        return !s.free && (s.van >= 0 ? s.van == 1 : h != null && h.van);
    }

    /** El dia del cuadrante al que pertenece una jornada que empezo a esa hora: de noche puede ser ya la del siguiente. */
    LocalDate day(LocalDateTime t) {
        LocalDate d = t.toLocalDate(), next = d.plusDays(1);
        if (t.getHour() < 19) return d;
        Shift s = on(next);
        LocalDateTime at = s == null || s.free ? null : start(s);
        return at != null && !at.isAfter(t.plusHours(5)) ? next : d;
    }

    /** El turno guardado de una jornada que empezo a esa hora; null si no hay. */
    Shift at(LocalDateTime t) {
        Shift s = days.get(day(t));
        return s != null && !s.free ? s : null;
    }

    /** Las primeras vacaciones desde hoy: {primer dia, ultimo}; los libres de en medio no las cortan. null si no hay. */
    LocalDate[] holiday(LocalDate today) {
        LocalDate a = null, z = null;
        for (Shift s : days.tailMap(today).values()) {
            if (s.mark() == 1) { if (a == null) a = s.date; z = s.date; }
            else if (a != null && !s.free) break;
        }
        return a == null ? null : new LocalDate[]{a, z};
    }

    /** Ese dia va con furgon o con camion; si no estaba en el cuadrante, se apunta. */
    boolean drive(LocalDate d, boolean van) {
        Shift s = on(d);
        if (s == null || s.free) {
            if (!van) return false;
            if (s == null) s = new Shift(d);
            s.free = false; s.service = ""; s.minute = -1;
        }
        if (van(s) == van) return false;
        Hours h = services.get(s.service);
        s.van = van == (h != null && h.van) ? -1 : van ? 1 : 0;
        s.expected = false;
        days.put(d, s);
        return true;
    }

    /** Mete las semanas leidas. La hora puesta a mano para un dia se conserva si el servicio no cambia. */
    void merge(List<Shift> in) {
        for (Shift s : in) {
            Shift old = days.get(s.date);
            if (s.same(old) && s.minute < 0) s.minute = old.minute;
            if (s.same(old) && s.van < 0) s.van = old.van;
            if (s.same(old) && s.was.isEmpty()) s.was = old.was;
            days.put(s.date, s);
            if (!s.free && !s.service.isEmpty()) services.computeIfAbsent(s.service, k -> new Hours());
        }
        // Se guardan 60 semanas, contadas desde el ultimo dia que no sea una marca: unas vacaciones lejanas no borran lo de atras.
        for (Shift s : days.descendingMap().values()) if (s.was.isEmpty()) { days.headMap(s.date.minusWeeks(60)).clear(); break; }
    }

    /** Servicios que salen en el cuadrante desde hace un mes o que ya tienen hora. */
    List<String> used(LocalDate today) {
        List<String> r = new ArrayList<>();
        for (Shift s : days.tailMap(today.minusWeeks(4)).values()) if (!s.free && !s.service.isEmpty() && !r.contains(s.service)) r.add(s.service);
        for (Map.Entry<String, Hours> e : services.entrySet()) if (e.getValue().normal >= 0 && !r.contains(e.getKey())) r.add(e.getKey());
        r.sort(String::compareToIgnoreCase);
        return r;
    }

    boolean missingHours(LocalDate today) {
        for (Shift s : days.tailMap(today).values()) if (!s.free && !s.service.isEmpty() && minute(s) < 0) return true;
        return false;
    }

    /** Proximas salidas para Store: "milisegundos|1 si la hora es segura|ruta|1 si es previsto|servicio|furgon". Sin hora, va el inicio del dia. */
    String exits(LocalDate today, ZoneId z) {
        StringBuilder b = new StringBuilder();
        for (LocalDate d = today.minusDays(1); d.isBefore(today.plusDays(36)); d = d.plusDays(1)) {
            Shift s = on(d);
            if (s == null || s.free) continue;
            LocalDateTime at = start(s);
            Hours h = services.get(s.service);
            int van = van(s) ? 1 : h != null && h.van ? 2 : 0;
            b.append((at == null ? d.atStartOfDay() : at).atZone(z).toInstant().toEpochMilli()).append('|').append(at == null ? 0 : 1).append('|')
                    .append(clean(s.route)).append('|').append(s.expected ? 1 : 0).append('|').append(clean(s.service)).append('|').append(van).append('\n');
        }
        return b.toString();
    }
}
