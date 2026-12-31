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
    static final long KEEP = 56L * 24 * 60 * 60_000;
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
        /** Suena como alarma. Los descansos largos no: pueden pillar durmiendo. */
        public final boolean loud;
        /** Sin sonido, pero con una vibracion corta. */
        public boolean buzz;
        Mark(long at, String title, String text) { this(at, title, text, true); }
        Mark(long at, String title, String text, boolean loud) { this.at = at; this.title = title; this.text = text; this.loud = loud; }
    }

    public static final class Fault {
        public final long at; public final String title, detail;
        Fault(long at, String title, String detail) { this.at = at; this.title = title; this.detail = detail; }
    }

    /** Horas que faltaron en un descanso semanal reducido. */
    public static final class Debt {
        public final long rest, owed, by; boolean paid;
        Debt(long rest, long owed, long by) { this.rest = rest; this.owed = owed; this.by = by; }
    }

    static final class State implements Cloneable {
        final ZoneId zone;
        long cont, contOver, dayDrive, dayStart = -1, weekRestEnd = -1;
        // Los huecos sin registrar impiden juzgar lo que pasa a su alrededor.
        boolean first15, split, crewSeen, soloAfter, contGap, dayGap, weekGap;
        long soloDrive;
        int reduced;
        List<Long> extended = new ArrayList<>();
        /** {inicio, fin}: semanales de 45 h, reducidos ya acabados y huecos largos. Y {inicio, duracion} de los que pueden compensar. */
        List<long[]> fulls = new ArrayList<>(), shorts = new ArrayList<>(), gaps = new ArrayList<>(), rests = new ArrayList<>();
        List<Fault> faults = new ArrayList<>();
        List<Debt> debts = new ArrayList<>();
        /** Descansos que cierran una jornada, con su nombre. */
        java.util.Map<Long, String> nights = new java.util.HashMap<>();

        /** Descansos de 24 a 45 h que no son el semanal, porque esa semana hay otro mejor: cuentan como diarios. */
        java.util.Set<Long> daily = java.util.Collections.emptySet();

        State(ZoneId zone) { this.zone = zone; }

        State copy() {
            try { return (State) clone(); } catch (CloneNotSupportedException e) { throw new AssertionError(e); }
        }

        void fault(long at, String title, String detail) { faults.add(new Fault(at, title, detail)); }

        void judgeCont() {
            if (cont > CONT && !contGap) fault(contOver, "Conducción seguida", hm(cont, false) + " sin pausa completa (máximo 4:30)");
        }
        void resetCont() { judgeCont(); cont = 0; first15 = false; contGap = false; }

        int extensions(long day) {
            long w = monday(day, zone, 0), n = monday(day, zone, 1);
            int c = 0;
            for (long d : extended) if (d >= w && d < n) c++;
            return c;
        }
        void judgeDrive() {
            long max = extensions(dayStart) < 2 ? 10 * H : 9 * H;
            if (dayDrive > max && !dayGap) fault(dayStart, "Conducción diaria", hm(dayDrive, false) + " (máximo " + max / H + ":00)");
        }
        void endDay() {
            if (dayStart >= 0) {
                judgeDrive();
                if (dayDrive > 9 * H) extended.add(dayStart);
            }
            dayDrive = 0; dayStart = -1; split = false;
            crewSeen = soloAfter = dayGap = false; soloDrive = 0;
        }

        /** Jornada en equipo: solo la primera hora de conduccion puede ser sin el otro conductor. */
        boolean crewDay() { return crewSeen && !soloAfter && soloDrive <= H; }

        void apply(Ev ev, long e, boolean open) {
            int type = ev.type; long s = ev.start, d = e - s;
            if (type != REST) {
                if (dayStart < 0) dayStart = s;
                if (ev.crew) crewSeen = true;
                if (type == UNKNOWN && d >= 15 * MIN) { contGap = dayGap = true; if (d >= 24 * H) { weekGap = true; gaps.add(new long[]{s, e}); } }
                if (type == DRIVE) {
                    if (cont <= CONT && cont + d > CONT) contOver = s + CONT - cont;
                    cont += d; dayDrive += d;
                    if (!ev.crew) { if (crewSeen) soloAfter = true; else soloDrive += d; }
                }
                // Art. 7: en equipo, 45 min seguidos de acompañante valen como pausa (no el 15 + 30).
                if (type == AVAIL && ev.crew && d >= 45 * MIN) resetCont();
                return;
            }
            if (d >= 45 * MIN || (first15 && d >= 30 * MIN)) resetCont();
            else if (d >= 15 * MIN) first15 = true;

            long win = dayStart < 0 ? Long.MAX_VALUE : dayStart + (crewDay() ? 30 : 24) * H;
            if (d >= 11 * H || (d >= 9 * H && (split || reduced < 3))) {
                // Art. 8.2: cuenta la parte del descanso que cae dentro de las 24 h (30 en equipo).
                long in = Math.max(0, Math.min(e, win) - s);
                String name = split && d < 11 * H ? "Descanso diario partido, 3 + 9 h" : "Descanso diario";
                if (in < 11 * H && !(split && in >= 9 * H)) {
                    if (in >= 9 * H && reduced < 3) { reduced++; name = "Descanso diario reducido"; }
                    else {
                        name = "Descanso diario insuficiente";
                        if (!dayGap) fault(s, "Descanso diario", in >= 9 * H ? hm(in, false) + " dentro del plazo, sin reducidos libres"
                                : in == 0 ? "Empezó fuera de plazo" : "Solo " + hm(in, false) + " dentro del plazo");
                        if (d < 11 * H && !split) reduced++;
                    }
                }
                boolean week = d >= 45 * H || d >= 24 * H && !daily.contains(s);
                nights.put(s, d >= 45 * H ? "Descanso semanal" : week ? "Descanso semanal reducido" : name);
                endDay();
                if (week) weekly(s, e, d, open);
                rests.add(new long[]{s, d});
            } else if (d >= 7 * H && !open && e > win - 9 * H) {
                // La Comision recomienda dar por acabada la jornada con 7 h de descanso, aunque sea insuficiente.
                if (!dayGap) fault(s, "Descanso diario", hm(d, false) + (d >= 9 * H ? " con los 3 reducidos ya usados" : " (mínimo 9:00)"));
                nights.put(s, "Descanso diario insuficiente");
                endDay();
            } else if (d >= 3 * H) split = true;
        }

        private void weekly(long s, long e, long d, boolean open) {
            long limit = weekRestEnd + 144 * H;
            if (weekRestEnd >= 0 && !weekGap && s > limit) fault(limit, "Descanso semanal", "Empezó " + hm(s - limit, false) + " tarde");
            if (d >= 45 * H) fulls.add(new long[]{s, e});
            else if (!open) { shorts.add(new long[]{s, e}); debts.add(new Debt(s, 45 * H - d, monday(s, zone, 4))); }
            weekRestEnd = e; reduced = 0; weekGap = false;
        }

        /** Art. 8.6 y 8.7: en bloque, unida a otro descanso y antes de acabar la 3.ª semana siguiente. */
        private void pay(long s, long d) {
            long used = d >= 45 * H ? 45 * H : 11 * H;
            if (d >= 24 * H && d < 45 * H) return;
            for (Debt x : debts) if (!x.paid && x.rest < s && used + x.owed <= d && s + used + x.owed <= x.by) {
                x.paid = true; used += x.owed;
            }
        }
    }

    static long monday(long t, ZoneId z, int plusWeeks) {
        return Instant.ofEpochMilli(t).atZone(z).toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .plusWeeks(plusWeeks).atStartOfDay(z).toInstant().toEpochMilli();
    }

    public static final class Status {
        public boolean empty;
        /** Hoy va con furgon, sin tacografo: lo pone quien dibuja, no cambia ninguna cuenta. */
        public boolean van;
        public String name() { return van && act == WORK ? "Trabajo y furgón" : NAMES[act]; }
        public int act; public long actStart, elapsed;
        public long cont, dayDrive, dayLimit, dayStart, weekDrive, fortDrive;
        public boolean first15, split;
        /** crewDay: la jornada cumple como equipo. crewNow: lo que se marca ahora va en equipo. */
        public boolean crewDay, crewNow;
        /** La cuenta principal es algo que se completa (descanso), no un limite. */
        public boolean goal;
        /** Descansando con la pausa ya completa. */
        public boolean pauseDone;
        /** Descansando y sin nada mas que completar; mainAt es desde cuando. */
        public boolean complete;
        /** Posibles infracciones, de la mas reciente a la mas antigua, y compensaciones pendientes. */
        public List<Fault> faults = new ArrayList<>();
        public List<Debt> debts = new ArrayList<>();
        java.util.Map<Long, String> nights = new java.util.HashMap<>();
        /** El ultimo semanal fue reducido: el proximo tiene que ser de 45 h. */
        public boolean needFull;
        /** Horas que se deberian si el descanso en curso (24-45 h) acabara ahora, y hasta cuando. */
        public long wouldOwe, wouldOweBy;
        /** Descansos de mas de 24 h que cuentan como diarios (hora de inicio). */
        public java.util.Set<Long> daily = java.util.Collections.emptySet();
        public long owed() { long t = 0; for (Debt d : debts) t += d.owed; return t; }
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
        return compute(events, now, zone, java.util.Collections.emptySet());
    }

    /** settled: descansos reducidos que el conductor da por compensados. */
    public static Status compute(List<Ev> events, long now, ZoneId zone, java.util.Set<Long> settled) {
        return compute(events, now, zone, settled, java.util.Collections.emptyList());
    }

    /** ahead: descansos largos {desde, hasta} que saldran segun el cuadrante. */
    public static Status compute(List<Ev> events, long now, ZoneId zone, java.util.Set<Long> settled, List<long[]> ahead) {
        State[] st = new State[1];
        Status r = compute(events, now, zone, settled, java.util.Collections.emptySet(), st);
        if (r.empty) return r;
        java.util.Set<Long> daily = extra(st[0], r, now, ahead);
        if (daily.isEmpty()) return r;
        r = compute(events, now, zone, settled, daily, st);
        r.daily = daily;
        return r;
    }

    /** Descansos de 24 h o mas entre una salida del cuadrante y la siguiente, contando jornadas de 10 h. exits: como lo guarda Store. */
    public static List<long[]> ahead(String exits) {
        List<long[]> r = new ArrayList<>();
        long free = -1;
        for (String x : exits.split("\n")) {
            String[] p = x.split("\\|", 6);
            if (p.length < 5) continue;
            long at = Long.parseLong(p[0]);
            if (free > 0 && at - free >= 24 * H) r.add(new long[]{free, at});
            // Sin hora puesta, at es el inicio del dia: se da ese dia entero por trabajado.
            free = at + (p[1].equals("1") ? 10 : 24) * H;
        }
        return r;
    }

    /** Semanas naturales, antes de until, que tienen un semanal propio: cada descanso vale para una sola. */
    private static int covered(List<long[]> l, ZoneId z, long until) {
        if (l.isEmpty()) return 0;
        List<long[]> left = new ArrayList<>(l);
        long first = Long.MAX_VALUE;
        for (long[] x : l) first = Math.min(first, x[0]);
        int n = 0;
        for (long w = monday(first, z, 0); w < until; w = monday(w, z, 1)) {
            long[] best = null;
            for (long[] x : left) if (x[0] < monday(w, z, 1) && x[1] > w && (best == null || x[1] < best[1])) best = x;
            if (best != null) { left.remove(best); n++; }
        }
        return n;
    }

    /**
     * Descansos de 24 a 45 h que no hacen falta como semanal: esa semana hay otro mas largo (hecho o previsto) y, sin
     * ellos, entre un semanal y el siguiente no pasan mas de seis dias. Con uno por semana basta (art. 8.6).
     */
    private static java.util.Set<Long> extra(State st, Status r, long now, List<long[]> ahead) {
        List<long[]> keep = new ArrayList<>(st.fulls), small = new ArrayList<>(st.shorts);
        if (r.act == REST && r.elapsed >= 24 * H && r.elapsed < 45 * H) small.add(new long[]{r.actStart, now});
        java.util.Set<Long> out = new java.util.HashSet<>();
        if (small.isEmpty()) return out;
        for (long[] x : ahead) {
            // El que ya ha empezado cuenta desde que empezo de verdad.
            long from = r.act == REST && x[0] <= now ? r.actStart : x[0];
            if (x[1] > now && (from > now || r.act == REST) && x[1] - from >= 24 * H) keep.add(new long[]{from, x[1]});
        }
        keep.addAll(small);
        small.sort((a, b) -> Long.compare(a[1] - a[0], b[1] - b[0]));
        ZoneId z = st.zone;
        for (long[] x : small) {
            List<long[]> rest = new ArrayList<>();
            for (long[] y : keep) if (y[0] != x[0]) rest.add(y);
            boolean better = false;
            long before = -1, after = -1;
            for (long[] y : rest) {
                better |= y[1] - y[0] > x[1] - x[0] && monday(y[0], z, 0) <= monday(x[1] - 1, z, 0) && monday(y[1] - 1, z, 0) >= monday(x[0], z, 0);
                if (y[1] <= x[0]) before = Math.max(before, y[1]);
                if (y[0] >= x[1] && (after < 0 || y[0] < after)) after = y[0];
            }
            // Las semanas ya acabadas y la de este descanso; las que vienen tendran el suyo.
            long until = Math.max(monday(x[1] - 1, z, 1), monday(now, z, 0));
            if (!better || before < 0 || after < 0 || after - before > 144 * H || covered(rest, z, until) < covered(keep, z, until)
                    || touching(st.gaps, before, after) > 0) continue;
            keep = rest;
            out.add(x[0]);
        }
        return out;
    }

    private static Status compute(List<Ev> events, long now, ZoneId zone, java.util.Set<Long> settled, java.util.Set<Long> daily, State[] end) {
        Status r = new Status();
        List<Ev> l = new ArrayList<>();
        for (Ev e : normalize(events)) if (e.start <= now) l.add(e);
        if (l.isEmpty()) { r.empty = true; return r; }

        State st = new State(zone), pre = st;
        st.daily = daily;
        end[0] = st;
        for (int i = 0; i < l.size(); i++) {
            boolean last = i == l.size() - 1;
            if (last) pre = st.copy();
            st.apply(l.get(i), last ? now : l.get(i + 1).start, last);
        }
        Ev cur = l.get(l.size() - 1);
        r.act = cur.type; r.actStart = cur.start; r.elapsed = now - cur.start;

        long week = monday(now, zone, 0), prevWeek = monday(now, zone, -1);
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
        r.pauseDone = cur.type == REST && r.elapsed >= (pre.first15 ? 30 : 45) * MIN && r.elapsed < 9 * H;
        r.nights = st.nights;
        review(r, st, l, now, zone, settled);
        if (cur.type == REST && r.elapsed >= 24 * H && r.elapsed < 45 * H && !daily.contains(cur.start)) {
            r.wouldOwe = 45 * H - r.elapsed; r.wouldOweBy = monday(cur.start, zone, 4);
        }
        if (cur.type == REST && !r.debts.isEmpty()) {
            long owed = r.debts.get(0).owed;
            if (owed < 13 * H) r.marks.add(new Mark(cur.start + 11 * H + owed, "Compensación hecha", "11 h + " + hm(owed, true), false));
            r.marks.add(new Mark(cur.start + 45 * H + owed, "Semanal y compensación", "45 h + " + hm(owed, true), false));
        }
        r.marks.sort((a, b) -> Long.compare(a.at, b.at));
        chooseMain(r, now, riding);
        for (Debt x : r.debts) r.marks.add(new Mark(x.by - 7 * 24 * H, "Compensación pendiente", hm(x.owed, true) + " en menos de 7 días", false));
        if (cur.type != REST) repeats(r, now);
        r.marks.sort((a, b) -> Long.compare(a.at, b.at));
        return r;
    }

    /** Descansos que tocan alguna semana de las que van de from a to. */
    private static int touching(List<long[]> l, long from, long to) {
        int n = 0;
        for (long[] x : l) if (x[0] < to && x[1] > from) n++;
        return n;
    }

    private static boolean needFull(State st, java.util.Set<Long> full, long ref) {
        long prev = monday(ref, st.zone, -1);
        return !full.contains(prev) && !full.contains(ref) && touching(st.shorts, prev, monday(ref, st.zone, 1)) > 0;
    }

    /** Art. 8.6: la semana w y la siguiente, ya acabadas, sin ningun semanal de 45 h. Con datos incompletos no se juzga. */
    private static boolean bad(State st, java.util.Set<Long> full, long w, long first, long now, long resting) {
        long next = monday(w, st.zone, 1), end = monday(w, st.zone, 2);
        return first <= w && end <= now && resting >= end && !full.contains(w) && !full.contains(next)
                && touching(st.gaps, w, end) == 0 && touching(st.shorts, w, end) > 1;
    }

    /**
     * Semanas que tienen un semanal de 45 h. Art. 8.9: el que cae entre dos semanas cuenta en una u otra, no en las dos.
     * Cuenta en la que empieza, salvo que pasarlo a la otra evite un problema y en la primera quede otro semanal.
     */
    private static java.util.Set<Long> cover(State st, long first, long now, long ref, long resting) {
        ZoneId z = st.zone;
        java.util.Set<Long> fixed = new java.util.HashSet<>();
        List<Long> movable = new ArrayList<>();
        for (long[] x : st.fulls) {
            long a = monday(x[0], z, 0), b = monday(x[1] - 1, z, 0);
            // Con 90 h o mas caben dos de 45: la semana en que empieza y las que tienen 45 h enteras.
            if (x[1] - x[0] >= 90 * H) {
                for (long w = a; w <= b; w = monday(w, z, 1))
                    if (w == a || Math.min(x[1], monday(w, z, 1)) - w >= 45 * H) fixed.add(w);
                continue;
            }
            boolean other = touching(st.fulls, a, monday(a, z, 1)) + touching(st.shorts, a, monday(a, z, 1)) > 1;
            if (a != b && other && movable.size() < 10) movable.add(a); else fixed.add(a);
        }
        java.util.Set<Long> best = null;
        long bestCost = Long.MAX_VALUE;
        for (int m = 0; m < 1 << movable.size(); m++) {
            java.util.Set<Long> c = new java.util.HashSet<>(fixed);
            for (int i = 0; i < movable.size(); i++) c.add(monday(movable.get(i), z, m >> i & 1));
            long cost = Integer.bitCount(m) + (needFull(st, c, ref) ? 100 : 0);
            for (long w = monday(first, z, 0); w < now; w = monday(w, z, 1)) if (bad(st, c, w, first, now, resting)) cost += 1000;
            if (cost < bestCost) { bestCost = cost; best = c; }
        }
        return best;
    }

    /** Cierra el repaso de infracciones y compensaciones con lo que sigue abierto. */
    private static void review(Status r, State st, List<Ev> l, long now, ZoneId zone, java.util.Set<Long> settled) {
        st.judgeCont();
        if (st.dayStart >= 0) {
            st.judgeDrive();
            if (now > r.restReducedBy && !st.dayGap && !(r.act == REST && r.actStart <= r.restReducedBy))
                st.fault(r.restReducedBy, "Descanso diario", r.act == REST ? "Empezó fuera de plazo" : "Sin empezar a tiempo");
        }
        if (r.weeklyBy >= 0 && now > r.weeklyBy && !st.weekGap && !(r.act == REST && r.actStart <= r.weeklyBy))
            st.fault(r.weeklyBy, "Descanso semanal", r.act == REST ? "Empezó fuera de plazo" : "Sin empezar a tiempo");
        long before = 0;
        for (long w = monday(l.get(0).start, zone, 0); w <= now; w = monday(w, zone, 1)) {
            long d = driveBetween(l, now, w, monday(w, zone, 1));
            if (d > 56 * H) st.fault(w, "Conducción semanal", hm(d, false) + " (máximo 56:00)");
            if (before + d > 90 * H) st.fault(w, "Conducción en 2 semanas", hm(before + d, false) + " (máximo 90:00)");
            before = d;
        }
        // El plazo del proximo semanal se mira en la semana del descanso en curso si ya es semanal; si no, en la de hoy.
        long ref = monday(r.act == REST && r.elapsed >= 24 * H ? r.actStart : now, zone, 0);
        java.util.Set<Long> full = cover(st, l.get(0).start, now, ref, r.act == REST ? r.actStart : Long.MAX_VALUE);
        r.needFull = needFull(st, full, ref);
        for (long w = monday(l.get(0).start, zone, 0); w < now; w = monday(w, zone, 1))
            if (bad(st, full, w, l.get(0).start, now, r.act == REST ? r.actStart : Long.MAX_VALUE)) {
                long at = w;
                for (long[] x : st.shorts) if (x[0] < monday(w, zone, 2)) at = x[0];
                java.time.format.DateTimeFormatter f = java.time.format.DateTimeFormatter.ofPattern("d MMM", new java.util.Locale("es"));
                st.fault(at, "Dos semanas sin semanal normal", "Del " + f.format(Instant.ofEpochMilli(w).atZone(zone)) + " al "
                        + f.format(Instant.ofEpochMilli(monday(w, zone, 2) - H).atZone(zone)) + " no hay ninguno de 45 h (hace falta uno)");
            }
        // Si esa semana hubo otro descanso de 45 h, el corto no era el semanal obligatorio y no se compensa.
        st.debts.removeIf(x -> settled.contains(x.rest) || full.contains(monday(x.rest, zone, 0)));
        for (long[] x : st.rests) st.pay(x[0], x[1]);
        for (Debt x : st.debts) {
            if (x.paid) continue;
            if (now >= x.by) st.fault(x.by, "Compensación semanal", hm(x.owed, true) + " sin compensar a tiempo");
            else r.debts.add(x);
        }
        r.faults = st.faults;
        r.faults.sort((a, b) -> Long.compare(b.at, a.at));
    }

    /** Pasado un limite, insiste cada 15 min durante 2 h, sin sonido: de repetir la alarma se encarga Alerts. */
    private static void repeats(Status r, long now) {
        if (r.act == DRIVE) {
            again(r, now + CONT - r.cont, now, "Para a hacer la pausa");
            again(r, now + r.dayLimit - r.dayDrive, now, "Conducción diaria agotada");
        }
        if (r.restReducedBy >= 0) again(r, r.restReducedBy, now, "Empieza ya el descanso diario");
    }
    private static void again(Status r, long at, long now, String title) {
        if (at > now) return;
        for (int k = 1; k <= 8; k++) r.marks.add(new Mark(at + k * 15 * MIN, title, "Límite pasado a las " + clock(at), false));
    }

    /** Una jornada, o el descanso (o hueco largo) que la separa de la siguiente. */
    public static final class Block {
        public final long from; public long to;
        /** Nombre si es un separador; null si es una jornada. */
        public final String gap;
        public boolean open;
        public final List<Ev> evs = new ArrayList<>();
        public final long[] total = new long[5];
        Block(long from, String gap) { this.from = from; this.gap = gap; }
        public long end(int i) { return i + 1 < evs.size() ? evs.get(i + 1).start : to; }
    }

    /** Actividades agrupadas de descanso a descanso, de la mas reciente a la mas antigua. */
    public static List<Block> blocks(List<Ev> events, Status s, long now) {
        List<Block> out = new ArrayList<>();
        List<Ev> l = new ArrayList<>();
        for (Ev e : normalize(events)) if (e.start <= now) l.add(e);
        Block day = null;
        for (int i = 0; i < l.size(); i++) {
            Ev e = l.get(i);
            long end = i + 1 < l.size() ? l.get(i + 1).start : now;
            String gap = e.type == REST ? s.nights.get(e.start) : e.type == UNKNOWN && end - e.start >= 7 * H ? NAMES[UNKNOWN] : null;
            Block b = day;
            if (gap != null || day == null) { b = new Block(e.start, gap); out.add(b); }
            day = gap != null ? null : b;
            b.evs.add(e);
            b.total[e.type] += end - e.start;
            b.to = end;
            b.open = i == l.size() - 1;
        }
        java.util.Collections.reverse(out);
        return out;
    }

    /** Mete un descanso ya terminado y conserva lo que se hizo al acabarlo; next solo se usa si no se sabe. */
    public static List<Ev> insertRest(List<Ev> l, long from, long to, int next) {
        List<Ev> out = new ArrayList<>();
        Ev at = null;
        for (Ev e : normalize(l)) {
            if (e.start <= to) at = e;
            if (e.start < from || e.start > to) out.add(e);
        }
        out.add(new Ev(REST, from));
        out.add(at == null ? new Ev(next, to) : new Ev(at.type, to, at.crew));
        return normalize(out);
    }

    private static void restMarks(Status r, State pre) {
        long s = r.actStart;
        if (pre.first15) r.marks.add(new Mark(s + 30 * MIN, "Pausa completa", "15 + 30 min hechos"));
        else {
            r.marks.add(new Mark(s + 15 * MIN, "Primera parte de la pausa", "Llevas 15 min. Luego faltarían 30"));
            r.marks.add(new Mark(s + 45 * MIN, "Pausa completa", "45 min hechos"));
        }
        if (pre.split) r.marks.add(new Mark(s + 9 * H, "Descanso diario completo", "Partido 3 h + 9 h", false));
        else {
            r.marks.add(new Mark(s + 3 * H, "3 h de descanso", "Hechas. Si sales ahora, hoy te falta otro de 9 h. Si sigues, "
                    + (pre.reduced < 3 ? "a las 9 h será reducido y " : "") + "a las 11 h completo", false));
            if (pre.reduced < 3) r.marks.add(new Mark(s + 9 * H, "Descanso diario reducido",
                    "9 h hechas. Gasta el " + (pre.reduced + 1) + "º de 3", false));
            r.marks.add(new Mark(s + 11 * H, "Descanso diario completo", "11 h hechas", false));
        }
        r.marks.add(new Mark(s + 24 * H, "Descanso semanal reducido", "24 h hechas", false));
        r.marks.add(new Mark(s + 45 * H, "Descanso semanal completo", "45 h hechas", false));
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
            r.complete = true; r.mainLabel = "Descanso semanal completo";
            r.mainAt = r.actStart + 45 * H;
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
        Mark first = null; boolean loud = false, buzz = false; StringBuilder title = new StringBuilder(); String text = "";
        for (Mark m : r.marks) {
            if (m.at <= t) continue;
            if (first == null) { first = m; title.append(m.title); text = m.text; }
            else if (m.at - first.at < MIN) title.append(" · ").append(m.title);
            else break;
            loud |= m.loud; buzz |= m.buzz;
        }
        if (first == null) return null;
        Mark next = new Mark(first.at, title.toString(), text, loud);
        next.buzz = buzz;
        return next;
    }

    /** El descanso que queda hasta la proxima salida. Nada depende de la hora prevista de acabar: solo de la de salir. */
    public static final class Plan {
        public static final int GOOD = 0, REDUCED = 1, BAD = 2;
        public long exit;
        /** Ya en el descanso largo (from es cuando empezo) o aun en la jornada (from es ahora o el inicio de la pausa). */
        public boolean resting; public long from, total;
        public int level;
        /** Nombre del descanso tal como lo contaria la app; null si no llega a cerrar la jornada. */
        public String name;
        /** Con BAD: primera hora a la que se puede salir; -1 si el descanso ya empieza fuera de plazo. */
        public long earliest = -1;
        /** Ultima hora para acabar con el descanso entero (full horas) y con el reducido; -1 si no hay. */
        public long by = -1, byReduced = -1; public int full = 11;
        /** Numero del reducido que gastaria. */
        public int number;
        /** Con 24 h o mas: lo que se deberia por no llegar a 45 h, y hasta cuando. */
        public long owe, oweBy;
        /** Pasa de 24 h, pero el semanal de esa semana sera otro mas largo. */
        public boolean daily;
        /** Acabando antes de esta hora saldria un semanal de 45 h; -1 si no depende de hoy. */
        public long by45 = -1;
    }

    private static Status after(List<Ev> l, long from, long exit, ZoneId z, List<long[]> ahead) {
        List<Ev> x = new ArrayList<>();
        for (Ev e : l) if (e.start < from) x.add(e);
        x.add(new Ev(REST, from)); x.add(new Ev(WORK, exit));
        return compute(x, exit + MIN, z, java.util.Collections.emptySet(), ahead);
    }

    /** Lo que quedaria por compensar si este descanso acaba en exit; -1 si antes vence algun plazo. */
    public static long owedAfter(List<Ev> events, Status s, long exit, ZoneId z) {
        if (s.act != REST || s.debts.isEmpty()) return -1;
        for (Debt d : s.debts) if (d.by <= exit + MIN) return -1;
        long left = 0;
        for (Debt x : after(normalize(events), s.actStart, exit, z, java.util.Collections.emptyList()).debts) for (Debt d : s.debts) if (d.rest == x.rest) left += x.owed;
        return left;
    }

    private static String nightOf(List<Ev> l, long from, long exit, ZoneId z, List<long[]> ahead) {
        String n = after(l, from, exit, z, ahead).nights.get(from);
        return n == null || n.contains("insuficiente") ? null : n;
    }

    /** null si no hay salida elegida, ya ha pasado o no hay datos. longRest: el conductor ha marcado descanso largo. */
    public static Plan plan(List<Ev> events, Status s, long exit, long now, ZoneId z, boolean longRest) {
        return plan(events, s, exit, now, z, longRest, java.util.Collections.emptyList());
    }

    public static Plan plan(List<Ev> events, Status s, long exit, long now, ZoneId z, boolean longRest, List<long[]> ahead) {
        if (s.empty || exit <= now) return null;
        List<Ev> l = normalize(events);
        Plan p = new Plan();
        p.exit = exit;
        p.resting = s.act == REST && (longRest || s.elapsed >= H);
        p.from = s.act == REST ? s.actStart : now;
        p.total = exit - p.from;
        p.name = nightOf(l, p.from, exit, z, ahead);
        p.level = p.name == null ? Plan.BAD : p.name.contains("diario reducido") ? Plan.REDUCED : Plan.GOOD;
        if (p.level == Plan.BAD) for (int h : new int[]{9, 11}) if (p.earliest < 0 && p.from + h * H > exit && nightOf(l, p.from, p.from + h * H, z, ahead) != null) p.earliest = p.from + h * H;
        p.number = Math.min(3, s.reducedUsed + 1);
        if (p.total >= 24 * H && p.total < 45 * H) {
            Status x = after(l, p.from, exit, z, ahead);
            p.daily = x.daily.contains(p.from);
            for (Debt d : x.debts) if (d.rest == p.from) { p.owe = d.owed; p.oweBy = d.by; }
        }
        if (!p.resting && s.dayStart >= 0 && exit - 45 * H > now && exit - 45 * H < s.dayStart + 15 * H) p.by45 = exit - 45 * H;
        if (p.resting || s.dayStart < 0) return p;
        if (s.split) { p.full = 9; p.by = Math.min(exit - 9 * H, s.restReducedBy); }
        else {
            p.by = Math.min(exit - 11 * H, s.restNormalBy);
            if (s.reducedUsed < 3) p.byReduced = Math.min(exit - 9 * H, s.restReducedBy);
        }
        return p;
    }

    /** Aviso con vibracion media hora antes de la hora de acabar, si la manda la salida y no el plazo de siempre. */
    public static void planMarks(Status s, Plan p, String name) {
        if (p == null || p.resting) return;
        String text = "Sales a las " + clock(p.exit) + (name == null || name.isEmpty() ? "" : " (" + name + ")");
        if (p.by >= 0 && p.by == p.exit - p.full * H) buzz(s, p.by - 30 * MIN, "Acaba antes de las " + clock(p.by) + " para descansar " + p.full + " h", text);
        if (p.by45 >= 0) buzz(s, p.by45 - 30 * MIN, "Acaba antes de las " + clock(p.by45) + " para descansar 45 h", text);
        if (p.byReduced >= 0 && p.byReduced == p.exit - 9 * H) buzz(s, p.byReduced - 30 * MIN, "Acaba antes de las " + clock(p.byReduced) + ": 9 h, lo mínimo", text);
        s.marks.sort((a, b) -> Long.compare(a.at, b.at));
    }
    private static void buzz(Status s, long at, String title, String text) {
        Mark m = new Mark(at, title, text, false);
        m.buzz = true;
        s.marks.add(m);
    }

    private static final String[] DAYS = {"lun", "mar", "mié", "jue", "vie", "sáb", "dom"};

    private static String weekday(long t, long now) { return t - now < 12 * H ? "" : DAYS[Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).getDayOfWeek().getValue() - 1] + " "; }
    /** « a las 08:00» o, si falta mas de medio dia, « el lun 08:00». */
    public static String at(long t, long now) { String d = weekday(t, now); return d.isEmpty() ? " a las " + clock(t) : " el " + d + clock(t); }

    /** Descansando, si lo siguiente que toca es salir y no completar otro descanso, como va el de ahora; si no, null. */
    public static String leaving(Status s, Plan p, long now) {
        if (p == null || s.empty || s.act != REST || p.exit <= now || s.elapsed < 9 * H || !s.complete && p.exit >= s.mainAt) return null;
        return s.elapsed < 11 * H && !s.split ? "Descanso reducido" : s.elapsed >= 24 * H && s.elapsed < 45 * H && !p.daily ? "Semanal reducido" : "Descanso completo";
    }

    /** La cuenta atras en lo que cabe en la Now Bar con el movil bloqueado (unas 23 letras): «9 h a las 00:51», «Pausa, tope 12:02».
     *  Si falta mas de medio dia, tambien el dia. */
    public static String brief(Status s, long now) {
        String hour = clock(s.mainAt), day = weekday(s.mainAt, now), l = s.mainLabel, at = at(s.mainAt, now);
        if (s.goal) {
            if (l.startsWith("Compensación")) return "Compensación " + day + hour;
            if (l.startsWith("Semanal y")) return "Semanal y comp. " + (day.isEmpty() ? hour : day.trim());
            long m = (s.mainAt - s.actStart) / MIN;
            return (l.startsWith("Pausa") ? "Pausa" : m % 60 == 0 ? m / 60 + " h" : m + " min") + at;
        }
        if (l.startsWith("Límite de ")) return l.substring(10).replace(" de conducción", "") + at;
        if (l.startsWith("Límite")) return l + " " + day + hour;
        return (l.startsWith("Pausa") ? "Pausa" : l.endsWith("semanal") ? "Semanal" : "Descanso") + ", tope " + day + hour;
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
