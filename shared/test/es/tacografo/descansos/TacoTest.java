package es.tacografo.descansos;

import java.util.*;

/** Tacografo simulado: da permisos, contesta en trozos, tarda, niega datos y corta si se le mete prisa. */
public class TacoTest {
    static int n;
    static void eq(String w, Object a, Object b) { n++; if (!String.valueOf(a).equals(String.valueOf(b))) throw new AssertionError(w + ": " + a + " y no " + b); }
    static byte[] b(int... v) { byte[] r = new byte[v.length]; for (int i = 0; i < v.length; i++) r[i] = (byte) v[i]; return r; }

    static class Sim implements Taco.Out {
        Taco.Session s; long now = 1000, lastReply = 0; int mine = 1, room = 20, asked; boolean done, pending; final Deque<byte[]> out = new ArrayDeque<>();
        Map<Integer, byte[]> data = new HashMap<>();
        public void credits(int k) { mine += k; }
        public void done() { done = true; }
        public void fifo(byte[] p) {
            eq("sin prisas", now - lastReply >= 400, true); eq("cabecera", p[0] + " " + p[1], "1 1"); eq("solo lee", p[2], 0x22); asked++;
            int id = (p[3] & 255) << 8 | p[4] & 255;
            if (id == Taco.BREAK && !pending) { pending = true; out.addAll(Taco.split(b(0x7F, 0x22, 0x78), room)); }
            byte[] d = data.get(id);
            byte[] m = d == null ? b(0x7F, 0x22, 0x31) : new byte[d.length + 3];
            if (d != null) { m[0] = 0x62; m[1] = p[3]; m[2] = p[4]; System.arraycopy(d, 0, m, 3, d.length); }
            if (id != Taco.WEEK) out.addAll(Taco.split(m, room)); // a esta no contesta
        }
        void run(long ms) {
            for (long e = now + ms; now < e; now += 50) {
                s.tick(now);
                if (!out.isEmpty() && mine > 0) { mine--; lastReply = now; s.onCredits(1, now); s.onFifo(out.poll(), now); }
            }
        }
    }

    public static void main(String[] a) {
        byte[] m = new byte[45]; for (int i = 0; i < 45; i++) m[i] = (byte) i;
        List<byte[]> l = Taco.split(m, 20); eq("trozos", l.size(), 3); eq("primero", l.get(0)[0] + " " + l.get(0)[1], "3 1"); eq("tercero", l.get(2)[0] + " " + l.get(2)[1] + " " + l.get(2).length, "0 3 11");
        for (int room : new int[]{20, 4}) {
            Sim t = new Sim(); t.room = room; t.s = new Taco.Session(t, 20);
            t.data.put(Taco.CARD, b(1)); t.data.put(Taco.STATE, b(2)); t.data.put(Taco.CONT, b(0, 72)); t.data.put(Taco.BREAK, b(0, 20)); t.data.put(Taco.DAY, b(0, 185)); t.data.put(Taco.TWO, b(0x09, 0x10)); t.data.put(Taco.WEEK, b(0, 1));
            t.s.tick(t.now); eq("sin permiso no pregunta", t.asked, 0);
            t.s.onCredits(2, t.now); t.run(20_000);
            eq("acaba", t.done && t.s.finished, true); eq("una vez cada dato", t.asked, Taco.ASK.length);
            eq("actividad", t.s.state(), Engine.WORK); eq("seguida", t.s.minutes(Taco.CONT), 72); eq("pausa, tras esperar", t.s.minutes(Taco.BREAK), 20); eq("hoy", t.s.minutes(Taco.DAY), 185); eq("dos semanas", t.s.minutes(Taco.TWO), 2320);
            eq("no lo tiene", t.s.minutes(Taco.SINCE) + " " + t.s.refused.get(Taco.SINCE), "-1 49"); eq("no contesta", t.s.minutes(Taco.WEEK) + " " + t.s.refused.get(Taco.WEEK), "-1 -1");
        }
        Sim t = new Sim(); t.s = new Taco.Session(t, 20); t.s.onCredits(0xFF, 0); eq("rechazo", t.s.closed && t.s.denied, true); t.run(5000); eq("no insiste", t.asked, 0);
        t = new Sim(); t.s = new Taco.Session(t, 20); t.s.got.put(Taco.CONT, b(0xFF, 0xFF)); eq("no disponible", t.s.minutes(Taco.CONT), -1);
        t.s.got.put(Taco.STATE, b(7)); eq("actividad desconocida", t.s.state(), -1); t.s.got.put(Taco.STATE, b(3)); eq("conduce", t.s.state(), Engine.DRIVE);
        t.s.onFifo(b(0, 2, 9), 0); t.s.onFifo(new byte[0], 0); eq("paquete suelto", t.s.closed, false);
        System.out.println(n + " comprobaciones correctas");
    }
}
