package es.tacografo.descansos;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/** Lee las actividades de una tarjeta de conductor (1.ª y 2.ª generacion). Solo ordenes de lectura. */
final class Card {
    interface Link { byte[] apdu(byte[] cmd) throws IOException; }
    interface Progress { void at(int days); }

    static final long DAY = 24 * Engine.H;
    private static final byte[][] APPS = {
            {(byte) 0xFF, 'T', 'A', 'C', 'H', 'O'}, {(byte) 0xFF, 'S', 'M', 'R', 'D', 'T'}};

    static final class Result {
        List<Engine.Ev> events = new ArrayList<>();
        int days; boolean crew;
        List<Vehicle> vehicles = new ArrayList<>();
        /** Desde aqui la tarjeta ya no sabe nada. */
        long end;
    }

    /** Un camion usado con la tarjeta puesta, de cuando a cuando. */
    static final class Vehicle {
        final long first, last; final String plate;
        Vehicle(long first, long last, String plate) { this.first = first; this.last = last; this.plate = plate; }
    }

    private static final class Day {
        long date; boolean crew;
        List<Engine.Ev> changes = new ArrayList<>();
    }

    private final Link link;
    Card(Link link) { this.link = link; }

    private static boolean ok(byte[] r) { return r.length >= 2 && r[r.length - 2] == (byte) 0x90 && r[r.length - 1] == 0; }

    private boolean select(int p1, byte[] id) throws IOException {
        byte[] c = new byte[5 + id.length];
        c[1] = (byte) 0xA4; c[2] = (byte) p1; c[3] = 0x0C; c[4] = (byte) id.length;
        System.arraycopy(id, 0, c, 5, id.length);
        return ok(link.apdu(c));
    }

    private byte[] read(int off, int len) throws IOException {
        byte[] r = link.apdu(new byte[]{0, (byte) 0xB0, (byte) (off >> 8), (byte) off, (byte) len});
        if (!ok(r) || r.length != len + 2) throw new IOException("La tarjeta no deja leer las actividades");
        return r;
    }

    private static int u16(byte[] b, int i) { return (b[i] & 255) << 8 | b[i + 1] & 255; }

    Result readAll(long now, Progress p) throws IOException {
        TreeMap<Long, Day> days = new TreeMap<>();
        TreeMap<Long, Vehicle> used = new TreeMap<>();
        boolean any = false;
        for (byte[] app : APPS) {
            if (!select(4, app)) continue;
            if (!select(2, new byte[]{5, 1})) continue;
            byte[] id = read(0, 9);
            if (id[0] != 1) throw new IOException("Esta tarjeta no es de conductor");
            any = true;
            if (!select(2, new byte[]{5, 4})) continue;
            activities(u16(id, 5), now - Engine.KEEP, days, p);
            // La matricula es un extra: si esta parte no se deja leer, lo demas vale igual.
            try { if (select(2, new byte[]{5, 5})) vehicles(u16(id, 7), app[1] == 'T' ? 31 : 48, now - Engine.KEEP, used); }
            catch (IOException ignored) { }
        }
        if (!any) throw new IOException("No parece una tarjeta de tacógrafo");
        if (days.isEmpty()) throw new IOException("La tarjeta no tiene actividades de los últimos 56 días");
        Result r = build(new ArrayList<>(days.values()));
        for (Vehicle v : used.values()) // la del camion en el que sigue la tarjeta aun no tiene final
            r.vehicles.add(v == used.lastEntry().getValue() && v.last <= v.first ? new Vehicle(v.first, Math.max(v.first, r.end), v.plate) : v);
        return r;
    }

    /** Fichas de km (3+3), primer y ultimo uso (4+4), pais (1), matricula (1+13) y contador (2); en la 2.ª generacion, tambien el bastidor (17). */
    private void vehicles(int count, int size, long from, TreeMap<Long, Vehicle> out) throws IOException {
        int pos = u16(read(0, 2), 0);
        if (count < 1 || pos >= count) return;
        for (int n = 0; n < count; n++, pos = Math.floorMod(pos - 1, count)) {
            byte[] b = read(2 + pos * size, 29);
            long first = ((long) u16(b, 6) << 16 | u16(b, 8)) * 1000, last = ((long) u16(b, 10) << 16 | u16(b, 12)) * 1000;
            if (first == 0 || first == 0xFFFFFFFFL * 1000 || Math.max(first, last) < from) return;
            String plate = new String(b, 16, 13, java.nio.charset.StandardCharsets.ISO_8859_1).replaceAll("[^\\p{L}\\p{N} -]", " ").replaceAll("\\s+", " ").trim();
            if (!plate.isEmpty()) out.put(first, new Vehicle(first, last == 0xFFFFFFFFL * 1000 ? first : Math.max(first, last), plate));
        }
    }

    /** El fichero es circular: se recorre desde el dia mas reciente hacia atras, leyendo solo lo necesario. */
    private void activities(int size, long from, TreeMap<Long, Day> days, Progress p) throws IOException {
        if (size < 16 || size > 32_000) throw new IOException("Formato de tarjeta no reconocido");
        byte[] ptr = read(0, 4);
        int oldest = u16(ptr, 0), pos = u16(ptr, 2);
        byte[] buf = new byte[size];
        boolean[] have = new boolean[size / 200 + 1];
        if (pos >= size || oldest >= size) throw new IOException("Formato de tarjeta no reconocido");
        for (int n = 0; n < 400; n++) {
            byte[] h = ring(buf, have, pos, 12);
            int prev = u16(h, 0), len = u16(h, 2);
            long date = ((long) u16(h, 4) << 16 | u16(h, 6)) * 1000;
            if (len < 12 || len > size || date == 0) {
                if (n == 0 && date == 0) return; // tarjeta sin estrenar
                throw new IOException("Datos de la tarjeta no reconocidos");
            }
            if (date < from - DAY) return;
            byte[] b = ring(buf, have, pos, len);
            Day d = new Day();
            d.date = date;
            for (int i = 12; i + 1 < len; i += 2) {
                int v = u16(b, i), min = v & 0x7FF;
                if (min >= 1440) continue;
                boolean out = (v & 0x2000) != 0, c = (v & 0x4000) != 0;
                int[] map = {Engine.REST, Engine.AVAIL, Engine.WORK, Engine.DRIVE};
                if (!out && c) d.crew = true;
                // Sin tarjeta insertada solo vale lo anotado a mano por el conductor.
                d.changes.add(new Engine.Ev(out && !c ? Engine.UNKNOWN : map[v >> 11 & 3], date + min * Engine.MIN, c && !out));
            }
            Day old = days.get(date);
            if (old == null || d.changes.size() > old.changes.size()) days.put(date, d);
            p.at(days.size());
            if (prev == 0 || pos == oldest) return;
            pos = Math.floorMod(pos - prev, size);
        }
    }

    private byte[] ring(byte[] buf, boolean[] have, int pos, int len) throws IOException {
        byte[] r = new byte[len];
        for (int i = 0; i < len; i++) {
            int at = (pos + i) % buf.length, k = at / 200;
            if (!have[k]) {
                int n = Math.min(200, buf.length - k * 200);
                System.arraycopy(read(4 + k * 200, n), 0, buf, k * 200, n);
                have[k] = true;
            }
            r[i] = buf[at];
        }
        return r;
    }

    private static Result build(List<Day> days) {
        Result r = new Result();
        r.days = days.size();
        List<Engine.Ev> l = new ArrayList<>();
        long next = -1;
        for (Day d : days) {
            if (next >= 0 && d.date > next) l.add(new Engine.Ev(Engine.UNKNOWN, next)); // dias sin registro
            l.addAll(d.changes);
            if (d.changes.isEmpty()) l.add(new Engine.Ev(Engine.UNKNOWN, d.date));
            r.crew |= d.crew;
            next = d.date + DAY;
        }
        r.events = Engine.normalize(l);
        Engine.Ev last = r.events.get(r.events.size() - 1);
        r.end = last.start;
        if (last.type != Engine.UNKNOWN) for (Engine.Ev e : l) r.end = Math.max(r.end, e.start);
        return r;
    }

    /** Donde lo marcado en la app no es lo que dice la tarjeta: {desde, hasta, marcado, tarjeta}. Los ratos de menos de 5 min no cuentan. */
    static List<long[]> missed(List<Engine.Ev> app, List<Engine.Ev> card, long end) {
        List<long[]> r = new ArrayList<>();
        if (app.isEmpty() || card.isEmpty()) return r;
        java.util.TreeSet<Long> cut = new java.util.TreeSet<>();
        for (Engine.Ev e : app) cut.add(e.start);
        for (Engine.Ev e : card) cut.add(e.start);
        long from = Math.max(app.get(0).start, card.get(0).start);
        cut.add(end);
        Long a = cut.ceiling(from);
        for (Long b; a != null && a < end && (b = cut.higher(a)) != null; a = b) {
            int x = at(app, a), y = at(card, a);
            if (x == y || x == Engine.UNKNOWN || y == Engine.UNKNOWN) continue;
            long[] l = r.isEmpty() ? null : r.get(r.size() - 1);
            if (l != null && l[1] == a && l[2] == x && l[3] == y) l[1] = Math.min(b, end); else r.add(new long[]{a, Math.min(b, end), x, y});
        }
        r.removeIf(x -> x[1] - x[0] < 5 * Engine.MIN);
        return r;
    }

    private static int at(List<Engine.Ev> l, long t) { int r = Engine.UNKNOWN; for (Engine.Ev e : l) { if (e.start > t) break; r = e.type; } return r; }

    /** La tarjeta manda en lo que cubre; antes y despues se conserva lo marcado en la app. */
    static List<Engine.Ev> merge(Result c, List<Engine.Ev> local) {
        long first = c.events.get(0).start;
        List<Engine.Ev> l = new ArrayList<>(c.events);
        Engine.Ev atEnd = null, tail = l.get(l.size() - 1);
        for (Engine.Ev e : Engine.normalize(local)) {
            if (e.start < first || e.start > c.end) l.add(e);
            if (e.start <= c.end) atEnd = e;
        }
        if (tail.type == Engine.UNKNOWN && atEnd != null) {
            l.remove(tail);
            l.add(new Engine.Ev(atEnd.type, tail.start, atEnd.crew));
        }
        return Engine.normalize(fill(Engine.normalize(l), Engine.normalize(local)));
    }

    /** Dias sin tarjeta entre dos con ella, como los de furgon: si en la app se marco trabajo, vale lo marcado. Si no, queda el hueco. */
    private static List<Engine.Ev> fill(List<Engine.Ev> l, List<Engine.Ev> local) {
        List<Engine.Ev> out = new ArrayList<>();
        for (int i = 0; i < l.size(); i++) {
            Engine.Ev u = l.get(i);
            out.add(u);
            if (u.type != Engine.UNKNOWN || i + 1 == l.size()) continue;
            long end = l.get(i + 1).start;
            Engine.Ev at = null, next = null;
            boolean work = false;
            List<Engine.Ev> in = new ArrayList<>();
            for (Engine.Ev e : local) {
                if (e.start <= u.start) at = e;
                else if (e.start < end) { if (next == null) next = e; in.add(e); work |= e.type != Engine.REST && e.type != Engine.UNKNOWN; }
            }
            if (!work) continue;
            // Si en la app el fin de la jornada anterior se marco un poco tarde, manda la tarjeta: ya se descansaba.
            boolean late = at != null && at.type != Engine.REST && next.type == Engine.REST && next.start - u.start < Engine.H;
            out.set(out.size() - 1, at == null ? u : new Engine.Ev(late ? Engine.REST : at.type, u.start, at.crew));
            out.addAll(in);
        }
        return out;
    }

    static List<Engine.Ev> gapsAsRest(List<Engine.Ev> in) {
        List<Engine.Ev> l = new ArrayList<>();
        for (Engine.Ev e : in) l.add(e.type == Engine.UNKNOWN ? new Engine.Ev(Engine.REST, e.start) : e);
        return Engine.normalize(l);
    }
}
