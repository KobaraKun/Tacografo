package es.tacografo.descansos;

import java.text.Normalizer;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Saca de la foto de un cuadrante la fila de una persona. Recibe las palabras ya leidas, con su sitio, y los pixeles,
 * que hacen falta para las lineas de la tabla y para los dias en verde. Sin Android, para poder probarlo en el ordenador.
 */
final class Cuadrante {
    static final class Word {
        final String text; final int l, t, r, b;
        Word(String text, int l, int t, int r, int b) { this.text = text; this.l = l; this.t = t; this.r = r; this.b = b; }
        int x() { return (l + r) / 2; }
        int y() { return (t + b) / 2; }
        int h() { return b - t; }
    }

    /** Un dia: libre, un servicio o, si no se ha podido leer, ninguna de las dos cosas. */
    static final class Day {
        String service = ""; boolean free;
        boolean unread() { return !free && service.isEmpty(); }
    }

    static final class Week {
        LocalDate monday; String route = "";
        final Day[] days = new Day[7];
    }

    private static final String[] DAYS = {"lunes", "martes", "miercoles", "jueves", "viernes", "sabado", "domingo"},
            MONTHS = {"ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"};
    private static final Pattern DATE = Pattern.compile("(\\d{1,2})\\W{0,3}(ene|feb|mar|abr|may|jun|jul|ago|sep|oct|nov|dic)");

    /** Minusculas y sin tildes. */
    static String plain(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
    }

    static int distance(String a, String b) {
        int[] p = new int[b.length() + 1];
        for (int j = 0; j < p.length; j++) p[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int d = p[0];
            p[0] = i;
            for (int j = 1; j < p.length; j++) {
                int c = Math.min(Math.min(p[j], p[j - 1]) + 1, d + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                d = p[j];
                p[j] = c;
            }
        }
        return p[b.length()];
    }

    private static boolean close(String a, String b) { return distance(a, b) <= (b.length() >= 5 ? 1 : 0); }

    /** El mismo servicio escrito o leido un poco distinto. Los numeros tienen que coincidir. */
    static boolean same(String a, String b) {
        String x = plain(a).replaceAll("[^a-z0-9]", ""), y = plain(b).replaceAll("[^a-z0-9]", "");
        return x.replaceAll("\\D", "").equals(y.replaceAll("\\D", "")) && distance(x, y) * 6 <= Math.max(x.length(), y.length());
    }

    static String tidy(String s) {
        s = s.replaceAll("[|\\[\\]_{}]", " ").replaceAll("\\s+", " ").trim();
        return s.replaceFirst("^(\\d)\\s?[^\\s\\d.,:]?\\s+(?=\\p{L}{2})", "$1ª ").replaceFirst("^(\\d)[^\\s]\\s+(?=\\p{L}{2})", "$1ª ");
    }

    private final int w, h; private final int[] px; private final List<Word> words;

    private Cuadrante(int w, int h, int[] px, List<Word> words) { this.w = w; this.h = h; this.px = px; this.words = words; }

    /** La fila de la persona en una semana: donde esta cada casilla. */
    static final class Row {
        LocalDate monday; String route = "";
        final int[] x = new int[8]; int top, bottom;
        final boolean[] green = new boolean[7];
    }

    /** Filas con ese nombre. Vacio si no encuentra el nombre o las fechas. */
    static List<Row> rows(int w, int h, int[] px, List<Word> words, String name, LocalDate today) {
        return new Cuadrante(w, h, px, words).rows(name, today);
    }

    /** Lo leido en una casilla, en orden. */
    static String cell(List<Word> words) { return tidy(new Cuadrante(0, 0, null, words).join(-1e9, 1e9, Integer.MIN_VALUE, Integer.MAX_VALUE)); }

    /** Una letra mal leida (en estas hojas el texto sale a veces cortado) se corrige con la misma palabra leida mas veces en la hoja. */
    static String spell(String s, List<Word> page) {
        Map<String, Integer> n = new HashMap<>();
        for (Word w : page) for (String x : w.text.split("[^\\p{L}]+")) if (x.length() >= 4) n.merge(x, 1, Integer::sum);
        StringBuilder b = new StringBuilder();
        Matcher m = Pattern.compile("\\p{L}{4,}").matcher(s);
        while (m.find()) {
            String best = m.group();
            for (Map.Entry<String, Integer> e : n.entrySet())
                if (e.getValue() >= 3 && e.getValue() > n.getOrDefault(best, 0) && distance(e.getKey(), m.group()) == 1) best = e.getKey();
            m.appendReplacement(b, best);
        }
        return m.appendTail(b).toString();
    }

    /** text[semana][dia]. known: servicios que ya se conocen, para llamarlos siempre igual. */
    static List<Week> weeks(List<Row> rows, String[][] text, List<String> known) {
        List<String> all = new ArrayList<>();
        for (String[] a : text) for (String s : a) if (s != null) all.add(s);
        List<Week> out = new ArrayList<>();
        for (int k = 0; k < rows.size(); k++) {
            Week q = new Week();
            q.monday = rows.get(k).monday; q.route = rows.get(k).route;
            for (int i = 0; i < 7; i++) q.days[i] = day(text[k][i] == null ? "" : text[k][i], rows.get(k).green[i], known, all);
            out.add(q);
        }
        return out;
    }

    private int lum(int x, int y) {
        int c = px[Math.max(0, Math.min(h - 1, y)) * w + Math.max(0, Math.min(w - 1, x))];
        return ((c >> 16 & 255) * 3 + (c >> 8 & 255) * 6 + (c & 255)) / 10;
    }

    private static final class Header { final double[] x = new double[7]; int top, bottom; }

    private List<Header> headers() {
        List<Header> out = new ArrayList<>();
        List<Word> left = new ArrayList<>();
        Map<Word, Integer> day = new HashMap<>();
        for (Word d : words) for (int i = 0; i < 7; i++)
            if (close(plain(d.text).replaceAll("[^a-z]", ""), DAYS[i])) { left.add(d); day.put(d, i); }
        left.sort((a, b) -> a.y() - b.y());
        while (!left.isEmpty()) {
            Word f = left.get(0);
            List<Word> row = new ArrayList<>();
            for (Word x : left) if (Math.abs(x.y() - f.y()) <= f.h()) row.add(x);
            left.removeAll(row);
            double[] at = new double[7];
            int n = 0, h1 = 0, top = Integer.MAX_VALUE, bottom = 0;
            for (Word x : row) if (at[day.get(x)] == 0) {
                at[day.get(x)] = x.x(); n++;
                top = Math.min(top, x.t); bottom = Math.max(bottom, x.b);
            }
            if (n < 4) continue;
            // Recta por minimos cuadrados, para las columnas cuya cabecera no se haya leido.
            double sx = 0, sy = 0, sxx = 0, sxy = 0;
            for (int i = 0; i < 7; i++) if (at[i] > 0) { sx += i; sy += at[i]; sxx += i * i; sxy += i * at[i]; }
            double k = (n * sxy - sx * sy) / (n * sxx - sx * sx), o = (sy - k * sx) / n;
            if (k <= 0) continue;
            Header r = new Header();
            r.top = top; r.bottom = bottom;
            for (int i = 0; i < 7; i++) r.x[i] = at[i] > 0 && Math.abs(at[i] - o - k * i) < k / 3 ? at[i] : o + k * i;
            out.add(r);
        }
        return out;
    }

    private double edge(Header t, int i) {
        return i == 0 ? t.x[0] - (t.x[1] - t.x[0]) / 2 : i == 7 ? t.x[6] + (t.x[6] - t.x[5]) / 2 : (t.x[i - 1] + t.x[i]) / 2;
    }

    private String join(double l, double r, int t, int b) {
        List<Word> in = new ArrayList<>();
        for (Word x : words) if (x.x() >= l && x.x() < r && x.y() > t && x.y() < b) in.add(x);
        in.sort((p, q) -> p.y() - q.y());
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < in.size(); ) {
            int j = i;
            while (j < in.size() && in.get(j).y() - in.get(i).y() <= in.get(i).h() * 0.6) j++;
            List<Word> line = in.subList(i, j);
            line.sort((p, q) -> p.l - q.l);
            for (Word x : line) {
                if (s.length() > 0 && s.charAt(s.length() - 1) != '-') s.append(' ');
                s.append(x.text.trim());
            }
            i = j;
        }
        return s.toString();
    }

    /** El lunes que mas columnas confirman, en el año en que de verdad cae en lunes. */
    private LocalDate monday(Header t, LocalDate today) {
        Map<LocalDate, Integer> votes = new HashMap<>();
        int size = t.bottom - t.top;
        for (int i = 0; i < 7; i++) {
            Matcher m = DATE.matcher(plain(join(edge(t, i), edge(t, i + 1), t.bottom, t.bottom + size * 5 / 2)));
            if (!m.find()) continue;
            for (int y = today.getYear() - 1; y <= today.getYear() + 1; y++) try {
                LocalDate d = LocalDate.of(y, java.util.Arrays.asList(MONTHS).indexOf(m.group(2)) + 1, Integer.parseInt(m.group(1))).minusDays(i);
                if (d.getDayOfWeek() == DayOfWeek.MONDAY) votes.merge(d, 1, Integer::sum);
            } catch (java.time.DateTimeException ignored) { }
        }
        LocalDate best = null;
        for (Map.Entry<LocalDate, Integer> e : votes.entrySet()) if (e.getValue() >= 2 && (best == null || e.getValue() > votes.get(best)
                || e.getValue().equals(votes.get(best)) && Math.abs(e.getKey().toEpochDay() - today.toEpochDay()) < Math.abs(best.toEpochDay() - today.toEpochDay()))) best = e.getKey();
        return best;
    }

    /** Linea horizontal de la tabla mas cercana, hacia arriba o hacia abajo; -1 si no hay. */
    private int line(int from, int dir, int l, int r, int size) {
        int d = Math.max(3, size / 2), step = Math.max(1, (r - l) / 400);
        for (int y = from + dir * size / 2; Math.abs(y - from) < size * 7 && y > d && y < h - d; y += dir) {
            int n = 0, dark = 0;
            for (int x = l; x < r; x += step) { n++; if (lum(x, y) < Math.min(lum(x, y - d), lum(x, y + d)) - 30) dark++; }
            if (dark > n * 0.62) return y;
        }
        return -1;
    }

    private boolean green(double l, double r, int t, int b) {
        int n = 0, g = 0;
        double mx = (r - l) * 0.12, my = (b - t) * 0.15;
        for (int y = (int) (t + my); y < b - my; y++) for (int x = (int) (l + mx); x < r - mx; x += 2) {
            int c = px[Math.min(h - 1, y) * w + Math.min(w - 1, x)], cr = c >> 16 & 255, cg = c >> 8 & 255, cb = c & 255;
            n++;
            if (cg > cr + 35 && cg > cb + 35) g++;
        }
        return n > 0 && g * 2 > n;
    }

    /** Linea vertical de la tabla cerca de x, dentro de la fila; x si no se ve. */
    private int column(double x, double width, int t, int b) {
        int best = (int) Math.round(x), reach = (int) (width * 0.3);
        double most = 0.8;
        for (int c = Math.max(3, best - reach); c <= Math.min(w - 4, best + reach); c++) {
            int n = 0, dark = 0;
            for (int y = t + 2; y < b - 1; y++) { n++; if (Math.min(lum(c, y), Math.min(lum(c - 1, y), lum(c + 1, y))) < 125) dark++; }
            double f = n == 0 ? 0 : (double) dark / n - Math.abs(c - x) / width * 0.1;
            if (f > most) { most = f; best = c; }
        }
        return best;
    }

    private List<Row> rows(String name, LocalDate today) {
        List<Row> out = new ArrayList<>();
        List<Header> hs = headers();
        String[] want = plain(name).split("\\s+");
        for (int k = 0; k < hs.size(); k++) {
            Header t = hs.get(k);
            LocalDate mon = monday(t, today);
            if (mon == null) continue;
            int end = k + 1 < hs.size() ? hs.get(k + 1).top : h, first = (int) edge(t, 0);
            Word me = null;
            for (int slack = 0; slack < 2 && me == null; slack++) for (Word x : words) {
                String p = plain(x.text).replaceAll("[^a-z]", "");
                if (x.x() >= first || x.y() < t.bottom || x.y() > end || distance(p, want[0]) > (want[0].length() >= 4 ? slack : 0)) continue;
                String line = plain(join(0, first, x.t, x.b));
                boolean all = true;
                for (int i = 1; i < want.length; i++) all &= line.contains(want[i]);
                if (all) { me = x; break; }
            }
            if (me == null) continue;
            int l = first, r = (int) edge(t, 7), top = line(me.y(), -1, l, r, me.h()), bottom = line(me.y(), 1, l, r, me.h());
            if (top < 0) top = me.y() - me.h() * 3 / 2;
            if (bottom < 0) bottom = me.y() + me.h() * 3 / 2;
            Row q = new Row();
            q.monday = mon; q.top = top; q.bottom = bottom;
            Matcher m = Pattern.compile("ruta\\s*(\\d+.*)").matcher(plain(join(0, me.l, top, bottom)));
            if (m.find()) q.route = m.group(1).trim().toUpperCase(Locale.ROOT);
            for (int i = 0; i < 8; i++) q.x[i] = column(edge(t, i), (t.x[6] - t.x[0]) / 6, top, bottom);
            for (int i = 0; i < 7; i++) q.green[i] = green(q.x[i], q.x[i + 1], top, bottom);
            out.add(q);
        }
        out.sort((a, b) -> a.monday.compareTo(b.monday));
        return out;
    }

    private static Day day(String s, boolean green, List<String> known, List<String> all) {
        Day d = new Day();
        String p = plain(s).replaceAll("[^a-z]", "");
        if (p.startsWith("vac") && p.length() < 12) { d.free = true; d.service = "Vacaciones"; return d; }
        if (green || distance(p, "descanso") <= 2 || p.equals("libre")) { d.free = true; return d; }
        if (s.replaceAll("[^\\p{L}]", "").length() < 2) return d;
        for (String k : known) if (same(k, s)) { d.service = k; return d; }
        // Uno nuevo: de las veces que sale en la foto, la forma que mas se repite y, si empatan, la que tiene mas espacios.
        String best = s;
        long votes = -1;
        for (String x : all) if (same(x, s)) {
            long v = all.stream().filter(x::equals).count() * 100 + x.chars().filter(c -> c == ' ' || c == '-').count();
            if (v > votes) { votes = v; best = x; }
        }
        best = Turnos.tidy(best);
        known.add(best);
        d.service = best;
        return d;
    }
}
