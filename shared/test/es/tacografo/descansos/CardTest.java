package es.tacografo.descansos;

import java.io.*;
import java.util.*;

/** Lector y tarjeta simulados: comprueba CCID, T=0, T=1, lectura circular y mezcla con la app. */
public class CardTest {
    static int n;
    static void eq(String w, Object a, Object b) { n++; if (!Objects.equals(a, b)) throw new AssertionError(w + ": " + a + " != " + b); }

    static final long D0 = 1_797_811_200_000L / Card.DAY * Card.DAY;
    static int ch(boolean crew, boolean out, int act, int min) { return (crew ? 0x4000 : 0) | (out ? 0x2000 : 0) | act << 11 | min; }

    static byte[] file(int size, int start, long[] dates, int[][] ch) {
        byte[] f = new byte[size + 4]; int pos = start, prev = 0, newest = start;
        for (int i = 0; i < dates.length; i++) {
            ByteArrayOutputStream b = new ByteArrayOutputStream(); int len = 12 + ch[i].length * 2; long s = dates[i] / 1000;
            for (int v : new int[]{prev, len, (int) (s >> 16), (int) s & 0xFFFF, i, 500}) { b.write(v >> 8); b.write(v); }
            for (int v : ch[i]) { b.write(v >> 8); b.write(v); }
            for (byte x : b.toByteArray()) { f[4 + pos] = x; pos = (pos + 1) % size; }
            newest = Math.floorMod(pos - len, size); prev = len;
        }
        f[0] = (byte) (start >> 8); f[1] = (byte) start; f[2] = (byte) (newest >> 8); f[3] = (byte) newest;
        return f;
    }

    static class SimCard {
        byte[][] act = new byte[2][], veh = new byte[2][]; int type = 1, app = -1, ef; Set<Integer> ins = new TreeSet<>();
        byte[] apdu(byte[] c) {
            ins.add(c[1] & 255);
            if (c[1] == (byte) 0xA4) {
                if (c[2] == 4) { int a = c[6] == 'T' ? 0 : 1; if (act[a] == null) return sw(0x6A82); app = a; ef = 0; }
                else { ef = (c[5] & 255) << 8 | c[6] & 255; if (ef == 0x505 && veh[app] == null) return sw(0x6A82); }
                return sw(0x9000);
            }
            byte[] f; int size = act[app].length - 4;
            if (ef == 0x501) f = new byte[]{(byte) type, 0, 0, 12, 24, (byte) (size >> 8), (byte) size, 0, 84, 112};
            else if (ef == 0x505) f = veh[app];
            else f = act[app];
            int off = (c[2] & 255) << 8 | c[3] & 255, len = c[4] & 255;
            if (off + len > f.length) return sw(0x6700);
            byte[] r = Arrays.copyOfRange(f, off, off + len + 2); r[len] = (byte) 0x90; r[len + 1] = 0; return r;
        }
        static byte[] sw(int v) { return new byte[]{(byte) (v >> 8), (byte) v}; }
    }

    /** Vehiculos usados: size 31 en la 1.ª generacion y 48 en la 2.ª; newest es la posicion del mas reciente. */
    static byte[] vehicles(int size, int newest, Object[]... v) {
        byte[] f = new byte[2 + 84 * size]; f[1] = (byte) newest;
        for (int i = 0; i < v.length; i++) {
            int at = 2 + Math.floorMod(newest - i, 84) * size;
            for (int k = 0; k < 2; k++) { long s = (Long) v[i][k] / 1000; for (int j = 0; j < 4; j++) f[at + 6 + k * 4 + j] = (byte) (s >> 24 - 8 * j); }
            f[at + 14] = 15; f[at + 15] = 1; byte[] p = String.format("%-13s", v[i][2]).getBytes(java.nio.charset.StandardCharsets.ISO_8859_1); System.arraycopy(p, 0, f, at + 16, 13);
        }
        return f;
    }

    /** Lector con paquetes de 64 bytes, peticiones de tiempo y, si toca, T=1 con respuestas en trozos de 32. */
    static class SimReader implements Ccid.Pipe {
        final SimCard card; final boolean t1, noCard; final Deque<byte[]> q = new ArrayDeque<>();
        byte[] pend; int off, cns; int count;
        SimReader(SimCard c, boolean t1, boolean noCard) { card = c; this.t1 = t1; this.noCard = noCard; }
        void reply(int type, int seq, int st, byte[] d) {
            byte[] m = new byte[10 + d.length]; m[0] = (byte) type; m[1] = (byte) d.length; m[2] = (byte) (d.length >> 8);
            m[6] = (byte) seq; m[7] = (byte) st; System.arraycopy(d, 0, m, 10, d.length);
            for (int i = 0; i < m.length; i += 64) q.add(Arrays.copyOfRange(m, i, Math.min(m.length, i + 64)));
            if (m.length % 64 == 0) q.add(new byte[0]);
        }
        public void write(byte[] m) {
            int seq = m[6]; byte[] d = Arrays.copyOfRange(m, 10, m.length);
            switch (m[0] & 255) {
                case 0x62: if (noCard) reply(0x80, seq, 0x42, new byte[0]);
                    else reply(0x80, seq, 0, t1 ? new byte[]{0x3B, (byte) 0x80, (byte) 0x81, 0x31, 0x20, 0x45, 0} : new byte[]{0x3B, 0x10, 0x11}); break;
                case 0x61: eq("tam. parametros", d.length, t1 ? 7 : 5); reply(0x82, seq, 0, d); break;
                case 0x63: reply(0x81, seq, 1, new byte[0]); break;
                default:
                    if (++count % 5 == 0) reply(0x80, seq, 0x80, new byte[0]);
                    reply(0x80, seq, 0, t1 ? t1(d) : card.apdu(d));
            }
        }
        byte[] t1(byte[] f) {
            int x = 0; for (byte b : f) x ^= b; eq("LRC", x, 0);
            int pcb = f[1] & 255;
            if ((pcb & 0x80) == 0) { pend = card.apdu(Arrays.copyOfRange(f, 3, f.length - 1)); off = 0;
                if (count % 7 == 0) return fr(0xC3, new byte[]{1}); }
            else if (pcb != 0xE3) eq("R pide el siguiente", pcb >> 4 & 1, cns);
            int e = Math.min(pend.length, off + 32); byte[] inf = Arrays.copyOfRange(pend, off, e); off = e;
            byte[] r = fr(cns << 6 | (e < pend.length ? 0x20 : 0), inf); cns ^= 1; return r;
        }
        static byte[] fr(int pcb, byte[] inf) { byte[] r = new byte[inf.length + 4]; r[1] = (byte) pcb; r[2] = (byte) inf.length;
            System.arraycopy(inf, 0, r, 3, inf.length); for (int i = 0; i < r.length - 1; i++) r[r.length - 1] ^= r[i]; return r; }
        public byte[] read(int ms) throws IOException { if (q.isEmpty()) throw new IOException("nada"); return q.poll(); }
    }

    static Card.Result read(SimCard c, int features, boolean t1) throws IOException {
        Ccid cc = new Ccid(new SimReader(c, t1, false), features); cc.powerOn();
        return new Card(cc::apdu).readAll(D0 + 5 * Card.DAY, x -> { });
    }
    static String error(SimCard c, boolean noCard) {
        try { Ccid cc = new Ccid(new SimReader(c, false, noCard), 0x10000); cc.powerOn(); new Card(cc::apdu).readAll(D0, x -> { }); return null; }
        catch (IOException e) { return e.getMessage(); }
    }

    public static void main(String[] a) throws IOException {
        long M = Engine.MIN;
        // dia 0 completo; dia 1 con tarjeta fuera desde las 18:00; dia 2 sin registro; dia 3 en marcha
        List<Integer> many = new ArrayList<>(); many.add(ch(false, false, 0, 0));
        for (int i = 0; i < 160; i++) many.add(ch(false, false, i % 2 == 0 ? 3 : 2, 300 + i * 5));
        many.add(ch(false, false, 0, 1200));
        int[] d0 = many.stream().mapToInt(i -> i).toArray();
        int[] d1 = {ch(false, false, 0, 0), ch(false, false, 2, 360), ch(false, false, 3, 370), ch(false, true, 0, 1080)};
        int[] d3 = {ch(false, true, 0, 0), ch(true, true, 0, 60), ch(false, false, 1, 480), ch(false, false, 3, 500), ch(false, true, 0, 900)};
        long[] dates = {D0, D0 + Card.DAY, D0 + 3 * Card.DAY};
        int[][] c = {d0, d1, d3};
        String ref = null;
        for (int mode = 0; mode < 4; mode++) {
            SimCard s = new SimCard();
            s.act[mode == 3 ? 1 : 0] = file(1000, 900, dates, c); // da la vuelta al final del fichero
            if (mode == 3) s.act[0] = file(1000, 0, new long[]{D0}, new int[][]{{ch(false, false, 0, 0)}});
            int ap = mode == 3 ? 1 : 0; // el ultimo sigue puesto: aun no tiene final. El mas viejo se sale de los 56 dias
            s.veh[ap] = vehicles(ap == 0 ? 31 : 48, 1, new Object[]{D0 + 3 * Card.DAY + 480 * M, D0 + 3 * Card.DAY + 480 * M, "1234 BCD"}, new Object[]{D0 + Card.DAY + 360 * M, D0 + Card.DAY + 1080 * M, "5678FGH"}, new Object[]{D0 - 90 * Card.DAY, D0 - 90 * Card.DAY + 60 * M, "0000AAA"});
            Card.Result r = read(s, mode == 2 ? 0x20002 : 0x10000, mode == 1);
            String t = Engine.encode(r.events);
            if (ref == null) ref = t; eq("igual en modo " + mode, t, ref);
            eq("dias", r.days, 3); eq("fin", r.end, D0 + 3 * Card.DAY + 900 * M); eq("equipo", r.crew, false);
            eq("dos camiones", r.vehicles.size(), 2); eq("matricula", r.vehicles.get(0).plate, "5678FGH"); eq("el actual", r.vehicles.get(1).plate, "1234 BCD");
            eq("hasta el ultimo dato", r.vehicles.get(1).last, r.end); eq("fin del otro", r.vehicles.get(0).last, D0 + Card.DAY + 1080 * M);
            eq("solo SELECT y READ", s.ins.toString(), "[164, 176]");
            List<Engine.Ev> e = r.events; int z = e.size();
            eq("ultimo", e.get(z - 1).type, Engine.UNKNOWN); eq("conduce", e.get(z - 2).type, Engine.DRIVE);
            eq("disponible", e.get(z - 3).type, Engine.AVAIL); eq("manual descanso", e.get(z - 4).type, Engine.REST);
            eq("manual hora", e.get(z - 4).start, D0 + 3 * Card.DAY + 60 * M);
            eq("hueco desde", e.get(z - 5).start, D0 + Card.DAY + 1080 * M); eq("hueco", e.get(z - 5).type, Engine.UNKNOWN);
            long end = r.end;
            List<Engine.Ev> local = List.of(new Engine.Ev(1, D0 - 1000 * M), new Engine.Ev(0, D0 + 10 * M), new Engine.Ev(3, end - M), new Engine.Ev(0, end + 700 * M));
            List<Engine.Ev> m = Card.merge(r, local); z = m.size();
            eq("conserva anterior", m.get(0).start, D0 - 1000 * M); eq("conserva posterior", m.get(z - 1).start, end + 700 * M);
            eq("rellena final", m.get(z - 2).type, Engine.REST); eq("desde el fin", m.get(z - 2).start, end);
            for (Engine.Ev x : Card.gapsAsRest(m)) eq("sin huecos", x.type == Engine.UNKNOWN, false);
            // Furgon, sin tarjeta, en medio del hueco: lo marcado en la app se queda y el resto sigue siendo descanso.
            long gap = D0 + Card.DAY + 1080 * M, van = D0 + 2 * Card.DAY + 360 * M;
            List<Engine.Ev> v = Card.merge(r, List.of(new Engine.Ev(1, D0 + 10 * M), new Engine.Ev(3, gap + 5 * M), new Engine.Ev(1, van), new Engine.Ev(3, van + 480 * M)));
            List<String> got = new ArrayList<>();
            for (Engine.Ev x : v) if (x.start >= gap && x.start < D0 + 3 * Card.DAY + 60 * M) got.add(x.type + "@" + (x.start - gap) / M);
            eq("furgon se queda", got.toString(), "[3@0, 1@720, 3@1200]");
            eq("solo descanso sigue hueco", Card.merge(r, List.of(new Engine.Ev(3, gap + 5 * M))).stream().anyMatch(x -> x.type == Engine.UNKNOWN && x.start == gap), true);
            eq("sin app queda hueco", Card.merge(r, new ArrayList<>()).get(Card.merge(r, new ArrayList<>()).size() - 1).type, Engine.UNKNOWN);
        }
        SimCard cw = new SimCard();
        cw.act[0] = file(1000, 0, new long[]{D0}, new int[][]{{ch(false, false, 0, 0), ch(true, false, 1, 300), ch(true, false, 3, 400), ch(true, true, 2, 600)}});
        Card.Result cr = read(cw, 0x10000, false);
        eq("equipo en tarjeta", cr.crew, true); eq("disp. equipo", cr.events.get(1).crew, true); eq("cond. equipo", cr.events.get(2).crew, true); eq("manual no", cr.events.get(3).crew, false);
        SimCard s = new SimCard(); eq("otra tarjeta", error(s, false), "No parece una tarjeta de tacógrafo");
        eq("sin tarjeta", error(s, true).startsWith("El lector no detecta"), true);
        s.act[0] = file(1000, 0, dates, c); s.type = 4; eq("empresa", error(s, false), "Esta tarjeta no es de conductor");
        byte[] desc = new byte[18 + 54]; desc[0] = 18; desc[1] = 1; desc[18] = 0x36; desc[19] = 0x21; desc[18 + 42] = 1;
        eq("descriptor", Ccid.features(desc), 0x10000);
        // Lo que se marco mal, comparado con la tarjeta.
        long c0 = 1_800_000_000_000L, mi = Engine.MIN; List<Engine.Ev> ap = java.util.Arrays.asList(new Engine.Ev(1, c0), new Engine.Ev(3, c0 + 300 * mi)),
                ca = java.util.Arrays.asList(new Engine.Ev(1, c0), new Engine.Ev(0, c0 + 60 * mi), new Engine.Ev(1, c0 + 95 * mi), new Engine.Ev(0, c0 + 200 * mi), new Engine.Ev(1, c0 + 203 * mi), new Engine.Ev(3, c0 + 302 * mi));
        List<long[]> mm = Card.missed(ap, ca, c0 + 600 * mi);
        if (mm.size() != 1 || mm.get(0)[0] != c0 + 60 * mi || mm.get(0)[1] != c0 + 95 * mi || mm.get(0)[2] != 1 || mm.get(0)[3] != 0) throw new AssertionError("comparar: " + mm.size());
        if (!Card.missed(ca, ca, c0 + 600 * mi).isEmpty() || !Card.missed(new java.util.ArrayList<>(), ca, c0).isEmpty()) throw new AssertionError("comparar iguales");
        System.out.println(n + " comprobaciones de tarjeta correctas");
    }
}
