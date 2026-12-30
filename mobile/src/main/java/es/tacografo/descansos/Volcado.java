package es.tacografo.descansos;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/** Un archivo con turnos de otra app. Primera linea «Descansos turnos 1»; luego "vehiculo|matricula|camion o furgon"
 *  "hecho|ultimo dia ya trabajado" (lo de despues era solo previsto) y "dia|fecha|ruta|1 si libra|servicio|matricula|minutos extra|nota". Sin Android, para poder probarlo. */
final class Volcado {
    static final class Entry { String route, service, plate, note; boolean free; int extra; }

    final Map<String, Boolean> vehicles = new LinkedHashMap<>();
    final TreeMap<LocalDate, Entry> days = new TreeMap<>();
    private LocalDate done = LocalDate.MAX;

    /** null si no es un archivo de estos. */
    static Volcado read(String s) {
        String[] l = s.replace("\uFEFF", "").split("\\r?\\n");
        if (!l[0].trim().equals("Descansos turnos 1")) return null;
        Volcado v = new Volcado();
        for (String x : l) {
            String[] p = x.split("\\|", 8);
            try {
                if (p[0].equals("vehiculo") && !Dias.plate(p[1]).isEmpty()) v.vehicles.put(Dias.plate(p[1]), p[2].trim().equals("furgon"));
                if (p[0].equals("hecho")) v.done = LocalDate.parse(p[1].trim());
                if (!p[0].equals("dia")) continue;
                Entry e = new Entry();
                LocalDate d = LocalDate.parse(p[1].trim());
                e.route = p[2].trim(); e.free = p[3].trim().equals("1"); e.service = e.free ? "" : p[4].trim(); e.plate = Dias.plate(p[5]);
                e.extra = p[6].trim().isEmpty() ? 0 : Math.max(0, Math.min(24 * 60, Integer.parseInt(p[6].trim()))); e.note = p[7].trim();
                v.days.put(d, e);
            } catch (RuntimeException ignored) { }
        }
        return v.days.isEmpty() ? null : v;
    }

    int plates() { int n = 0; for (Entry e : days.values()) if (!e.plate.isEmpty()) n++; return n; }
    int extra() { int n = 0; for (Entry e : days.values()) n += e.extra; return n; }

    /** Lo pasado queda como en el archivo. Lo previsto y lo de hoy en adelante solo se rellena si falta: ahi manda el cuadrante.
     *  La matricula de la tarjeta y lo que el conductor ya tenga apuntado no se tocan. */
    void pour(Turnos t, Dias d, LocalDate today) {
        for (Map.Entry<String, Boolean> e : vehicles.entrySet()) if (!d.has(e.getKey())) d.add(e.getKey(), e.getValue());
        for (Map.Entry<LocalDate, Entry> x : days.entrySet()) {
            LocalDate day = x.getKey();
            Entry e = x.getValue();
            Turnos.Shift old = t.days.get(day);
            if (old == null || day.isBefore(today) && !day.isAfter(done)) {
                Turnos.Shift s = new Turnos.Shift(day);
                s.free = e.free; s.service = e.service;
                for (String k : t.services.keySet()) if (!e.free && Cuadrante.same(e.service, k)) { s.service = k; break; }
                s.route = e.route.isEmpty() && old != null ? old.route : e.route;
                if (!s.same(old)) t.days.put(day, s);
                if (!s.free && !s.service.isEmpty()) t.services.computeIfAbsent(s.service, k -> new Turnos.Hours());
            }
            boolean fresh = !e.plate.isEmpty() && d.known(day).isEmpty();
            if (!fresh && e.extra == 0 && e.note.isEmpty()) continue;
            Dias.Day o = d.day(day);
            if (o.extra == 0) o.extra = e.extra;
            if (o.note.isEmpty()) o.note = e.note;
            if (fresh) {
                o.plate = e.plate;
                Turnos.Shift s = t.days.get(day);
                if (s != null && !s.free) t.drive(day, d.van(e.plate));
            }
        }
    }
}
