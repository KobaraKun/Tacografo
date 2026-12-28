package es.tacografo.descansos;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

/** Calculos del Reglamento (CE) 561/2006, conductor solo o en equipo. Java puro, sin Android. */
public final class Engine {
    public static final int DRIVE = 0, WORK = 1, AVAIL = 2, REST = 3, UNKNOWN = 4;
    public static final String[] NAMES = {"Conducción", "Otros trabajos", "Disponibilidad", "Descanso", "Sin registrar"};
    static final long KEEP = 35L * 24 * 60 * 60_000;
    public static final long MIN = 60_000L, H = 60 * MIN;
    public static final long CONT = 270 * MIN;

    public static final class Ev {
        public final int type; public final long start;
        /** En equipo: hay otro conductor a bordo. No aplica a descansos ni huecos. */
        public final boolean crew;
        public Ev(int type, long start) { this(type, start, false); }
        public Ev(int type, long start, boolean crew) {
            this.type = type; this.start = start; this.crew = crew && type < REST;
        }
    }

    /** Un momento concreto en el que se cumple algo si se sigue en la actividad actual. */
    public static final class Mark {
        public final long at; public final String title, text;
        Mark(long at, String title, String text) { this.at = at; this.title = title; this.text = text; }
    }

    static final class State implements Cloneable {
        long cont, dayDrive, dayStart = -1, weekRestEnd = -1;
        boolean first15, split, crewSeen, soloAfter;
        long soloDrive;
        int reduced;
        List<Long> extended = new ArrayList<>();

        State copy() {
            try { State s = (State) clone(); s.extended = new ArrayList<>(extended); return s; }
            catch (CloneNotSupportedException e) { throw new AssertionError(e); }
        }

        void endDay() {
            if (dayDrive > 9 * H) extended.add(dayStart);
            dayDrive = 0; dayStart = -1; split = false;
            crewSeen = soloAfter = false; soloDrive = 0;
        }

        /** Jornada en equipo: solo la primera hora de conduccion puede ser sin el otro conductor. */
        boolean crewDay() { return crewSeen && !soloAfter && soloDrive <= H; }

        void apply(Ev ev, long e) {
            int type = ev.type; long s = ev.start, d = e - s;
            if (type != REST) {
                if (dayStart < 0) dayStart = s;
                if (ev.crew) crewSeen = true;
                if (type == DRIVE) {
                    cont += d; dayDrive += d;
                    if (!ev.crew) { if (crewSeen) soloAfter = true; else soloDrive += d; }
                }
                // Art. 7: en equipo, 45 min seguidos de acompañante valen como pausa (no el 15 + 30).
                if (type == AVAIL && ev.crew && d >= 45 * MIN) { cont = 0; first15 = false; }
                return;
            }
            if (d >= 45 * MIN || (first15 && d >= 30 * MIN)) { cont = 0; first15 = false; }
            else if (d >= 15 * MIN) first15 = true;

            if (d >= 24 * H) { endDay(); weekRestEnd = e; reduced = 0; }
            else if (d >= 11 * H) endDay();
            else if (d >= 9 * H && (split || reduced < 3)) { if (!split) reduced++; endDay(); }
            else if (d >= 3 * H) split = true;
        }
    }

    public static final class Status {
        public boolean empty;
        public int act; public long actStart, elapsed;
        public long cont, dayDrive, dayLimit, dayStart, weekDrive, fortDrive;
        public boolean first15, split;
        /** crewDay: la jornada cumple como equipo. crewNow: lo que se marca ahora va en equipo. */
        public boolean crewDay, crewNow;
        /** La cuenta principal es algo que se completa (descanso), no un limite. */
        public boolean goal;
        public int reducedUsed, extendedUsed;
        /** Hora limite para empezar el descanso diario; -1 si no hay jornada abierta. */
        public long restNormalBy = -1, restReducedBy = -1;
        /** Hora limite para empezar el descanso semanal; -1 si no hay uno registrado. */
        public long weeklyBy = -1;
        public List<Mark> marks = new ArrayList<>();
        /** Cuenta atras principal. */
        public long mainAt, mainFrom; public String mainLabel = "";
        public boolean over;
    }

    /** Ordena, quita repetidos y une actividades iguales seguidas. */
    public static List<Ev> normalize(List<Ev> in) {
        List<Ev> l = new ArrayList<>(in);
        l.sort((a, b) -> Long.compare(a.start, b.start));
        List<Ev> out = new ArrayList<>();
        for (Ev e : l) {
            if (!out.isEmpty() && out.get(out.size() - 1).start == e.start) out.remove(out.size() - 1);
            if (out.isEmpty() || out.get(out.size() - 1).type != e.type || out.get(out.size() - 1).crew != e.crew) out.add(e);
        }
        return out;
    }

    static long driveBetween(List<Ev> l, long now, long from, long to) {
        long sum = 0;
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).type != DRIVE) continue;
            long s = Math.max(from, l.get(i).start);
            long e = Math.min(to, i + 1 < l.size() ? l.get(i + 1).start : now);
            if (e > s) sum += e - s;
        }
        return sum;
    }

    public static Status compute(List<Ev> events, long now, ZoneId zone) {
        Status r = new Status();
        List<Ev> l = new ArrayList<>();
        for (Ev e : normalize(events)) if (e.start <= now) l.add(e);
        if (l.isEmpty()) { r.empty = true; return r; }

        State st = new State(), pre = st;
        for (int i = 0; i < l.size(); i++) {
            boolean last = i == l.size() - 1;
            if (last) pre = st.copy();
            st.apply(l.get(i), last ? now : l.get(i + 1).start);
        }
        Ev cur = l.get(l.size() - 1);
        r.act = cur.type; r.actStart = cur.start; r.elapsed = now - cur.start;

        java.time.ZonedDateTime monday = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay(zone);
        long week = monday.toInstant().toEpochMilli();
        long prevWeek = monday.minusWeeks(1).toInstant().toEpochMilli();
        r.weekDrive = driveBetween(l, now, week, now);
        r.fortDrive = r.weekDrive + driveBetween(l, now, prevWeek, week);
        for (long d : st.extended) if (d >= week) r.extendedUsed++;

        r.cont = st.cont; r.dayDrive = st.dayDrive; r.dayStart = st.dayStart;
        r.first15 = st.first15; r.split = st.split; r.reducedUsed = st.reduced;
        r.dayLimit = r.extendedUsed < 2 ? 10 * H : 9 * H;
        if (st.weekRestEnd >= 0) r.weeklyBy = st.weekRestEnd + 144 * H;
        if (st.dayStart >= 0) {
            // El descanso debe quedar terminado en 24 h desde el inicio de la jornada; en equipo, en 30 h.
            r.crewDay = st.crewDay();
            r.crewNow = crewOn(l, st.dayStart);
            int more = r.crewDay ? 6 : 0;
            r.restReducedBy = st.dayStart + ((st.split || st.reduced < 3 ? 15 : 13) + more) * H;
            r.restNormalBy = st.split ? r.restReducedBy : st.dayStart + (13 + more) * H;
        }
        if (cur.type == REST) restMarks(r, pre); else workMarks(r, now);
        boolean riding = cur.type == AVAIL && cur.crew && pre.cont > 0;
        if (riding) r.marks.add(new Mark(cur.start + 45 * MIN, "Pausa completa", "45 min de acompañante hechos"));
        r.marks.sort((a, b) -> Long.compare(a.at, b.at));
        chooseMain(r, now, riding);
        return r;
    }

    private static void restMarks(Status r, State pre) {
        long s = r.actStart;
        if (pre.first15) r.marks.add(new Mark(s + 30 * MIN, "Pausa completa", "15 + 30 min hechos"));
        else {
            r.marks.add(new Mark(s + 15 * MIN, "Primera parte de la pausa", "Llevas 15 min. Luego faltarían 30"));
            r.marks.add(new Mark(s + 45 * MIN, "Pausa completa", "45 min hechos"));
        }
        if (pre.split) r.marks.add(new Mark(s + 9 * H, "Descanso diario completo", "Partido 3 h + 9 h"));
        else {
            r.marks.add(new Mark(s + 3 * H, "Primera parte del descanso", "3 h hechas. Luego faltarían 9 h"));
            if (pre.reduced < 3) r.marks.add(new Mark(s + 9 * H, "Descanso diario reducido",
                    "9 h hechas. Gasta el " + (pre.reduced + 1) + "º de 3"));
            r.marks.add(new Mark(s + 11 * H, "Descanso diario completo", "11 h hechas"));
        }
        r.marks.add(new Mark(s + 24 * H, "Descanso semanal reducido", "24 h hechas"));
        r.marks.add(new Mark(s + 45 * H, "Descanso semanal completo", "45 h hechas"));
    }

    private static void warn(Status r, long at, String title, int... before) {
        for (int m : before)
            r.marks.add(new Mark(at - m * MIN, m == 0 ? title : title + " en " + (m % 60 == 0 ? m / 60 + " h" : m + " min"),
                    m == 0 ? "Límite alcanzado" : "Límite a las " + clock(at)));
    }

    private static void workMarks(Status r, long now) {
        if (r.act == DRIVE) {
            warn(r, now + CONT - r.cont, r.first15 ? "Pausa de 30 min" : "Pausa de 45 min", 30, 10, 0);
            warn(r, now + 9 * H - r.dayDrive, "9 h de conducción diaria", 15, 0);
            if (r.dayLimit > 9 * H) warn(r, now + 10 * H - r.dayDrive, "10 h de conducción diaria", 15, 0);
            warn(r, now + 56 * H - r.weekDrive, "56 h de conducción semanal", 60, 0);
            warn(r, now + 90 * H - r.fortDrive, "90 h de conducción bisemanal", 60, 0);
        }
        if (r.restReducedBy >= 0) {
            if (r.restNormalBy < r.restReducedBy) warn(r, r.restNormalBy, "Descanso diario de 11 h", 60, 0);
            warn(r, r.restReducedBy, r.restNormalBy < r.restReducedBy || r.split
                    ? "Último momento: descanso de 9 h" : "Último momento: descanso de 11 h", 60, 15, 0);
        }
        if (r.weeklyBy >= 0) warn(r, r.weeklyBy, "Descanso semanal", 180, 0);
    }

    /** Si la ultima actividad de la jornada (sin contar descansos) iba en equipo. */
    private static boolean crewOn(List<Ev> l, long dayStart) {
        for (int i = l.size() - 1; i >= 0 && l.get(i).start >= dayStart; i--) if (l.get(i).type < REST) return l.get(i).crew;
        return false;
    }

    private static void chooseMain(Status r, long now, boolean riding) {
        r.mainFrom = r.actStart;
        r.goal = r.act == REST;
        if (riding && r.elapsed < 45 * MIN) {
            r.goal = true; r.mainAt = r.actStart + 45 * MIN; r.mainLabel = "Pausa completa";
            return;
        }
        if (r.act == REST) {
            for (Mark m : r.marks) if (m.at > now) { r.mainAt = m.at; r.mainLabel = m.title; return; }
            r.mainAt = now; r.mainLabel = "Descanso semanal completo";
            return;
        }
        long at = Long.MAX_VALUE; String label = "";
        if (r.restReducedBy >= 0) {
            // Como en la tarjeta: primero la hora para hacer 11 h; si ya paso, la de 9 h.
            boolean full = now <= r.restNormalBy;
            at = full ? r.restNormalBy : r.restReducedBy;
            label = "Empezar descanso de " + (r.split || (!full && r.restReducedBy > r.restNormalBy) ? "9 h" : "11 h");
            r.mainFrom = r.dayStart;
        }
        if (r.weeklyBy >= 0 && r.weeklyBy < at) { at = r.weeklyBy; label = "Empezar descanso semanal"; r.mainFrom = at - 144 * H; }
        if (r.act == DRIVE) {
            boolean ext = r.dayLimit > 9 * H && r.dayDrive >= 9 * H;
            long day = ext ? r.dayLimit : 9 * H;
            long[] left = {CONT - r.cont, day - r.dayDrive, 56 * H - r.weekDrive, 90 * H - r.fortDrive};
            long[] total = {CONT, day, 56 * H, 90 * H};
            String[] n = {r.first15 ? "Pausa de 30 min" : "Pausa de 45 min", ext ? "Límite de 10 h de conducción" : "Límite de 9 h de conducción",
                    "Límite semanal", "Límite bisemanal"};
            for (int i = 0; i < 4; i++) if (now + left[i] < at) {
                at = now + left[i]; label = n[i]; r.mainFrom = at - total[i];
            }
        }
        r.mainAt = at; r.mainLabel = label; r.over = at <= now;
    }

    /** Proximo aviso posterior a t, juntando los que caen en el mismo minuto. */
    public static Mark nextAlert(Status r, long t) {
        Mark first = null; StringBuilder title = new StringBuilder(); String text = "";
        for (Mark m : r.marks) {
            if (m.at <= t) continue;
            if (first == null) { first = m; title.append(m.title); text = m.text; }
            else if (m.at - first.at < MIN) title.append(" · ").append(m.title);
        }
        return first == null ? null : new Mark(first.at, title.toString(), text);
    }

    public static String clock(long t) {
        return Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
    }

    /** h:mm. up=true redondea hacia arriba (lo que falta de descanso); false hacia abajo. */
    public static String hm(long ms, boolean up) {
        if (ms < 0) return "-" + hm(-ms, true);
        long m = (ms + (up ? MIN - 1 : 0)) / MIN;
        return m / 60 + ":" + (m % 60 < 10 ? "0" : "") + m % 60;
    }

    public static String encode(List<Ev> l) {
        StringBuilder b = new StringBuilder();
        for (Ev e : l) b.append(e.type).append(e.crew ? "e" : "").append(':').append(e.start).append(';');
        return b.toString();
    }

    public static List<Ev> decode(String s) {
        List<Ev> l = new ArrayList<>();
        if (s != null) for (String p : s.split(";")) {
            String[] a = p.split(":");
            if (a.length != 2) continue;
            try {
                boolean crew = a[0].endsWith("e");
                int t = Integer.parseInt(crew ? a[0].substring(0, a[0].length() - 1) : a[0]);
                if (t >= 0 && t <= 4) l.add(new Ev(t, Long.parseLong(a[1]), crew));
            } catch (NumberFormatException ignored) { }
        }
        return normalize(l);
    }

    private Engine() { }
}
