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
    static long m(long ms) { return ms / Engine.MIN; }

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
        System.out.println(n + " comprobaciones correctas");
    }
}
