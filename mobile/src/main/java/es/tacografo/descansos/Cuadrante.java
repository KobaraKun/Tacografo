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

    /** known: servicios que ya se conocen, para llamarlos siempre igual. Vacio si no encuentra el nombre o las fechas. */
    static List<Week> read(int w, int h, int[] px, List<Word> words, String name, LocalDate today, List<String> known) {
        return new Cuadrante(w, h, px, words).weeks(name, today, new ArrayList<>(known));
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
            Matcher m = DATE.matcher(plain(join(edge(t, i), edge(t, i + 1), t.bottom, t.bottom + size * 5 / 2)).replace('o', 'o'));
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

    private List<Week> weeks(String name, LocalDate today, List<String> known) {
        List<Week> out = new ArrayList<>();
        List<Header> hs = headers();
        String[] want = plain(name).split("\\s+");
        for (int k = 0; k < hs.size(); k++) {
            Header t = hs.get(k);
            LocalDate mon = monday(t, today);
            if (mon == null) continue;
            int end = k + 1 < hs.size() ? hs.get(k + 1).top : h, first = (int) edge(t, 0);
            for (Word x : words) {
                if (x.x() >= first || x.y() < t.bottom || x.y() > end || !close(plain(x.text).replaceAll("[^a-z]", ""), want[0])) continue;
                String line = plain(join(0, first, x.t, x.b));
                boolean all = true;
                for (int i = 1; i < want.length; i++) all &= line.contains(want[i]);
                if (!all) continue;
                int l = first, r = (int) edge(t, 7), top = line(x.y(), -1, l, r, x.h()), bottom = line(x.y(), 1, l, r, x.h());
                if (top < 0) top = x.y() - x.h() * 3 / 2;
                if (bottom < 0) bottom = x.y() + x.h() * 3 / 2;
                Week q = new Week();
                q.monday = mon;
                Matcher m = Pattern.compile("ruta\\s*(\\d+.*)").matcher(plain(join(0, x.l, top, bottom)));
                if (m.find()) q.route = m.group(1).trim().toUpperCase(Locale.ROOT);
                for (int i = 0; i < 7; i++) q.days[i] = day(edge(t, i), edge(t, i + 1), top, bottom, known);
                out.add(q);
                break;
            }
        }
        out.sort((a, b) -> a.monday.compareTo(b.monday));
        return out;
    }

    private Day day(double l, double r, int t, int b, List<String> known) {
        Day d = new Day();
        String s = tidy(join(l, r, t, b)), p = plain(s).replaceAll("[^a-z]", "");
        if (p.startsWith("vac") && p.length() < 12) { d.free = true; d.service = "Vacaciones"; return d; }
        if (green(l, r, t, b) || distance(p, "descanso") <= 2 || p.equals("libre")) { d.free = true; return d; }
        if (s.replaceAll("[^\\p{L}]", "").length() < 2) return d;
        for (String k : known) if (same(k, s)) { d.service = k; return d; }
        known.add(s);
        d.service = s;
        return d;
    }
}
