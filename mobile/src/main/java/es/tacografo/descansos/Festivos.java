package es.tacografo.descansos;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Los festivos de Galicia y los dos de cada ayuntamiento. Solo se enseñan: un festivo no cambia el turno, porque algunos se trabajan.
 *  El archivo: «festivos|numero», "2027-01-06|Reyes" y "local|2027|Ayuntamiento|ddmm|ddmm". Sin Android, para poder probarlo. */
final class Festivos {
    /** El numero del archivo: gana el mas alto entre el que trae la app y el bajado. */
    int number;
    final Map<LocalDate, String> days = new TreeMap<>();
    private final Map<String, List<LocalDate>> local = new TreeMap<>((a, b) -> { int n = plain(a).compareTo(plain(b)); return n != 0 ? n : a.compareTo(b); });
    private final Map<Integer, Map<LocalDate, String>> guess = new HashMap<>();
    String town = "";

    /** null si no es un archivo de festivos o esta a medias. */
    static Festivos parse(String s) {
        Festivos f = new Festivos();
        try {
            for (String l : s.replace("\r", "").split("\n")) {
                String[] p = l.split("\\|");
                if (p[0].equals("festivos")) f.number = Integer.parseInt(p[1]);
                else if (p[0].equals("local")) {
                    List<LocalDate> to = f.local.computeIfAbsent(p[2], k -> new ArrayList<>());
                    for (int i = 3; i < p.length; i++) to.add(LocalDate.of(Integer.parseInt(p[1]), Integer.parseInt(p[i].substring(2)), Integer.parseInt(p[i].substring(0, 2))));
                } else if (p.length == 2) f.days.put(LocalDate.parse(p[0]), p[1]);
            }
        } catch (RuntimeException e) { return null; }
        return f.number > 0 && f.days.size() >= 12 ? f : null;
    }

    /** Como se llama el festivo de ese dia; vacio si no lo es. */
    String on(LocalDate d) {
        String s = days.get(d);
        if (s != null) return s;
        for (LocalDate x : local.getOrDefault(town, new ArrayList<>())) if (x.equals(d)) return "Festivo local";
        return known(d.getYear()) ? "" : guess.computeIfAbsent(d.getYear(), Festivos::fixed).getOrDefault(d, "");
    }

    /** Si ese año ya esta publicado; si no, son los de siempre, que pueden cambiar alguno. */
    boolean known(int year) { for (LocalDate d : days.keySet()) if (d.getYear() == year) return true; return false; }

    /** Los de todos los años y la Semana Santa. Los que caen en domingo los cambia la Xunta por otro. */
    private static Map<LocalDate, String> fixed(int y) {
        Map<LocalDate, String> m = new HashMap<>();
        Object[][] all = {{1, 1, "Año Nuevo"}, {1, 6, "Reyes"}, {5, 1, "Día del Trabajo"}, {7, 25, "Día de Galicia"}, {8, 15, "La Asunción"}, {10, 12, "Fiesta Nacional"}, {11, 1, "Todos los Santos"},
                {12, 6, "La Constitución"}, {12, 8, "La Inmaculada"}, {12, 25, "Navidad"}};
        for (Object[] x : all) { LocalDate d = LocalDate.of(y, (int) x[0], (int) x[1]); if (d.getDayOfWeek().getValue() < 7) m.put(d, (String) x[2]); }
        LocalDate e = easter(y);
        m.put(e.minusDays(3), "Jueves Santo");
        m.put(e.minusDays(2), "Viernes Santo");
        return m;
    }

    static LocalDate easter(int y) {
        int a = y % 19, b = y / 100, c = y % 100, h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30, l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7, m = (a + 11 * h + 22 * l) / 451, n = h + l - 7 * m + 114;
        return LocalDate.of(y, n / 31, n % 31 + 1);
    }

    static String plain(String s) { return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim(); }

    /** Los ayuntamientos que tienen eso en el nombre; delante, los que empiezan asi, con o sin el articulo. */
    List<String> towns(String s, int max) {
        String q = plain(s);
        List<String> first = new ArrayList<>(), then = new ArrayList<>();
        if (q.isEmpty()) return first;
        for (String t : local.keySet()) {
            String p = plain(t);
            if (p.startsWith(q) || p.replaceFirst("^(a|o|as|os) ", "").startsWith(q)) first.add(t); else if (p.contains(q)) then.add(t);
        }
        first.addAll(then);
        return first.size() > max ? new ArrayList<>(first.subList(0, max)) : first;
    }

    int count() { return local.size(); }
    List<LocalDate> of(String town) { return local.getOrDefault(town, new ArrayList<>()); }
}
