package es.tacografo.descansos;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Lo que el conductor apunta de cada dia (vehiculo, horas extra y nota) y la lista de vehiculos. Sin Android, para poder probarlo. */
final class Dias {
    /** Va sin apuntar matricula: ya ha contestado y no se le pregunta mas. */
    static final String NONE = "-";
    private static final int TRUCK = 0, VAN = 1, HIDDEN = 2;

    static final class Day {
        /** plate, from y to: el ultimo de ese dia; before: los de antes, en orden. */
        String plate = "", note = ""; int extra, from = NO, to = NO;
        final List<Use> before = new ArrayList<>();
        boolean blank() { return plate.isEmpty() && note.isEmpty() && extra == 0; }
    }

    /** Hora sin apuntar. */
    static final int NO = -9999;

    /** Un vehiculo en un dia. Las horas, en minutos desde las 0:00 de ese dia: de madrugada pasan de 1440 y la noche anterior son negativas. */
    static final class Use {
        final String plate; int from, to;
        Use(String plate, int from, int to) { this.plate = plate; this.from = from; this.to = to; }
        Use copy() { return new Use(plate, from, to); }
        /** «08:00 a 12:00»; vacio si no se sabe nada. */
        String hours() { return from == NO ? to == NO ? "" : "hasta las " + clock(to) : to == NO ? "desde las " + clock(from) : clock(from) + " a " + clock(to); }
    }
    static String clock(int m) { m = Math.floorMod(m, 1440); return String.format(Locale.ROOT, "%02d:%02d", m / 60, m % 60); }
    static int minutes(LocalDate d, LocalDateTime t) { return (int) java.time.Duration.between(d.atStartOfDay(), t).toMinutes(); }

    static final class Vehicle {
        final String plate; final boolean van; int uses; LocalDate last;
        Vehicle(String plate, boolean van) { this.plate = plate; this.van = van; }
    }

    final TreeMap<LocalDate, Day> days = new TreeMap<>();
    /** Los que ha puesto o quitado el conductor; los demas salen de la tarjeta. */
    private final Map<String, Integer> own = new LinkedHashMap<>();
    /** Matricula que apunto la tarjeta cada dia. */
    private final TreeMap<LocalDate, String> card = new TreeMap<>();
    /** Y todas las de cada dia, con sus horas. */
    private final TreeMap<LocalDate, List<Use>> cards = new TreeMap<>();

    static Dias parse(String days, String own, List<Card.Vehicle> used, Turnos t, ZoneId z) {
        Dias r = new Dias();
        for (String x : days.split("\n")) {
            String[] p = x.split("\\|", 4);
            if (p.length < 4) continue;
            try {
                Day d = new Day();
                fill(d, p[1]); d.extra = Integer.parseInt(p[2]); d.note = p[3];
                r.days.put(LocalDate.parse(p[0]), d);
            } catch (RuntimeException ignored) { }
        }
        for (String x : own.split("\n")) {
            String[] p = x.split("\\|", 2);
            if (p.length == 2 && !p[0].isEmpty()) r.own.put(p[0], p[1].equals("1") ? VAN : p[1].equals("2") ? HIDDEN : TRUCK);
        }
        for (Card.Vehicle v : used) for (LocalDate d : dates(v, t, z)) r.card.put(d, plate(v.plate));
        r.cards.putAll(uses(used, t, z));
        return r;
    }

    private static TreeMap<LocalDate, List<Use>> uses(List<Card.Vehicle> used, Turnos t, ZoneId z) {
        TreeMap<LocalDate, List<Use>> r = new TreeMap<>();
        List<Card.Vehicle> l = new ArrayList<>(used);
        l.sort((a, b) -> Long.compare(a.first, b.first));
        for (Card.Vehicle v : l) {
            List<LocalDate> on = dates(v, t, z);
            for (int i = 0; i < on.size(); i++) {
                LocalDate d = on.get(i);
                List<Use> u = r.computeIfAbsent(d, k -> new ArrayList<>());
                int to = i == on.size() - 1 && v.last > v.first ? minutes(d, at(v.last, z)) : NO;
                // Sacar la tarjeta y volver a meterla en el mismo no es cambiar de vehiculo.
                if (!u.isEmpty() && same(u.get(u.size() - 1).plate, plate(v.plate))) u.get(u.size() - 1).to = to;
                else u.add(new Use(plate(v.plate), i == 0 ? minutes(d, at(v.first, z)) : NO, to));
            }
        }
        return r;
    }

    /** "1234 BCD@480@720,FGH@720@": uno solo y sin horas es la matricula y nada mas, como siempre. */
    private static void fill(Day d, String s) {
        List<Use> l = new ArrayList<>();
        for (String x : s.split(",")) {
            String[] p = x.split("@", -1);
            if (!p[0].isEmpty()) l.add(new Use(p[0], p.length > 1 && !p[1].isEmpty() ? Integer.parseInt(p[1]) : NO, p.length > 2 && !p[2].isEmpty() ? Integer.parseInt(p[2]) : NO));
        }
        put(d, l);
    }

    private static String plates(Day d) {
        StringBuilder b = new StringBuilder();
        for (Use u : of(d)) b.append(b.length() > 0 ? "," : "").append(u.plate).append(u.from == NO && u.to == NO ? "" : "@" + (u.from == NO ? "" : u.from) + "@" + (u.to == NO ? "" : u.to));
        return b.toString();
    }

    private static List<Use> of(Day d) {
        List<Use> l = new ArrayList<>();
        if (d.plate.isEmpty()) return l;
        for (Use u : d.before) l.add(u.copy());
        l.add(new Use(d.plate, d.from, d.to));
        return l;
    }

    private static void put(Day d, List<Use> l) {
        d.before.clear();
        d.plate = ""; d.from = d.to = NO;
        for (Use u : l) {
            if (!d.plate.isEmpty() && same(d.plate, u.plate)) { d.to = u.to; continue; } // dos seguidos del mismo son uno
            if (!d.plate.isEmpty()) d.before.add(new Use(d.plate, d.from, d.to));
            d.plate = u.plate; d.from = u.from; d.to = u.to;
        }
    }

    /** Los vehiculos de ese dia, en orden y con las horas que se sepan. */
    List<Use> uses(LocalDate d) {
        Day x = days.get(d);
        if (x != null && !x.plate.isEmpty()) return of(x);
        List<Use> l = new ArrayList<>();
        for (Use u : cards.getOrDefault(d, new ArrayList<>())) l.add(u.copy());
        return l;
    }

    /** Lo mismo con los huecos rellenos: el primero empieza con la jornada, cada uno acaba al coger el siguiente y el ultimo, con la jornada. */
    List<Use> spans(LocalDate d, int start, int end) {
        List<Use> l = uses(d);
        for (int i = 0; i < l.size(); i++) {
            Use u = l.get(i);
            if (u.from == NO) u.from = i == 0 ? start : l.get(i - 1).to;
            if (u.to == NO) u.to = i < l.size() - 1 ? l.get(i + 1).from : end;
        }
        return l;
    }

    void set(LocalDate d, List<Use> l) { put(day(d), l); }

    /** Corrige el ultimo de ese dia; los de antes se quedan. */
    void fix(LocalDate d, String plate) {
        List<Use> l = uses(d);
        Use last = l.isEmpty() ? new Use("", NO, NO) : l.remove(l.size() - 1);
        l.add(new Use(plate, last.from, last.to));
        set(d, l);
    }

    /** Cambia de vehiculo a esa hora, sin borrar el que llevaba. */
    void change(LocalDate d, String plate, int from) {
        List<Use> l = uses(d);
        l.add(new Use(plate, l.isEmpty() ? NO : from, NO));
        set(d, l);
    }

    /** Las letras de cada uno, sin repetir. */
    List<String> marks(LocalDate d) {
        List<String> l = new ArrayList<>();
        for (Use u : uses(d)) if (!letters(u.plate).isEmpty() && !l.contains(letters(u.plate))) l.add(letters(u.plate));
        return l;
    }

    /** Dias de trabajo que cubre un uso de la tarjeta: puede durar mas de una noche si no se saca. */
    static List<LocalDate> dates(Card.Vehicle v, Turnos t, ZoneId z) {
        List<LocalDate> l = new ArrayList<>();
        LocalDate a = t.day(at(v.first, z)), b = at(Math.max(v.first, v.last - 1), z).toLocalDate();
        l.add(a);
        for (LocalDate d = a.plusDays(1); !d.isAfter(b) && l.size() < 40; d = d.plusDays(1)) {
            // Acabar de madrugada no es otro dia de trabajo.
            if (d.equals(b) && at(v.last, z).getHour() < 5) break;
            Turnos.Shift s = t.on(d);
            if (s == null || !s.free) l.add(d);
        }
        return l;
    }

    private static LocalDateTime at(long ms, ZoneId z) { return Instant.ofEpochMilli(ms).atZone(z).toLocalDateTime(); }

    /** Siempre igual escrita: «1234 BCD». Vale tambien solo con las letras. */
    static String plate(String s) {
        String x = s.toUpperCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
        return x.matches("[0-9]{4}[A-Z]{3}") ? x.substring(0, 4) + " " + x.substring(4) : x.length() > 12 ? x.substring(0, 12) : x;
    }

    /** Lo que se enseña en grande: las letras; las matriculas de otro formato, enteras. */
    static String letters(String plate) { return plate.equals(NONE) ? "" : plate.matches("[0-9]{4} [A-Z]{3}") ? plate.substring(5) : plate; }
    static String digits(String plate) { return plate.matches("[0-9]{4} [A-Z]{3}") ? plate.substring(0, 4) : ""; }

    /** «BCD» y «1234 BCD» son el mismo si uno se apunto solo con las letras. */
    static boolean same(String a, String b) { return a.equals(b) || !a.isEmpty() && letters(a).equals(letters(b)) && (digits(a).isEmpty() || digits(b).isEmpty()); }

    Day day(LocalDate d) { return days.computeIfAbsent(d, k -> new Day()); }

    /** Lo que se sabe seguro de ese dia: lo elegido o lo que apunto la tarjeta; "" si nada. */
    String known(LocalDate d) {
        Day x = days.get(d);
        return x != null && !x.plate.isEmpty() ? x.plate : card.getOrDefault(d, "");
    }

    /** Lo seguro y, si no lo hay, el de siempre en ese servicio. */
    String of(LocalDate d, Turnos t) {
        String k = known(d);
        if (!k.isEmpty()) return k;
        Turnos.Shift s = t.on(d);
        Turnos.Hours h = s == null || s.free ? null : t.services.get(s.service);
        return h == null || h.plate.isEmpty() || t.van(s) != h.van ? "" : h.plate;
    }

    private static String plain(String s) { return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toUpperCase(Locale.ROOT).trim(); }

    /** La matricula que hay en el nombre de un Bluetooth. word: la palabra que el conductor pone en los de la empresa.
     *  null: no es uno de sus vehiculos; "": lo es, pero no dice cual. */
    String heard(String name, String word, LocalDate today) {
        String n = plain(name), w = plain(word);
        boolean ours = !w.isEmpty() && java.util.regex.Pattern.compile("(?<![A-Z0-9])" + java.util.regex.Pattern.quote(w) + "(?![A-Z])").matcher(n).find();
        List<Vehicle> all = list(today);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?<![0-9])([0-9]{4})[^A-Z0-9]{0,2}([B-DF-HJ-NP-TV-Z]{3})(?![A-Z])").matcher(n);
        if (m.find()) {
            String p = m.group(1) + " " + m.group(2);
            for (Vehicle v : all) if (same(v.plate, p)) return p;
            if (ours) return p;
        }
        if (!ours) return null;
        for (String x : n.split("[^A-Z]+")) for (Vehicle v : all) if (x.length() == 3 && letters(v.plate).equals(x)) return v.plate;
        return "";
    }

    boolean van(String plate) {
        for (Map.Entry<String, Integer> e : own.entrySet()) if (same(e.getKey(), plate)) return e.getValue() == VAN;
        return false;
    }

    void add(String plate, boolean van) {
        own.keySet().removeIf(k -> same(k, plate));
        own.put(plate, van ? VAN : TRUCK);
    }

    /** Esta en la lista, aunque el conductor lo haya quitado. */
    boolean has(String plate) {
        for (String k : own.keySet()) if (same(k, plate)) return true;
        return fromCard(plate);
    }

    boolean fromCard(String plate) {
        for (String x : card.values()) if (same(x, plate)) return true;
        return false;
    }

    /** Cambia un vehiculo en todas partes: la lista, los dias apuntados y los servicios. old: "" si es nuevo; usual: donde es el de siempre. */
    void edit(String old, String plate, boolean van, java.util.Collection<String> usual, Turnos t, LocalDate today) {
        if (old.isEmpty()) for (Vehicle v : list(today)) if (same(v.plate, plate) && v.plate.length() > plate.length()) plate = v.plate;
        String was = old.isEmpty() ? plate : old;
        boolean driving = !known(today).isEmpty() && same(known(today), was);
        for (Day d : days.values()) {
            List<Use> l = new ArrayList<>();
            for (Use u : of(d)) l.add(same(u.plate, was) ? new Use(plate, u.from, u.to) : u);
            put(d, l);
        }
        own.keySet().removeIf(k -> same(k, was));
        add(plate, van);
        for (Map.Entry<String, Turnos.Hours> e : t.services.entrySet()) {
            Turnos.Hours h = e.getValue();
            if (usual.contains(e.getKey())) { h.plate = plate; h.van = van; }
            else if (same(h.plate, was) || same(h.plate, plate)) h.plate = "";
        }
        if (driving) t.drive(today, van);
    }

    /** Fuera de la lista y de los servicios. Los dias apuntados se quedan. */
    void drop(String plate, Turnos t) {
        hide(plate);
        for (Turnos.Hours h : t.services.values()) if (same(h.plate, plate)) h.plate = "";
    }

    void hide(String plate) {
        own.keySet().removeIf(k -> same(k, plate));
        own.put(plate, HIDDEN);
    }

    /** Los que se pueden elegir; delante, los que mas ha llevado en los dos ultimos meses. */
    List<Vehicle> list(LocalDate today) {
        List<Vehicle> l = new ArrayList<>();
        List<String> names = new ArrayList<>(card.values());
        for (Map.Entry<String, Integer> e : own.entrySet()) if (e.getValue() != HIDDEN) names.add(e.getKey());
        names.sort((a, b) -> b.length() - a.length()); // la entera antes que solo las letras
        for (String n : names) {
            boolean skip = false;
            for (Map.Entry<String, Integer> e : own.entrySet()) skip |= e.getValue() == HIDDEN && same(e.getKey(), n);
            for (Vehicle v : l) skip |= same(v.plate, n);
            if (!skip) l.add(new Vehicle(n, van(n)));
        }
        java.util.TreeSet<LocalDate> all = new java.util.TreeSet<>(days.keySet());
        all.addAll(card.keySet());
        for (LocalDate d : all.headSet(today)) for (Vehicle v : l) if (wore(d, v.plate)) {
            v.last = d;
            if (d.isAfter(today.minusDays(61))) v.uses++;
        }
        l.sort((a, b) -> a.uses != b.uses ? b.uses - a.uses : a.plate.compareTo(b.plate));
        return l;
    }

    private boolean wore(LocalDate d, String plate) { for (Use u : uses(d)) if (same(u.plate, plate)) return true; return false; }

    /** El furgon no pasa por la tarjeta: si ese dia llevo tambien un camion, los dos se quedan. La tarjeta manda sobre lo elegido a mano ese dia: es lo que de verdad condujo, y con tacografo. true si cambia el cuadrante. */
    boolean read(List<Card.Vehicle> fresh, Turnos t, ZoneId z) {
        boolean changed = false;
        TreeMap<LocalDate, List<Use>> now = uses(fresh, t, z);
        for (LocalDate d : now.keySet()) {
            List<Use> card = cards.getOrDefault(d, now.get(d)), vans = new ArrayList<>();
            Day x = days.get(d);
            if (x != null) {
                if (!x.before.isEmpty()) for (Use u : of(x)) if (van(u.plate)) vans.add(u);
                put(x, new ArrayList<>());
            }
            String last = card.get(card.size() - 1).plate;
            if (!vans.isEmpty()) {
                List<Use> l = new ArrayList<>(vans);
                for (Use u : card) if (!van(u.plate)) l.add(u.copy());
                l.sort((a, b) -> Integer.compare(a.from, b.from));
                put(x, l);
                last = x.plate;
            }
            changed |= t.drive(d, van(last));
        }
        return changed;
    }

    /** Si ese dia fue con furgon: por el vehiculo, si se sabe, o por el cuadrante. */
    boolean van(LocalDate d, Turnos t) {
        String k = known(d);
        Turnos.Shift s = t.on(d);
        for (Use u : uses(d)) if (van(u.plate)) return true;
        return letters(k).isEmpty() ? s != null && t.van(s) : van(k);
    }

    /** Para el reloj, el vehiculo de estos dias: "salida, igual que en Turnos.exits|letras". Los dias sin turno, con el inicio del dia. */
    String worn(LocalDate today, Turnos t, ZoneId z) {
        StringBuilder b = new StringBuilder();
        for (LocalDate d = today.minusDays(1); d.isBefore(today.plusDays(4)); d = d.plusDays(1)) {
            Turnos.Shift s = t.on(d);
            boolean free = s == null || s.free;
            String p = letters(free ? known(d) : of(d, t));
            java.time.LocalDateTime at = free ? null : t.start(s);
            if (!p.isEmpty()) b.append((at == null ? d.atStartOfDay() : at).atZone(z).toInstant().toEpochMilli()).append('|').append(clean(p)).append('\n');
        }
        return b.toString();
    }

    static String clean(String s) { return s.replace('\n', ' ').replace('|', ' ').trim(); }

    String days() {
        StringBuilder b = new StringBuilder();
        if (!days.isEmpty()) days.headMap(days.lastKey().minusYears(2)).clear();
        for (Map.Entry<LocalDate, Day> e : days.entrySet()) if (!e.getValue().blank())
            b.append(e.getKey()).append('|').append(plates(e.getValue())).append('|').append(e.getValue().extra).append('|').append(clean(e.getValue().note)).append('\n');
        return b.toString();
    }

    String own() {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Integer> e : own.entrySet()) b.append(e.getKey()).append('|').append(e.getValue()).append('\n');
        return b.toString();
    }

    /** Resumen del mes: dias trabajados hasta hoy (o previstos, si aun no ha llegado), de ellos con furgon, y minutos extra. */
    int[] month(LocalDate first, LocalDate today, Turnos t) {
        int[] r = new int[3];
        LocalDate end = first.plusMonths(1);
        for (LocalDate d = first; d.isBefore(end); d = d.plusDays(1)) {
            Turnos.Shift s = t.on(d);
            Day x = days.get(d);
            if (x != null) r[2] += x.extra;
            if (s == null || s.free || !first.isAfter(today) && d.isAfter(today)) continue;
            r[0]++;
            if (van(d, t)) r[1]++;
        }
        return r;
    }

    /** Los minutos extra apuntados entre dos dias (el segundo no cuenta), por servicio y de mas a menos. */
    java.util.LinkedHashMap<String, Integer> extras(LocalDate from, LocalDate to, Turnos t) {
        Map<String, Integer> m = new java.util.HashMap<>();
        for (Map.Entry<LocalDate, Day> e : days.entrySet()) {
            LocalDate d = e.getKey();
            if (e.getValue().extra == 0 || d.isBefore(from) || !d.isBefore(to)) continue;
            Turnos.Shift s = t.on(d);
            m.merge(s == null ? "Sin turno" : s.free ? "En día libre" : !s.service.isEmpty() ? s.service : s.route.isEmpty() ? "Sin turno" : "Ruta " + s.route, e.getValue().extra, Integer::sum);
        }
        java.util.LinkedHashMap<String, Integer> r = new java.util.LinkedHashMap<>();
        m.entrySet().stream().sorted((a, b) -> b.getValue().equals(a.getValue()) ? a.getKey().compareTo(b.getKey()) : b.getValue() - a.getValue()).forEach(e -> r.put(e.getKey(), e.getValue()));
        return r;
    }
    static int total(Map<String, Integer> m) { int n = 0; for (int x : m.values()) n += x; return n; }

    /** Los nombres cortos puestos a mano. */
    static final Map<String, String> SHORT = new java.util.concurrent.ConcurrentHashMap<>();

    /** Nombre de un servicio en una casilla pequeña: «1ª Faro y Molino» es «1ª Faro»; «Pequeños Mar», «P. Mar». */
    static String brief(String s) {
        String own = SHORT.get(s);
        if (own != null) return own;
        if (s.length() <= 8) return s;
        String[] w = s.split("[\\s-]+");
        if (w.length > 1 && w[0].length() <= 3) return w[0] + (s.charAt(w[0].length()) == '-' ? "-" : " ") + cut(w[1], 7 - w[0].length());
        return w.length > 1 ? w[0].charAt(0) + ". " + cut(w[w.length - 1], 5) : cut(s, 8);
    }

    private static String cut(String s, int n) { return s.length() <= n ? s : s.substring(0, n - 1) + "."; }
}
