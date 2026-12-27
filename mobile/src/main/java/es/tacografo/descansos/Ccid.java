package es.tacografo.descansos;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;

/** Protocolo CCID de los lectores USB genericos. Java puro: el USB real va detras de Pipe. */
final class Ccid {
    interface Pipe {
        void write(byte[] data) throws IOException;
        /** Un paquete USB; longitud 0 si llega vacio. */
        byte[] read(int timeoutMs) throws IOException;
    }

    static final class NoCard extends IOException {
        NoCard() { super("El lector no detecta la tarjeta. Métela con el chip hacia dentro."); }
    }

    private final Pipe pipe;
    private final int features;
    private int seq, iccStatus;
    private boolean t1;
    private int ns, nr;

    Ccid(Pipe pipe, int features) { this.pipe = pipe; this.features = features; }

    /** dwFeatures del descriptor CCID (tipo 0x21, 54 bytes) dentro de los descriptores USB. */
    static int features(byte[] d) {
        for (int i = 0; i + 1 < d.length && (d[i] & 255) > 0; i += d[i] & 255)
            if (d[i] == 0x36 && d[i + 1] == 0x21 && i + 44 <= d.length)
                return d[i + 40] & 255 | (d[i + 41] & 255) << 8 | (d[i + 42] & 255) << 16 | (d[i + 43] & 255) << 24;
        return 0x00020000 | 0x3A; // sin descriptor: lo mas habitual
    }

    private byte[] message(int type, int a, int b, int c, byte[] data, int expect) throws IOException {
        int mySeq = seq++ & 255;
        byte[] m = new byte[10 + data.length];
        m[0] = (byte) type; m[1] = (byte) data.length; m[2] = (byte) (data.length >> 8);
        m[6] = (byte) mySeq; m[7] = (byte) a; m[8] = (byte) b; m[9] = (byte) c;
        System.arraycopy(data, 0, m, 10, data.length);
        pipe.write(m);
        for (int tries = 0; tries < 200; tries++) {
            byte[] r = receive();
            if ((r[6] & 255) != mySeq || (r[0] & 255) != expect) continue; // resto de una orden anterior
            int st = (r[7] & 255) >> 6;
            iccStatus = r[7] & 3;
            if (st == 2) continue; // la tarjeta pide mas tiempo
            if (st == 1) {
                if (iccStatus == 2) throw new NoCard();
                throw new IOException("El lector ha dado el error " + (r[8] & 255));
            }
            return Arrays.copyOfRange(r, 10, r.length);
        }
        throw new IOException("El lector no responde");
    }

    private byte[] receive() throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int need = 10, empty = 0;
        while (b.size() < need) {
            byte[] p = pipe.read(10_000);
            if (p.length == 0 && ++empty > 5) throw new IOException("El lector no responde");
            b.write(p, 0, p.length);
            if (b.size() >= 10) {
                byte[] h = b.toByteArray();
                int len = h[1] & 255 | (h[2] & 255) << 8 | (h[3] & 255) << 16;
                if (len > 65_536) throw new IOException("Respuesta del lector no válida");
                need = 10 + len;
            }
        }
        return Arrays.copyOf(b.toByteArray(), need);
    }

    void powerOn() throws IOException {
        int level = features & 0x70000;
        if (level == 0) throw new IOException("Este lector trabaja en un modo que la app no admite");
        byte[] atr = null;
        IOException last = null;
        int[] volts = (features & 8) != 0 ? new int[]{0, 1, 2} : new int[]{1, 2, 3};
        for (int v : volts) {
            try { atr = message(0x62, v, 0, 0, new byte[0], 0x80); break; }
            catch (NoCard e) { throw e; }
            catch (IOException e) { last = e; try { powerOff(); } catch (IOException ignored) { } }
        }
        if (atr == null) throw last;
        if (atr.length < 2) throw new IOException("La tarjeta no responde. Límpiala y prueba otra vez");
        if (level != 0x10000) return; // el lector se encarga del protocolo
        parameters(atr);
    }

    private void parameters(byte[] atr) throws IOException {
        // Lectura del ATR: TA1, TC1, TA2, TC2 y los bytes propios de T=1.
        int i = 1, td = atr[i++] & 255, n = 1, proto = -1, first = -1;
        int ta1 = 0x11, tc1 = 0, ta2 = -1, tc2 = 10, ifsc = 32, bwi = 0x4D;
        while (true) {
            int y = td >> 4;
            if ((y & 1) != 0 && i < atr.length) { int x = atr[i++] & 255; if (n == 1) ta1 = x; else if (n == 2) ta2 = x; else if (proto == 1) ifsc = x; }
            if ((y & 2) != 0 && i < atr.length) { int x = atr[i++] & 255; if (n > 2 && proto == 1) bwi = x; }
            if ((y & 4) != 0 && i < atr.length) { int x = atr[i++] & 255; if (n == 1) tc1 = x; else if (n == 2) tc2 = x; }
            if ((y & 8) == 0 || i >= atr.length) break;
            td = atr[i++] & 255; proto = td & 15; n++;
            if (first < 0) first = proto;
        }
        if ((features & 0xC2) != 0) { // el lector ya ha negociado: preguntarle con que protocolo
            seqProtocol = -1;
            try { getParameters(); } catch (NoCard e) { throw e; } catch (IOException ignored) { }
            t1 = seqProtocol >= 0 ? seqProtocol == 1 : first == 1;
            return;
        }
        int use = ta2 >= 0 ? ta2 & 15 : Math.max(first, 0);
        int fidi = ta2 >= 0 ? ta1 : 0x11; // sin negociar se queda a velocidad basica: lento pero seguro
        int inv = atr[0] == 0x3F ? 2 : 0;
        t1 = use == 1;
        byte[] d = t1 ? new byte[]{(byte) fidi, (byte) (0x10 | inv), (byte) tc1, (byte) bwi, 0, (byte) ifsc, 0}
                : new byte[]{(byte) fidi, (byte) inv, (byte) tc1, (byte) tc2, 0};
        try { message(0x61, t1 ? 1 : 0, 0, 0, d, 0x82); }
        catch (NoCard e) { throw e; }
        catch (IOException ignored) { } // algunos lectores no lo admiten y ya estan bien configurados
    }

    private int seqProtocol = -1;

    private void getParameters() throws IOException {
        // 5 bytes = T=0, 7 bytes = T=1
        byte[] p = message(0x6C, 0, 0, 0, new byte[0], 0x82);
        seqProtocol = p.length == 7 ? 1 : p.length == 5 ? 0 : -1;
    }

    void powerOff() throws IOException { message(0x63, 0, 0, 0, new byte[0], 0x81); }

    private byte[] block(byte[] d) throws IOException { return message(0x6F, 0, 0, 0, d, 0x80); }

    /** Envia una orden corta y devuelve datos + SW1 SW2. */
    byte[] apdu(byte[] cmd) throws IOException {
        byte[] r = t1 ? exchangeT1(cmd) : block(cmd);
        if (r.length < 2) throw new IOException("Respuesta de la tarjeta incompleta");
        int sw1 = r[r.length - 2] & 255;
        if (sw1 == 0x6C) { byte[] c = cmd.clone(); c[c.length - 1] = r[r.length - 1]; return t1 ? exchangeT1(c) : block(c); }
        if (sw1 == 0x61 && r.length == 2) return apdu(new byte[]{0, (byte) 0xC0, 0, 0, r[1]});
        return r;
    }

    private static byte[] frame(int pcb, byte[] inf) {
        byte[] f = new byte[inf.length + 4];
        f[1] = (byte) pcb; f[2] = (byte) inf.length;
        System.arraycopy(inf, 0, f, 3, inf.length);
        for (int i = 0; i < f.length - 1; i++) f[f.length - 1] ^= f[i];
        return f;
    }

    private byte[] exchangeT1(byte[] cmd) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] send = frame(ns << 6, cmd); // nuestras ordenes caben siempre en un bloque
        int errors = 0;
        for (int guard = 0; guard < 400; guard++) {
            byte[] r = block(send);
            int x = 0;
            for (byte b : r) x ^= b;
            if (r.length < 4 || x != 0 || r.length != (r[2] & 255) + 4) {
                if (++errors > 3) throw new IOException("Fallo de comunicación con la tarjeta");
                send = frame(0x80 | nr << 4 | 1, new byte[0]);
                continue;
            }
            int pcb = r[1] & 255;
            byte[] inf = Arrays.copyOfRange(r, 3, r.length - 1);
            if ((pcb & 0x80) == 0) {
                if ((pcb >> 6 & 1) != nr) {
                    if (++errors > 3) throw new IOException("Fallo de comunicación con la tarjeta");
                    send = frame(0x80 | nr << 4, new byte[0]);
                    continue;
                }
                out.write(inf, 0, inf.length);
                nr ^= 1;
                if ((pcb & 0x20) == 0) { ns ^= 1; return out.toByteArray(); }
                send = frame(0x80 | nr << 4, new byte[0]);
            } else if ((pcb & 0xC0) == 0xC0) {
                if ((pcb & 0x20) != 0) throw new IOException("Fallo de comunicación con la tarjeta");
                send = frame(pcb | 0x20, inf); // peticion de la tarjeta (mas tiempo o tamaño): aceptarla
            } else {
                if (++errors > 3) throw new IOException("Fallo de comunicación con la tarjeta");
                send = out.size() == 0 ? frame(ns << 6, cmd) : frame(0x80 | nr << 4, new byte[0]);
            }
        }
        throw new IOException("La tarjeta no termina de responder");
    }
}
