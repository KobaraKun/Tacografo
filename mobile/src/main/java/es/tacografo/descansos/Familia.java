package es.tacografo.descansos;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/** Los turnos que se mandan a la familia, en un archivo de texto. Primera linea «Descansos familia 1»; luego "de|nombre", "cuando|fecha y hora",
 *  "servicio|hora|hora del sabado|n si sale la noche antes|nombre" y "dia|fecha|1 si libra|hora de ese dia o -1|servicio".
 *  No lleva rutas, vehiculos, notas ni horas extra. Sin Android, para poder probarlo. */
final class Familia {
    private static final String HEAD = "Descansos familia ";
    static final int VERSION = 1, MAX = 200_000;

    String name = "";
    LocalDateTime when;
    /** Es de una version posterior de la app: hay que actualizar para leerlo. */
    boolean newer;
    final Turnos t = new Turnos();

    private static String clean(String s) { return s.replaceAll("[|\\p{Cntrl}]", " ").trim(); }

    private static String cut(String s) { s = clean(s); return s.length() > 60 ? s.substring(0, 60) : s; }

    /** Las semanas del cuadrante desde esta; vacio si no hay ninguna. */
    static String write(Turnos t, LocalDate today, String name, LocalDateTime now) {
        List<LocalDate> weeks = t.sheet(today);
        if (weeks.isEmpty()) return "";
        StringBuilder b = new StringBuilder(HEAD + VERSION + "\nde|" + clean(name) + "\ncuando|" + now.truncatedTo(ChronoUnit.MINUTES) + "\n");
        // Todos y en su orden, para que cada servicio salga del mismo color en los dos moviles.
        for (Map.Entry<String, Turnos.Hours> e : t.services.entrySet())
            b.append("servicio|").append(e.getValue().normal).append('|').append(e.getValue().saturday).append('|').append(e.getValue().before ? "n" : "").append('|').append(clean(e.getKey())).append('\n');
        for (Turnos.Shift s : t.days.subMap(weeks.get(0), weeks.get(weeks.size() - 1).plusWeeks(1)).values())
            b.append("dia|").append(s.date).append('|').append(s.free ? 1 : 0).append('|').append(s.minute).append('|').append(clean(s.service)).append('\n');
        return b.toString();
    }

    private static int minute(String s) { int m = Integer.parseInt(s.trim()); return m >= 0 && m < 24 * 60 ? m : -1; }

    /** null si no es un archivo de estos. Viene de fuera: lo que no cuadre se salta. */
    static Familia read(String s) {
        String[] l = s.replace("\uFEFF", "").split("\\r?\\n");
        if (s.length() > MAX || !l[0].startsWith(HEAD)) return null;
        Familia f = new Familia();
        try { f.newer = Integer.parseInt(l[0].substring(HEAD.length()).trim()) > VERSION; } catch (NumberFormatException e) { return null; }
        if (f.newer) return f;
        for (String x : l) {
            String[] p = x.split("\\|", 5);
            try {
                if (p[0].equals("de")) f.name = cut(p[1]);
                else if (p[0].equals("cuando")) f.when = LocalDateTime.parse(p[1].trim());
                else if (p[0].equals("servicio") && f.t.services.size() < 60 && !cut(p[4]).isEmpty()) {
                    Turnos.Hours h = new Turnos.Hours();
                    h.normal = minute(p[1]); h.saturday = minute(p[2]); h.before = p[3].contains("n");
                    f.t.services.put(cut(p[4]), h);
                } else if (p[0].equals("dia") && f.t.days.size() < 400) {
                    Turnos.Shift d = new Turnos.Shift(LocalDate.parse(p[1].trim()));
                    d.free = p[2].trim().equals("1"); d.minute = minute(p[3]); d.service = cut(p[4]);
                    f.t.days.put(d.date, d);
                }
            } catch (RuntimeException ignored) { }
        }
        return f.t.days.isEmpty() ? null : f;
    }

    /** Lo de antes se conserva hasta el primer dia que llega; desde ahi manda lo nuevo. */
    Turnos over(Turnos old) {
        Turnos r = new Turnos();
        r.services.putAll(t.services);
        for (Map.Entry<String, Turnos.Hours> e : old.services.entrySet()) r.services.putIfAbsent(e.getKey(), e.getValue());
        LocalDate first = t.days.firstKey();
        r.days.putAll(old.days.subMap(first.minusWeeks(60), first));
        r.days.putAll(t.days);
        return r;
    }

    /** Lo que se mando ya no vale: ha cambiado algun turno de hoy en adelante o hay semanas nuevas. */
    static boolean stale(String sent, Turnos now, LocalDate today) {
        Familia f = sent.isEmpty() ? null : read(sent);
        if (f == null || now.sheet(today).isEmpty()) return false;
        Familia n = read(write(now, today, "", today.atStartOfDay()));
        if (n == null) return false;
        for (LocalDate d : n.t.days.tailMap(today).keySet()) if (!same(f.t, n.t, d)) return true;
        for (LocalDate d : f.t.days.tailMap(today).keySet()) if (!same(f.t, n.t, d)) return true;
        return false;
    }

    private static boolean same(Turnos a, Turnos b, LocalDate d) {
        Turnos.Shift x = a.days.get(d), y = b.days.get(d);
        return x != null && y != null && x.free == y.free && x.service.equals(y.service) && a.minute(x) == b.minute(y) && a.before(x) == b.before(y);
    }
}
