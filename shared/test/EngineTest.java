import es.tacografo.descansos.Engine;
import es.tacografo.descansos.Engine.*;
import java.time.*;
import java.util.*;

public class EngineTest {
    static final ZoneId Z = ZoneId.of("Europe/Madrid");
    static final long T0 = ZonedDateTime.of(2026, 11, 16, 6, 0, 0, 0, Z).toInstant().toEpochMilli(); // lunes
    static int n;
    static void eq(String w, Object got, Object exp) {
        n++; if (!Objects.equals(got, exp)) throw new AssertionError(w + ": " + got + " != " + exp);
    }
    /** pares tipo,minutos; devuelve estado al final */
    static List<Ev> evs; static long end;
    static Status run(long t0, int... p) {
        evs = new ArrayList<>(); long t = t0;
        for (int i = 0; i < p.length; i += 2) { evs.add(new Ev(p[i], t)); t += p[i + 1] * Engine.MIN; }
        end = t; return Engine.compute(evs, t, Z);
    }
    static List<Ev> day(long t0, int... p) { run(t0, p); return new ArrayList<>(evs); }
    static long m(long ms) { return ms / Engine.MIN; }

    static String names(Status s) { StringBuilder b = new StringBuilder(); for (Fault f : s.faults) b.append(f.title).append(';'); return b.toString(); }

    static void faults() {
        int D = 0, W = 1, R = 3; long h = Engine.H;
        Status s = run(T0, D, 270, R, 45, D, 270, R, 660); eq("jornada legal", names(s), "");
        s = run(T0, D, 300, R, 45); eq("seguida", names(s), "Conducción seguida;"); eq("cuando", s.faults.get(0).at, T0 + 270 * Engine.MIN);
        s = run(T0, D, 300); eq("seguida en curso", names(s), "Conducción seguida;");
        s = run(T0, D, 270, R, 45, D, 270, R, 45, D, 61, R, 660); eq("diaria", names(s), "Conducción diaria;");
        int[] ten = {D, 270, R, 45, D, 270, R, 45, D, 30, R, 660}; int[] x = new int[36]; for (int i = 0; i < 36; i++) x[i] = ten[i % 12];
        s = run(T0, x); eq("3er dia de 9:30", names(s), "Conducción diaria;"); eq("detalle", s.faults.get(0).detail, "9:30 (máximo 9:00)");
        // jornada de 14 h + 11 h: solo 10 h caen en las 24 h => reducido
        s = run(T0, W, 14 * 60, R, 660); eq("11 h tarde es reducido", s.reducedUsed, 1); eq("legal", names(s), "");
        s = run(T0, W, 13 * 60, R, 660); eq("11 h a tiempo", s.reducedUsed, 0);
        s = run(T0, W, 16 * 60, R, 660, W, 10); eq("8 h en plazo", names(s), "Descanso diario;"); eq("texto", s.faults.get(0).detail, "Solo 8:00 dentro del plazo");
        s = run(T0, W, 14 * 60, R, 8 * 60, W, 10); eq("8 h", names(s), "Descanso diario;"); eq("jornada nueva", m(end - s.dayStart), 10L);
        s = run(T0, W, 120, R, 8 * 60, W, 240, R, 540, W, 5); eq("8 + 9 partido", names(s), ""); eq("sin reducido", s.reducedUsed, 0);
        s = run(T0, W, 16 * 60); eq("sin empezar", names(s), "Descanso diario;");
        s = run(T0, W, 14 * 60, R, 60); eq("descansando a tiempo", names(s), "");
        s = run(T0, W, 60, 4, 600, W, 600); eq("con hueco no juzga", names(s), "");
        // semanal
        s = run(T0, R, 45 * 60, W, 60, R, 660, W, 60, R, 660, W, 60, R, 660, W, 60, R, 660, W, 60, R, 660, W, 60, R, 660, W, 60, R, 660, W, 60, R, 660, W, 60, R, 660, W, 60, R, 660, W, 60, R, 660, W, 60, R, 660, W, 60);
        eq("semanal tarde", names(s), "Descanso semanal;");
        // compensacion: 30 h empezadas el lunes 16 => deben 15 h antes del lunes 14 dic
        s = run(T0, R, 1800, W, 60); eq("deuda", s.debts.size(), 1); eq("15 h", s.debts.get(0).owed, 15 * h);
        eq("plazo", s.debts.get(0).by, ZonedDateTime.of(2026, 12, 14, 0, 0, 0, 0, Z).toInstant().toEpochMilli());
        long sat = T0 - 48 * h; s = run(sat, R, 1800, W, 780, R, 60 * 60 - 1, W, 5); eq("59:59 no paga", s.debts.size(), 1);
        s = run(sat, R, 1800, W, 780, R, 60 * 60); eq("45 + 15 paga", s.debts.size(), 0);
        s = run(T0, R, 36 * 60, W, 60, R, 20 * 60, W, 5); eq("11 + 9 paga", s.debts.size(), 0);
        s = run(T0, R, 36 * 60, W, 60, R, 19 * 60, W, 5); eq("11 + 8 no", s.debts.size(), 1);
        s = run(T0, R, 1800, W, 60); eq("marcada a mano", Engine.compute(evs, end, Z, Set.of(T0)).debts.size(), 0);
        s = run(T0, R, 1800); eq("en curso no debe", s.debts.size(), 0);
        s = run(T0, R, 1800, W, 60, R, 2700, W, 5); eq("otro de 45 esa semana", s.debts.size(), 0);
        long later = ZonedDateTime.of(2026, 12, 14, 1, 0, 0, 0, Z).toInstant().toEpochMilli();
        run(T0, R, 1800, 4, 60); eq("vencida", names(Engine.compute(evs, later, Z)).contains("Compensación semanal;"), true);
        String two = "Dos semanas sin semanal normal;"; long thu = T0 - 4 * 24 * h; int D1 = 1440;
        // De lunes a viernes, 13 h y 11 de descanso; el del viernes a las 19:00 es el semanal, y trabajo hasta el lunes a las 6:00.
        java.util.function.Function<int[], Status> wk = rest -> {
            List<Integer> l = new ArrayList<>(List.of(R, 7 * D1));
            for (int r : rest) {
                for (int i = 0; i < 4; i++) l.addAll(List.of(W, 780, R, 660));
                l.addAll(List.of(W, 780, R, r, W, 59 * 60 - r));
            }
            return run(T0 - 7L * D1 * Engine.MIN, l.stream().mapToInt(i -> i).toArray());
        };
        s = wk.apply(new int[]{1500, 1500}); eq("dos reducidos", names(s).contains(two), true); eq("dos deudas", s.debts.size(), 2);
        s = wk.apply(new int[]{1500, 2800}); eq("reducido y normal", names(s).contains(two), false); eq("vale reducido", s.needFull, false);
        s = wk.apply(new int[]{2800, 1500}); eq("normal y reducido", names(s).contains(two), false);
        s = wk.apply(new int[]{1500}); eq("un reducido", s.needFull, true); eq("un reducido, sin falta", names(s).contains(two), false);
        // Normal entre semana y dos cortos de mas: ni se deben ni obligan al siguiente.
        s = run(T0, W, 480, R, 63 * 60, W, 380, R, 44 * 60, W, 280, R, 40 * 60, W, 240, R, 300);
        eq("cortos de mas, no se deben", s.debts.size(), 0); eq("cortos de mas, no obligan", s.needFull, false); eq("cortos de mas, sin faltas", names(s), "");
        // Mis rutas: lo que queda hasta la proxima salida. Jornada desde el lunes a las 0:00.
        java.time.ZoneId z = Z; List<Ev> pl = day(T0 - 60 * h, R, 60 * 60, W, 11 * 60 + 20); long at = T0 + 11 * h + 20 * Engine.MIN;
        s = Engine.compute(pl, at, z); Engine.Plan p = Engine.plan(pl, s, T0 + 24 * h, at, z, false);
        eq("acaba para 11", p.by, T0 + 13 * h); eq("acaba para 9", p.byReduced, T0 + 15 * h); eq("si acabara ahora", p.total, 12 * h + 40 * Engine.MIN); eq("bien", p.level, Engine.Plan.GOOD);
        int before = s.marks.size(); Engine.planMarks(s, p, "Ruta 1"); eq("dos avisos", s.marks.size(), before + 2);
        Engine.Mark mk = Engine.nextAlert(s, T0 + 12 * h + 29 * Engine.MIN); eq("aviso media hora antes", mk.at, T0 + 12 * h + 30 * Engine.MIN); eq("vibra", mk.buzz, true);
        p = Engine.plan(pl, s, T0 + 34 * h, at, z, false); eq("salida lejana, manda el plazo", p.by, s.restNormalBy);
        pl = day(T0 - 60 * h, R, 60 * 60, W, 13 * 60 + 48, R, 90); at = T0 + 15 * h + 18 * Engine.MIN; s = Engine.compute(pl, at, z);
        p = Engine.plan(pl, s, T0 + 24 * h, at, z, false); eq("descansando", p.resting, true); eq("10:12", p.total, 10 * h + 12 * Engine.MIN); eq("reducido", p.level, Engine.Plan.REDUCED); eq("el primero", p.number, 1);
        pl = day(T0 - 60 * h, R, 60 * 60, W, 14 * 60 + 50, R, 90); at = T0 + 16 * h + 20 * Engine.MIN; s = Engine.compute(pl, at, z);
        p = Engine.plan(pl, s, T0 + 23 * h, at, z, false); eq("no llega", p.level, Engine.Plan.BAD); eq("no antes de", p.earliest, T0 + 23 * h + 50 * Engine.MIN);
        pl = day(T0 - 60 * h, R, 60 * 60, W, 5 * 60, R, 10); at = T0 + 5 * h + 10 * Engine.MIN; s = Engine.compute(pl, at, z);
        p = Engine.plan(pl, s, T0 + 24 * h, at, z, false); eq("pausa corta, sigue la jornada", p.resting, false); eq("pausa corta, hora", p.by, T0 + 13 * h);
        eq("salida pasada", Engine.plan(pl, s, at, at, z, false) == null, true);
        {   // un solo dia libre: sabado hasta las 15:00 y lunes a las 6:00
            long sab = java.time.LocalDate.of(2027, 1, 30).atTime(6, 0).atZone(z).toInstant().toEpochMilli(), mon = sab + 48 * h;
            List<Ev> w = new ArrayList<>(List.of(new Ev(W, sab - 200 * h), new Ev(R, sab - 190 * h)));
            for (int i = 5; i >= 0; i--) { w.add(new Ev(W, sab - i * 24 * h)); if (i > 0) w.add(new Ev(R, sab - i * 24 * h + 9 * h)); }
            Status q = Engine.compute(w, sab + 9 * h, z); p = Engine.plan(w, q, mon, sab + 9 * h, z, false);
            eq("semanal de 39 h", p.total, 39 * h); eq("deberia 6 h", p.owe, 6 * h); eq("hasta el lunes 22", java.time.Instant.ofEpochMilli(p.oweBy).atZone(z).toLocalDate().toString(), "2027-02-22"); eq("ya no da para 45", p.by45, -1L);
            q = Engine.compute(w, sab + 2 * h, z); p = Engine.plan(w, q, mon, sab + 2 * h, z, false); eq("aun da para 45", p.by45, sab + 3 * h);
            p = Engine.plan(w, q, mon + 24 * h, sab + 2 * h, z, false); eq("dos dias libres", p.owe, 0L);
        }
        // El corto de mas no se lleva la compensacion del que si se debe.
        s = run(sat, R, 1800, W, 780, R, 45 * 60, W, 380, R, 40 * 60, W, 280, R, 26 * 60, W, 60); eq("solo debe el primero", s.debts.size(), 1); eq("solo debe 15", s.owed(), 15 * h);
        // Un hueco largo sin registrar puede tapar un semanal: no se juzga.
        s = run(thu, W, 60, R, 30 * 60, W, 60, 4, 7 * D1, R, 1500, W, 60, 4, 7 * D1, R, 1500, W, 60); eq("con huecos no se juzga", names(s).contains(two), false);
        // Art. 8.9: el normal que cae entre dos semanas puede contar en la segunda si en la primera hay otro.
        s = run(T0 - 7 * 24 * h, W, 60, R, 50 * 60, W, 60, R, 11 * 60, W, 60, R, 11 * 60, W, 60, R, 11 * 60, W, 60, R, 11 * 60, W, 60, R, 11 * 60, W, 8 * 60, R, 60 * 60,
                W, 60, R, 11 * 60, W, 60, R, 11 * 60, W, 60, R, 11 * 60, W, 60, R, 11 * 60, W, 60, R, 30 * 60, W, 60, R, 11 * 60, W, 60, R, 11 * 60, W, 60, R, 11 * 60, W, 60, R, 11 * 60, W, 60, R, 11 * 60, W, 60);
        eq("a caballo de dos semanas", names(s).contains(two), false); eq("a caballo, puede ser reducido", s.needFull, false);
        s = run(sat, R, 1800, W, 780); eq("toca normal", s.needFull, true); eq("total", 45 * h + s.owed(), 60 * h);
        s = run(sat, R, 1800, W, 780, R, 600); eq("sigue tocando", s.needFull, true);
        s = run(sat, R, 1800, W, 780, R, 2700, W, 60); eq("ya puede ser reducido", s.needFull, false); eq("aun debe 15", s.owed(), 15 * h);
        s = run(sat, R, 1800, W, 780, R, 3600, W, 60); eq("todo saldado", s.needFull || s.owed() > 0, false);
        s = run(sat, W, 60, R, 30 * 60); eq("debera", s.wouldOwe, 15 * h); eq("nada fijo aun", s.owed(), 0L); eq("no obliga", s.needFull, false);
        s = run(sat, R, 1800, W, 780, R, 3600); eq("completo", s.complete, true); eq("desde las 45", s.mainAt, s.actStart + 45 * h); eq("no pasado", s.over, false);
        s = run(sat, R, 1800, W, 780, R, 2800); eq("falta compensar", s.complete, false); eq("a las 60", s.mainAt, s.actStart + 60 * h);
        s = run(T0, D, 60, R, 20); eq("45 suena", Engine.nextAlert(s, end).loud, true);
        s = run(T0, D, 60, R, 50); eq("3 h callado", Engine.nextAlert(s, end).loud, false); s = run(T0, D, 60, R, 200); eq("9 h callado", Engine.nextAlert(s, end).loud, false);
        s = run(T0, D, 200); eq("limite suena", Engine.nextAlert(s, end).loud, true);
        // agrupar por jornadas
        s = run(sat, R, 33 * 60 + 20, W, 60, D, 200, R, 60, D, 60, R, 540, W, 30, R, 20);
        List<Engine.Block> bl = Engine.blocks(evs, s, end); eq("bloques", bl.size(), 4);
        eq("abierta", bl.get(0).open && bl.get(0).gap == null, true); eq("pausa dentro", bl.get(0).evs.size(), 2);
        eq("noche", bl.get(1).gap, "Descanso diario reducido"); eq("noche dura", m(bl.get(1).to - bl.get(1).from), 540L);
        eq("conduccion", m(bl.get(2).total[D]), 260L); eq("descanso", m(bl.get(2).total[R]), 60L); eq("fin", bl.get(2).to, bl.get(1).from);
        eq("semanal", bl.get(3).gap, "Descanso semanal reducido");
        s = run(T0, W, 60, R, 11 * 60, W, 60, 4, 600, W, 5); bl = Engine.blocks(evs, s, end);
        eq("con hueco", bl.size(), 5); eq("hueco", bl.get(1).gap, "Sin registrar"); eq("diario", bl.get(3).gap, "Descanso diario");
        s = run(T0, W, 14 * 60, R, 8 * 60, W, 10); eq("insuficiente", Engine.blocks(evs, s, end).get(1).gap, "Descanso diario insuficiente");
        s = run(T0, W, 120, R, 200, W, 60, R, 540); bl = Engine.blocks(evs, s, end); eq("partido", bl.get(0).gap.contains("partido"), true); eq("en curso", bl.get(0).open, true); eq("3 h dentro", bl.get(1).evs.size(), 3);
        // pausa hecha, avisos repetidos, insertar descanso
        s = run(T0, D, 60, R, 44); eq("aun no", s.pauseDone, false); s = run(T0, D, 60, R, 50); eq("pausa hecha", s.pauseDone, true);
        s = run(T0, D, 275); eq("repite", Engine.nextAlert(s, end).title, "Para a hacer la pausa"); eq("a los 15", m(Engine.nextAlert(s, end).at - end), 10L); eq("insiste callado", Engine.nextAlert(s, end).loud, false);
        List<Ev> q = Engine.insertRest(List.of(new Ev(D, T0)), T0 - 50 * h, T0 - 2 * h, W);
        eq("inserta antes", Engine.encode(q), "3:" + (T0 - 50 * h) + ";1:" + (T0 - 2 * h) + ";0:" + T0 + ";");
        q = Engine.insertRest(List.of(new Ev(D, T0), new Ev(W, T0 + h)), T0 + 2 * h, T0 + 3 * h, D);
        eq("inserta en medio", Engine.encode(q), "0:" + T0 + ";1:" + (T0 + h) + ";3:" + (T0 + 2 * h) + ";1:" + (T0 + 3 * h) + ";");
    }

    public static void main(String[] a) {
        int D = 0, W = 1, P = 2, R = 3;
        Status s = run(T0, D, 240);
        eq("falta para pausa", m(s.mainAt - end), 30L); eq("etiqueta", s.mainLabel, "Pausa de 45 min");
        s = run(T0, D, 270, R, 45); eq("45 reinicia", s.cont, 0L);
        s = run(T0, D, 270, R, 44); eq("44 no reinicia", m(s.cont), 270L); eq("queda 1", m(s.mainAt - end), 1L);
        s = run(T0, D, 120, R, 15, D, 100, R, 30); eq("15+30", s.cont, 0L);
        s = run(T0, D, 120, R, 30, D, 100, R, 15); eq("30+15 no vale", m(s.cont), 220L);
        s = run(T0, D, 120, R, 20, D, 60); eq("pide 30", s.mainLabel, "Pausa de 30 min"); eq("90", m(s.mainAt - end), 90L);
        s = run(T0, D, 200, P, 60, D, 10); eq("disponibilidad no es pausa", m(s.cont), 210L);
        s = run(T0, D, 300); eq("pasado", s.over, true); eq("-30", m(s.mainAt - end), -30L);
        s = run(T0, W, 60); eq("13h", s.restNormalBy, T0 + 13 * Engine.H); eq("15h", s.restReducedBy, T0 + 15 * Engine.H);
        s = run(T0, D, 60, R, 180, W, 10); eq("partido", s.split, true); eq("partido 15h", s.restNormalBy, T0 + 15 * Engine.H);
        s = run(T0, D, 60, R, 180, W, 10, R, 540); eq("3+9 no gasta reducido", s.reducedUsed, 0); eq("jornada cerrada", s.dayStart, -1L);
        s = run(T0, D, 60, R, 540); eq("reducido", s.reducedUsed, 1); eq("dia a 0", s.dayDrive, 0L);
        s = run(T0, D, 60, R, 660); eq("11h no gasta", s.reducedUsed, 0);
        s = run(T0, D, 60, R, 540, D, 60, R, 540, D, 60, R, 540, D, 60);
        eq("3 reducidos", s.reducedUsed, 3); eq("ya solo 13h", s.restReducedBy, s.dayStart + 13 * Engine.H);
        s = run(T0, D, 60, R, 540, D, 60, R, 540, D, 60, R, 540, D, 60, R, 600);
        eq("4o reducido no cierra", m(s.dayDrive), 60L); eq("va a 11h", m(s.mainAt - end), 60L);
        int[] d10 = {D, 270, R, 45, D, 270, R, 45, D, 30, R, 660};
        s = run(T0, D, 270, R, 45, D, 270, R, 45, D, 30, R, 660, D, 270, R, 45, D, 270, R, 45, D, 30, R, 660, D, 1);
        eq("2 ampliadas", s.extendedUsed, 2); eq("limite 9h", s.dayLimit, 9 * Engine.H);
        s = run(T0, D, 270, R, 45, D, 200, R, 45, D, 10); eq("9 h normal", m(s.mainAt - end), 60L); eq("etiq 9", s.mainLabel, "Límite de 9 h de conducción");
        s = run(T0, D, 270, R, 45, D, 270, R, 45, D, 10); eq("ampliada", m(s.mainAt - end), 50L); eq("etiq 10", s.mainLabel, "Límite de 10 h de conducción");
        s = run(T0, D, 540); eq("9h justas no amplía", s.extendedUsed, 0);
        s = run(T0, D, 60, R, 540, D, 60, R, 1440, D, 60);
        eq("semanal reinicia reducidos", s.reducedUsed, 0); eq("144h", s.weeklyBy, s.dayStart + 144 * Engine.H);
        long sun = ZonedDateTime.of(2026, 11, 22, 22, 0, 0, 0, Z).toInstant().toEpochMilli();
        s = run(sun, D, 180); eq("semana desde lunes 0h", m(s.weekDrive), 60L); eq("bisemana", m(s.fortDrive), 180L);
        s = run(T0, D, 60, R, 10); Mark k = Engine.nextAlert(s, end); eq("aviso 15", m(k.at - end), 5L);
        s = run(T0, D, 230); k = Engine.nextAlert(s, end); eq("aviso previo", m(k.at - end), 10L);
        s = run(T0, D, 60, R, 2800); eq("sin mas avisos", Engine.nextAlert(s, end), null);
        eq("texto", Engine.encode(Engine.decode(Engine.encode(evs))), Engine.encode(evs));
        eq("basura", Engine.decode("x;9:1;0:a;").size(), 0);
        eq("vacio", Engine.compute(new ArrayList<>(), T0, Z).empty, true);
        eq("descanso arriba", Engine.hm(61_000, true), "0:02"); eq("conduccion abajo", Engine.hm(119_000, false), "0:01");
        s = run(T0, W, 60); eq("anillo 11 h", s.mainAt, T0 + 13 * Engine.H); eq("etiqueta 11 h", s.mainLabel, "Empezar descanso de 11 h");
        s = run(T0, W, 14 * 60); eq("anillo 9 h", s.mainAt, T0 + 15 * Engine.H); eq("etiqueta 9 h", s.mainLabel, "Empezar descanso de 9 h"); eq("no pasado", s.over, false);
        s = run(T0, W, 16 * 60); eq("pasado de 9 h", s.over, true);
        s = run(T0, W, 60, R, 180, W, 10); eq("partido 9 h", s.mainLabel, "Empezar descanso de 9 h"); eq("partido hora", s.mainAt, T0 + 15 * Engine.H);
        faults();
        // equipo
        long h = Engine.H, mn = Engine.MIN; Status q;
        List<Ev> t = new ArrayList<>(List.of(new Ev(D, T0, true)));
        q = Engine.compute(t, T0 + 4 * h, Z); eq("equipo", q.crewDay, true);
        eq("19h", q.restNormalBy, T0 + 19 * h); eq("21h", q.restReducedBy, T0 + 21 * h);
        t.add(new Ev(P, T0 + 4 * h, true));
        q = Engine.compute(t, T0 + 4 * h + 20 * mn, Z); eq("cuenta pausa", q.mainAt, T0 + 4 * h + 45 * mn); eq("es meta", q.goal, true); eq("sigue", m(q.cont), 240L);
        eq("aviso pausa", Engine.nextAlert(q, T0 + 4 * h + 20 * mn).title, "Pausa completa");
        q = Engine.compute(t, T0 + 4 * h + 45 * mn, Z); eq("acompañante 45", q.cont, 0L); eq("ya limite", q.goal, false);
        q = Engine.compute(List.of(new Ev(D, T0), new Ev(P, T0 + 4 * h)), T0 + 6 * h, Z); eq("solo no vale", m(q.cont), 240L); eq("solo", q.crewDay, false);
        q = Engine.compute(List.of(new Ev(D, T0), new Ev(D, T0 + h, true)), T0 + 3 * h, Z); eq("primera hora solo", q.crewDay, true); eq("cont une", m(q.cont), 180L);
        q = Engine.compute(List.of(new Ev(D, T0), new Ev(D, T0 + h + mn, true)), T0 + 3 * h, Z); eq("mas de 1 h solo", q.crewDay, false); eq("15h", q.restReducedBy, T0 + 15 * h);
        q = Engine.compute(List.of(new Ev(D, T0, true), new Ev(D, T0 + h)), T0 + h + mn, Z); eq("solo despues", q.crewDay, false);
        q = Engine.compute(List.of(new Ev(D, T0, true), new Ev(R, T0 + h)), T0 + 2 * h, Z); eq("en pausa sigue equipo", q.crewNow, true);
        q = Engine.compute(List.of(new Ev(D, T0, true), new Ev(R, T0 + h)), T0 + 12 * h, Z); eq("se quita tras descanso", q.crewNow, false);
        q = Engine.compute(List.of(new Ev(D, T0, true), new Ev(R, T0 + 20 * h)), T0 + 29 * h, Z); eq("9 h cuenta reducido", q.reducedUsed, 1);
        t = List.of(new Ev(D, T0, true), new Ev(R, T0 + h, true)); eq("codifica", Engine.encode(Engine.decode(Engine.encode(t))), "0e:" + T0 + ";3:" + (T0 + h) + ";");
        semanales(); cortos();
        System.out.println(n + " comprobaciones correctas");
    }

    private static long at(int month, int day, int hour, int min) { return ZonedDateTime.of(month == 1 ? 2027 : 2026, month, day, hour, min, 0, 0, Z).toInstant().toEpochMilli(); }

    /** Una semana que empieza de noche: el hueco del lunes al martes pasa de 24 h, pero el semanal es otro. */
    /** Lo que cabe en la Now Bar con el movil bloqueado. */
    private static void cortos() {
        int D = 0, W = 1, R = 3; java.util.function.BiFunction<Status, Integer, String> b = (s, x) -> { String t = Engine.brief(s, end); if (t.length() > 23) throw new AssertionError("largo: " + t); return t; };
        eq("pausa", b.apply(run(T0, D, 120, R, 20), 0), "Pausa a las " + Engine.clock(T0 + 165 * Engine.MIN));
        eq("quince", b.apply(run(T0, D, 120, R, 5), 0), "15 min a las " + Engine.clock(T0 + 135 * Engine.MIN));
        eq("tres", b.apply(run(T0, W, 480, R, 60), 0), "3 h a las " + Engine.clock(T0 + 660 * Engine.MIN));
        eq("nueve", b.apply(run(T0, W, 480, R, 400), 0), "9 h a las " + Engine.clock(T0 + 1020 * Engine.MIN));
        eq("once", b.apply(run(T0, W, 480, R, 560), 0), "11 h a las " + Engine.clock(T0 + 1140 * Engine.MIN));
        eq("veinticuatro", b.apply(run(T0, W, 480, R, 700), 0), "24 h el mar " + Engine.clock(T0 + 32 * Engine.H));
        eq("semanal", b.apply(run(T0, W, 480, R, 1500), 0), "45 h el mié " + Engine.clock(T0 + 53 * Engine.H));
        eq("para la pausa", b.apply(run(T0, D, 60), 0), "Pausa, tope " + Engine.clock(T0 + 270 * Engine.MIN));
        eq("para descansar", b.apply(run(T0, W, 120), 0), "Descanso, tope " + Engine.clock(T0 + 13 * Engine.H));
        eq("limite", b.apply(run(T0, D, 270, R, 45, D, 260, R, 45, D, 5), 0), "9 h a las " + Engine.clock(end + 5 * Engine.MIN));
        Status s = new Status(); s.mainLabel = "Límite bisemanal"; s.mainAt = T0; eq("bisemanal", Engine.brief(s, T0 - Engine.H), "Límite bisemanal " + Engine.clock(T0));
        s.mainLabel = "Empezar descanso semanal"; eq("falta para el semanal", Engine.brief(s, T0 - 20 * Engine.H), "Semanal, tope lun " + Engine.clock(T0));
        // Con el descanso hecho, lo siguiente es salir.
        long h = Engine.H;
        java.util.function.LongFunction<String> sale = x -> { Status q = Engine.compute(evs, end, Z); return Engine.leaving(q, Engine.plan(evs, q, x, end, Z, true), end); };
        run(T0, W, 480, R, 720); eq("sale mañana", sale.apply(end + 2 * h), "Descanso completo"); eq("libra", sale.apply(end + 20 * h), null); eq("sin salida", Engine.leaving(run(T0, W, 480, R, 720), null, end), null);
        run(T0, W, 480, R, 600); eq("sale con 10 h y media", sale.apply(end + h / 2), "Descanso reducido"); eq("aun llega a las 11", sale.apply(end + 2 * h), null);
        run(T0, W, 480, R, 480); eq("sin las 9 h", sale.apply(end + h / 2), null);
        run(T0, W, 480, R, 1500); eq("fin de semana corto", sale.apply(end + 5 * h), "Semanal reducido");
        run(T0, W, 480, R, 3000); eq("pasadas las 45 h", sale.apply(end + 5 * h), "Descanso completo");
        eq("hora", Engine.at(T0, T0 - 2 * h), " a las " + Engine.clock(T0)); eq("dia", Engine.at(T0, T0 - 14 * h), " el lun " + Engine.clock(T0));
        // Un semanal de 30 h debe 15; se paga unida a uno de 11 h o de 45 h, no con uno de 24.
        java.util.function.LongFunction<Long> paga = x -> { Status q = Engine.compute(evs, end, Z); return Engine.owedAfter(evs, q, end + x, Z); };
        run(T0, W, 480, R, 1800, W, 480, R, 720); eq("debe 15 h", Engine.compute(evs, end, Z).owed(), 15 * h);
        eq("con 60 h la paga", paga.apply(48 * h), 0L); eq("con 14 h no", paga.apply(2 * h), 15 * h); eq("con 26 h tampoco", paga.apply(14 * h), 15 * h);
        run(T0, W, 480, R, 2400, W, 480, R, 720); eq("debe 5 h", Engine.compute(evs, end, Z).owed(), 5 * h); eq("con 16 h la paga", paga.apply(4 * h), 0L); eq("con 15 h no", paga.apply(3 * h), 5 * h); eq("trabajando no se sabe", Engine.owedAfter(evs, run(T0, W, 480, R, 1800, W, 60), end + h, Z), -1L);
        s.goal = true; s.mainLabel = "Semanal y compensación"; eq("los dos", Engine.brief(s, T0 - 20 * Engine.H), "Semanal y comp. lun"); s.mainLabel = "Compensación hecha"; eq("compensa", Engine.brief(s, T0 - Engine.H), "Compensación " + Engine.clock(T0));
    }

    private static void semanales() {
        int W = Engine.WORK, R = Engine.REST;
        List<Ev> l = new ArrayList<>(List.of(new Ev(W, at(12, 21, 8, 0)), new Ev(R, at(12, 21, 16, 0)), new Ev(W, at(12, 24, 9, 0)), new Ev(R, at(12, 24, 17, 0)),
                new Ev(W, at(12, 25, 8, 0)), new Ev(R, at(12, 25, 17, 0)), new Ev(W, at(12, 26, 8, 0)), new Ev(R, at(12, 26, 15, 40)), new Ev(W, at(12, 27, 23, 27)), new Ev(R, at(12, 28, 6, 21)),
                new Ev(W, at(12, 29, 9, 44)), new Ev(R, at(12, 29, 16, 39))));
        long now = at(12, 30, 0, 10);
        String exits = at(12, 29, 9, 45) + "|1|3|0|A|0\n" + at(12, 30, 7, 55) + "|1|3|0|A|0\n" + at(12, 31, 7, 55) + "|1|3|0|A|0\n" + at(1, 1, 7, 55) + "|1|3|0|A|0\n" + at(1, 2, 7, 55) + "|1|3|0|A|0\n" + at(1, 4, 7, 0) + "|1|4|0|B|0\n";
        List<long[]> ahead = Engine.ahead(exits);
        eq("un descanso largo previsto", ahead.size(), 1); eq("del sabado", ahead.get(0)[0], at(1, 2, 17, 55)); eq("al lunes", ahead.get(0)[1], at(1, 4, 7, 0));
        java.util.Set<Long> none = java.util.Collections.emptySet();
        Status s = Engine.compute(l, now, Z);
        eq("sin cuadrante, cuenta", s.debts.size(), 1); eq("17:37", Engine.hm(s.owed(), true), "17:37");
        s = Engine.compute(l, now, Z, none, ahead);
        eq("con cuadrante, no debe", s.debts.size(), 0); eq("cuenta como diario", s.daily.contains(at(12, 28, 6, 21)), true); eq("el plazo, desde el domingo", s.weeklyBy, at(12, 27, 23, 27) + 144 * Engine.H);
        for (Engine.Block b : Engine.blocks(l, s, now)) if (b.from == at(12, 28, 6, 21)) eq("nombre", b.gap, "Descanso diario");
        // El lunes por la tarde, descansando: ni avisa de deuda ni lo da por semanal.
        List<Ev> m = l.subList(0, 10);
        s = Engine.compute(m, at(12, 29, 8, 0), Z, none, ahead); eq("en curso", s.wouldOwe, 0L);
        Engine.Plan p = Engine.plan(m, s, at(12, 29, 9, 45), at(12, 28, 20, 0), Z, true, ahead); eq("salida del martes", p.daily, true); eq("sin deuda", p.owe, 0L); eq("diario", p.name, "Descanso diario");
        // Pasado el fin de semana, sin cuadrante: solo el largo.
        l.add(new Ev(W, at(12, 30, 7, 55))); l.add(new Ev(R, at(12, 30, 16, 0))); l.add(new Ev(W, at(12, 31, 7, 55))); l.add(new Ev(R, at(12, 31, 16, 0)));
        l.add(new Ev(W, at(1, 1, 7, 55))); l.add(new Ev(R, at(1, 1, 16, 0))); l.add(new Ev(W, at(1, 2, 7, 55))); l.add(new Ev(R, at(1, 2, 16, 0))); l.add(new Ev(W, at(1, 4, 7, 0)));
        s = Engine.compute(l, at(1, 4, 8, 0), Z); eq("solo el del fin de semana", s.debts.size(), 1); eq("39 h", s.debts.get(0).rest, at(1, 2, 16, 0)); eq("6 h", Engine.hm(s.owed(), true), "6:00"); eq("sin infracciones", s.faults.size(), 0);
        // Si el fin de semana al final no se descansa, vuelve a contar el de entre semana.
        List<Ev> x = new ArrayList<>(l.subList(0, 19)); x.add(new Ev(R, at(1, 2, 16, 0))); x.add(new Ev(W, at(1, 3, 5, 0))); x.add(new Ev(R, at(1, 3, 14, 0))); x.add(new Ev(W, at(1, 4, 7, 0)));
        s = Engine.compute(x, at(1, 4, 8, 0), Z); eq("era el unico", s.debts.get(0).rest, at(12, 28, 6, 21)); eq("no es diario", s.daily.contains(at(12, 28, 6, 21)), false);
        // Hace falta para no pasar de seis dias entre semanales: no se quita.
        s = Engine.compute(l.subList(0, 12), now, Z, none, Engine.ahead(at(1, 2, 17, 0) + "|1|3|0|A|0\n" + at(1, 5, 7, 0) + "|1|4|0|B|0\n")); eq("mas de seis dias", s.daily.contains(at(12, 28, 6, 21)), false);
    }
}
