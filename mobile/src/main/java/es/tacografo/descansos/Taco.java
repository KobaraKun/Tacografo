package es.tacografo.descansos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Conversacion con un tacografo inteligente de version 2 por su interfaz ITS, segun el documento publico «Smart Tachograph V2:
 * Transport protocol for ITS». Solo pide datos (servicio 22 de lectura): no hay ninguna orden que cambie algo. Sin Android, para poder probarlo.
 */
final class Taco {
    /** Lo que se pide. Tiempos en minutos, dos bytes; los demas, un byte. */
    static final int CARD = 0xF930, STATE = 0xF903, CONT = 0xF923, BREAK = 0xF925, SINCE = 0xF927, DAY = 0xF99A, WEEK = 0xF99B, TWO = 0xF938;
    static final int[] ASK = {CARD, STATE, CONT, BREAK, SINCE, DAY, WEEK, TWO};

    interface Out { void credits(int n); void fifo(byte[] packet); void done(); }

    /** Parte un mensaje en paquetes: el primero dice cuantos son (AA 01) y los demas, su numero (00 NN). */
    static List<byte[]> split(byte[] m, int size) {
        int room = size - 2, n = Math.max(1, (m.length + room - 1) / room);
        List<byte[]> l = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            byte[] d = Arrays.copyOfRange(m, i * room, Math.min(m.length, (i + 1) * room)), p = new byte[d.length + 2];
            p[0] = (byte) (i == 0 ? n : 0); p[1] = (byte) (i + 1);
            System.arraycopy(d, 0, p, 2, d.length);
            l.add(p);
        }
        return l;
    }

    static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(s.length() > 0 ? " " : "").append(String.format("%02X", x));
        return s.toString();
    }

    /** Una sesion abierta: pide los datos de uno en uno y espera cada respuesta. */
    static final class Session {
        private static final long QUIET = 400, WAIT = 3000;
        final Map<Integer, byte[]> got = new LinkedHashMap<>();
        final Map<Integer, Integer> refused = new LinkedHashMap<>();
        private final Out out;
        private final int size;
        private final List<byte[]> queue = new ArrayList<>();
        private byte[] in = new byte[0];
        private int credits, total, next, at = -1;
        private long last, deadline;
        boolean closed, finished, denied;

        Session(Out out, int size) { this.out = out; this.size = size; }

        /** El otro lado deja mandar n paquetes mas; FF es que no quiere o que cierra. */
        void onCredits(int n, long now) {
            if (n == 0xFF) { closed = true; denied = at < 0; return; }
            credits += n;
            last = now;
            flush();
        }

        boolean open() { return credits > 0 || at >= 0; }

        private void flush() { while (credits > 0 && !queue.isEmpty()) { credits--; out.fifo(queue.remove(0)); } }

        void onFifo(byte[] p, long now) {
            last = now;
            out.credits(1); // por cada paquete recibido se deja mandar otro
            if (p.length < 2) return;
            int a = p[0] & 255, b = p[1] & 255;
            if (a > 0 && b == 1) { total = a; next = 1; in = new byte[0]; }
            if (total == 0 || b != next) { total = 0; return; } // paquete suelto: se ignora
            int n = in.length;
            in = Arrays.copyOf(in, n + p.length - 2);
            System.arraycopy(p, 2, in, n, p.length - 2);
            if (next++ < total) return;
            total = 0;
            answer(in, now);
        }

        private void answer(byte[] m, long now) {
            if (at < 0 || at >= ASK.length) return;
            int id = ASK[at];
            if (m.length >= 3 && (m[0] & 255) == 0x7F && m[1] == 0x22) {
                if ((m[2] & 255) == 0x78) { deadline = now + WAIT; return; } // esta en ello
                refused.put(id, m[2] & 255);
            } else if (m.length >= 4 && m[0] == 0x62 && ((m[1] & 255) << 8 | m[2] & 255) == id) got.put(id, Arrays.copyOfRange(m, 3, m.length));
            else return;
            deadline = 0;
        }

        /** Cada poco: manda la siguiente pregunta cuando toca. Con prisas, el tacografo corta. */
        void tick(long now) {
            if (closed || finished) return;
            if (deadline > 0) {
                if (now < deadline) return;
                refused.put(ASK[at], -1);
                deadline = 0;
            }
            if (at < 0 && credits == 0 || now - last < QUIET || !queue.isEmpty()) return;
            if (++at == ASK.length) { finished = true; out.done(); return; }
            queue.addAll(split(new byte[]{0x22, (byte) (ASK[at] >> 8), (byte) ASK[at]}, size));
            deadline = now + WAIT;
            last = now;
            flush();
        }

        /** Minutos, o -1 si no lo ha dado o dice que no lo tiene. */
        int minutes(int id) {
            byte[] b = got.get(id);
            if (b == null || b.length != 2) return -1;
            int v = (b[0] & 255) << 8 | b[1] & 255;
            return v >= 0xFA00 ? -1 : v;
        }

        /** Actividad en el orden de Engine; -1 si no se sabe. */
        int state() {
            byte[] b = got.get(STATE);
            if (b == null || b.length < 1) return -1;
            int v = b[0] & 7;
            return v > 3 ? -1 : new int[]{Engine.REST, Engine.AVAIL, Engine.WORK, Engine.DRIVE}[v];
        }
    }

    private Taco() { }
}
