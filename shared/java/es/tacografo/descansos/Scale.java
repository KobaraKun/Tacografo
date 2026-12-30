package es.tacografo.descansos;

import java.util.ArrayList;
import java.util.List;

/** La escala del velocimetro segun lo que se esta haciendo. Sin Android, para poder probarla. */
final class Scale {
    private static final long H = Engine.H, MIN = Engine.MIN;
    static final int WARN = 0, BAD = 1, GOOD = 2;

    /** Hasta donde llega, cuanto se lleva y cada cuanto va un numero (y una raya pequeña en medio). */
    final long max, value, step;
    /** Tramos de aviso: {desde, hasta, clase}. */
    final long[][] zones;

    private Scale(long max, long value, long step, long[]... zones) { this.max = max; this.value = Math.max(0, value); this.step = step; this.zones = zones; }

    static Scale of(Engine.Status s, long now) {
        if (s.empty) return new Scale(9 * H, 0, 3 * H);
        if (s.goal) {
            long e = s.elapsed;
            if (e < 45 * MIN && s.mainAt - s.actStart <= 45 * MIN) return new Scale(45 * MIN, e, 15 * MIN);
            if (e < 12 * H) return s.split ? new Scale(12 * H, e, 3 * H, new long[]{9 * H, 12 * H, GOOD})
                    : new Scale(12 * H, e, 3 * H, new long[]{9 * H, 11 * H, WARN}, new long[]{11 * H, 12 * H, GOOD});
            if (e < 48 * H) return new Scale(48 * H, e, 12 * H, new long[]{24 * H, 45 * H, WARN}, new long[]{45 * H, 48 * H, GOOD});
            long m = (e / (24 * H) + 1) * 24 * H;
            return new Scale(m, e, m > 168 * H ? m / 6 : 24 * H, new long[]{45 * H, m, GOOD});
        }
        long t = Math.max(H, s.mainAt - s.mainFrom);
        long step = t <= 6 * H ? H : t <= 16 * H ? 3 * H : t <= 30 * H ? 6 * H : t <= 60 * H ? 12 * H : 24 * H;
        return new Scale(t, now - s.mainFrom, step, new long[]{t * 80 / 100, t * 93 / 100, WARN}, new long[]{t * 93 / 100, t, BAD});
    }

    /** Descansando con lo suyo ya hecho: lo que falta para salir. */
    static Scale exit(Engine.Status s, long exit, long now) {
        long t = Math.max(H, exit - s.actStart), low = t > 24 * H ? 24 * H : 9 * H, full = t > 24 * H ? 45 * H : s.split ? 9 * H : 11 * H;
        List<long[]> z = new ArrayList<>();
        if (Math.min(full, t) > low) z.add(new long[]{low, Math.min(full, t), WARN});
        if (t > full) z.add(new long[]{full, t, GOOD});
        return new Scale(t, now - s.actStart, 3 * H, z.toArray(new long[0][]));
    }

    /** De 0 a 1. */
    float part(long t) { return Math.max(0, Math.min(1, t / (float) max)); }

    static float angle(float part) { return -125 + 250 * part; }

    /** Los numeros: horas, o minutos en la pausa. */
    String label(long t) { return "" + (step < H ? t / MIN : t / H); }
}
