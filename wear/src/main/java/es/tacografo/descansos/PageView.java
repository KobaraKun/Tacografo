package es.tacografo.descansos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Las tres paginas del reloj: cuenta atras, hoy y descanso semanal. Medidas sobre un ancho de 454. */
final class PageView extends View {
    static final int PAGES = 3, DOTS = 4;
    private static final int WHITE = 0xFFFFFFFF, DIM = RingView.DIM, LINE = 0xFF262C34;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE HH:mm", new Locale("es"));
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int page;
    private Engine.Status s;
    private Engine.Plan plan;
    private long now;
    private Canvas g;
    private float k, y;
    private StringBuilder said;

    private final Gauge gauge = new Gauge();
    private String plate = "";
    private long work;
    private int L = 56, R = 398;

    PageView(Context c, int page) { super(c); this.page = page; if (page == 1) { L = 78; R = 376; } }

    void set(Engine.Status s, Engine.Plan plan, long now, String plate, long work) {
        this.s = s; this.plan = plan; this.now = now; this.plate = plate; this.work = work;
        invalidate(); }

    private static String day(long t) { return DAY.format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault())).replace(".", ""); }

    private float text(String t, float x, float base, float size, float max, int color, boolean bold, Paint.Align a) {
        p.setStyle(Paint.Style.FILL); p.setTextAlign(a); p.setColor(color);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT); p.setTextSize(size * k);
        float w = p.measureText(t);
        if (w > max * k) { p.setTextSize(size * k * max * k / w); w = max * k; }
        g.drawText(t, x * k, base * k, p);
        said.append(t).append(". ");
        return w / k;
    }
    private void mid(String t, float base, float size, float max, int color, boolean bold) { text(t, 227, base, size, max, color, bold, Paint.Align.CENTER); }

    private void row(String a, String b, int color, boolean last) {
        float w = text(b, R, y + 37, 27, 200, color, true, Paint.Align.RIGHT);
        text(a, L, y + 37, 26, R - L - w - 10, DIM, false, Paint.Align.LEFT);
        y += 56;
        if (last) return;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1, k)); p.setColor(LINE);
        g.drawLine(L * k, y * k, R * k, y * k, p);
    }

    private void dots(float at) {
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < DOTS; i++) {
            p.setColor(i == page ? WHITE : 0xFF4A525B);
            g.drawCircle((227 + (i - 1.5f) * 21) * k, at * k, 5.5f * k, p);
        }
    }

    @Override protected void onDraw(Canvas c) {
        if (s == null) return;
        g = c; k = getWidth() / 454f; said = new StringBuilder();
        if (page == 0) main(); else if (page == 1) today(); else weekly();
        if (!said.toString().contentEquals(getContentDescription() == null ? "" : getContentDescription())) setContentDescription(said.toString());
    }

    /** Los puntos de abajo: cuatro paginas, la ultima es la de las esferas. */
    private void main() {
        gauge.draw(getContext(), g, k, 0, s, now, true);
        dots(437);
        if (s.empty) {
            mid("Elige actividad", 340, 30, 230, WHITE, true);
            mid("Toca la pantalla", 380, 24, 230, DIM, false);
            return;
        }
        // El velocimetro es un dibujo: esto es lo que se lee en voz alta.
        said.append(s.pauseDone ? "Pausa hecha" : s.name()).append(' ').append(Engine.hm(s.elapsed, false)).append(". ")
                .append(s.complete ? "Completo" : Engine.hm(s.mainAt - now, s.goal)).append(". ").append(s.mainLabel).append(". ")
                .append(s.complete ? "desde las " : s.goal ? "a las " : "antes de las ").append(Engine.clock(s.mainAt)).append(". ");
    }

    private void none() { mid("Aún no hay datos", 236, 28, 330, DIM, false); }

    private void today() {
        boolean van = s.van && s.dayDrive == 0;
        long lim = van ? 13 * Engine.H : s.dayDrive > 9 * Engine.H ? 10 * Engine.H : 9 * Engine.H, done = s.empty ? 0 : van ? work : s.dayDrive;
        int col = !van && s.dayDrive > s.dayLimit ? RingView.ALERT : RingView.COLORS[van ? Engine.WORK : Engine.DRIVE];
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(17 * k); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(RingView.TRACK);
        g.drawCircle(227 * k, 227 * k, 210 * k, p);
        p.setColor(col);
        if (done > 0) g.drawArc(17 * k, 17 * k, 437 * k, 437 * k, -90, 360 * Math.max(0.002f, Math.min(1, done / (float) lim)), false, p);
        mid("Hoy", 88, 27, 200, WHITE, true);
        dots(402);
        if (s.empty) { none(); return; }
        y = 104;
        row(van ? "Trabajo" : "Conducción", Engine.hm(done, false), col, false);
        int green = RingView.COLORS[Engine.REST], amber = RingView.COLORS[Engine.WORK];
        if (s.act == Engine.REST) {
            row("Descanso", Engine.hm(s.elapsed, false), green, false);
            int h = s.elapsed < 9 * Engine.H ? 9 : s.elapsed < 11 * Engine.H ? 11 : s.elapsed < 24 * Engine.H ? 24 : 45;
            long at = s.actStart + h * Engine.H;
            row(h + " h a las", h > 11 ? day(at) : Engine.clock(at), WHITE, false);
        } else {
            boolean normal = now <= s.restNormalBy;
            if (plan != null && plan.by >= 0) {
                boolean full = now <= plan.by, less = now <= plan.byReduced;
                row("Acaba antes", Engine.clock(full || plan.byReduced < 0 ? plan.by : plan.byReduced), full ? green : less ? amber : RingView.ALERT, false);
            } else row(normal ? "Acaba antes" : "9 h antes de", Engine.clock(normal ? s.restNormalBy : s.restReducedBy),
                    normal ? green : now <= s.restReducedBy ? amber : RingView.ALERT, false);
            if (!plate.isEmpty() || s.van) row("Vehículo", plate.isEmpty() ? "Furgón" : plate, s.van ? amber : RingView.COLORS[Engine.AVAIL], false);
            else row("Días de 10 h", s.extendedUsed + " de 2", s.extendedUsed > 2 ? RingView.ALERT : WHITE, false);
        }
        if (plan != null) {
            boolean next = Instant.ofEpochMilli(plan.exit).atZone(ZoneId.systemDefault()).toLocalDate().equals(Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().plusDays(1));
            row(next ? "Mañana" : "Salida", next ? Engine.clock(plan.exit) : day(plan.exit), s.act != Engine.REST ? WHITE
                    : plan.level == Engine.Plan.GOOD ? green : plan.level == Engine.Plan.REDUCED ? amber : RingView.ALERT, true);
        } else row("Reducidos", s.reducedUsed + " de 3", WHITE, true);
        mid(van ? "sin tacógrafo" : Engine.hm(done, false) + " de " + lim / Engine.H + " h", 370, 22, 220, DIM, false);
    }

    private void weekly() {
        dots(398);
        boolean in = s.act == Engine.REST && s.elapsed >= 24 * Engine.H;
        mid(in ? "Semanal en curso" : "Descanso semanal", 84, 27, 290, DIM, false);
        if (s.empty) { none(); return; }
        long owed = s.owed();
        mid(Engine.hm(in ? s.elapsed : 45 * Engine.H + owed, !in) + " h", 154, 66, 330, WHITE, true);
        int amber = RingView.COLORS[Engine.WORK];
        if (s.wouldOwe > 0) mid(s.needFull ? "debería llegar a 45 h" : "si sales, debes " + Engine.hm(s.wouldOwe, true) + " h", 200, 25, 370, amber, false);
        else if (in) mid("hecho", 200, 25, 370, RingView.COLORS[Engine.REST], false);
        else if (owed > 0) mid("45 h + lo que debes", 200, 25, 370, amber, false);
        else if (s.needFull) mid("tiene que ser normal", 200, 25, 370, amber, false);
        else mid("o reducido desde 24 h", 200, 25, 370, DIM, false);
        y = 218;
        if (s.act == Engine.REST && s.elapsed < 45 * Engine.H) row("45 h a las", day(s.actStart + 45 * Engine.H), WHITE, false);
        else if (s.act != Engine.REST) row("Empezar antes de", s.weeklyBy < 0 ? "--" : day(s.weeklyBy), s.weeklyBy >= 0 && now > s.weeklyBy ? RingView.ALERT : WHITE, false);
        row("Debes", owed > 0 ? Engine.hm(owed, true) + " h" : "nada", owed > 0 ? amber : RingView.COLORS[Engine.REST], false);
        row("Semana", Engine.hm(s.weekDrive, false) + " de 56", s.weekDrive > 56 * Engine.H ? RingView.ALERT : WHITE, true);
    }
}
