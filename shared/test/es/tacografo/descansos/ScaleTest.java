package es.tacografo.descansos;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public class ScaleTest {
    private static final long H = Engine.H, M = Engine.MIN, T = 1_790_000_000_000L;
    private static int n;
    private static void eq(String what, Object a, Object b) { n++; if (!String.valueOf(a).equals(String.valueOf(b))) throw new AssertionError(what + ": " + a + " y no " + b); }
    private static Scale run(long... p) {
        List<Engine.Ev> l = new ArrayList<>(); long t = T;
        for (int i = 0; i < p.length; i += 2) { l.add(new Engine.Ev((int) p[i], t)); t += p[i + 1]; }
        return Scale.of(Engine.compute(l, t, ZoneId.of("Europe/Madrid")), t);
    }
    public static void main(String[] a) {
        Scale s = run(Engine.DRIVE, 160 * M); eq("4:30", s.max, 270 * M); eq("lleva 2:40", s.value, 160 * M); eq("cada hora", s.label(s.step * 2), "2"); eq("dos avisos", s.zones.length, 2);
        s = run(Engine.WORK, 4 * H); eq("13 h", s.max, 13 * H); eq("de 3 en 3", s.step, 3 * H); eq("lleva 4", s.value, 4 * H);
        s = run(Engine.DRIVE, 2 * H, Engine.REST, 20 * M); eq("pausa", s.max, 45 * M); eq("minutos", s.label(s.step), "15");
        s = run(Engine.WORK, H, Engine.REST, 7 * H); eq("noche", s.max, 12 * H); eq("lleva 7", s.value, 7 * H); eq("desde 9", s.zones[0][0], 9 * H);
        s = run(Engine.WORK, H, Engine.REST, 30 * H); eq("semanal", s.max, 48 * H); eq("cada 12", s.label(s.step), "12");
        s = run(Engine.WORK, H, Engine.REST, 60 * H); eq("tres dias", s.max, 72 * H); eq("no se sale", s.part(s.value) < 1, true);
        s = run(Engine.WORK, H, Engine.REST, 400 * H); eq("vacaciones", s.max, 408 * H); eq("pocos numeros", s.max / s.step <= 7, true);
        s = run(Engine.DRIVE, 300 * M); eq("pasado", s.part(s.value), "1.0"); eq("aguja al final", Scale.angle(1), "125.0"); eq("vacio", Scale.of(Engine.compute(new ArrayList<>(), T, ZoneId.of("Europe/Madrid")), T).value, 0L);
        System.out.println("ScaleTest: " + n + " comprobaciones");
    }
}
