package es.tacografo.descansos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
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

    PageView(Context c, int page) { super(c); this.page = page; }

    void set(Engine.Status s, Engine.Plan plan, long now) { this.s = s; this.plan = plan; this.now = now; invalidate(); }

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
        float w = text(b, 398, y + 35, 26, 200, color, true, Paint.Align.RIGHT);
        text(a, 56, y + 35, 26, 342 - w - 10, DIM, false, Paint.Align.LEFT);
        y += 53;
        if (last) return;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1, k)); p.setColor(LINE);
        g.drawLine(56 * k, y * k, 398 * k, y * k, p);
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
        float r = 210 * k, m = 227 * k;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(17 * k); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(RingView.TRACK);
        g.drawCircle(m, m, r, p);
        if (s.empty) {
            mid("Elige actividad", 232, 40, 330, WHITE, true);
            mid("Toca la pantalla", 276, 26, 300, DIM, false);
            return;
        }
        int col = s.over ? RingView.ALERT : RingView.COLORS[s.act];
        float f = s.mainAt <= s.mainFrom ? 1 : (now - s.mainFrom) / (float) (s.mainAt - s.mainFrom);
        p.setColor(col);
        g.drawArc(m - r, m - r, m + r, m + r, -90, 360 * Math.max(0.002f, Math.min(1, f)), false, p);
        Drawable d = getContext().getDrawable(Alerts.ICONS[s.act]).mutate();
        d.setTint(col);
        d.setBounds(Math.round(207 * k), Math.round(62 * k), Math.round(247 * k), Math.round(102 * k));
        d.draw(g);
        mid((s.pauseDone ? "Pausa hecha" : Engine.NAMES[s.act]) + " " + Engine.hm(s.elapsed, false), 137, 29, 300, col, true);
        mid(s.complete ? "Completo" : Engine.hm(s.mainAt - now, s.goal), 252, 118, 350, WHITE, true);
        mid(s.mainLabel, 300, 29, 350, WHITE, false);
        mid((s.complete ? "desde las " : s.goal ? "a las " : "antes de las ") + Engine.clock(s.mainAt), 340, 27, 290, DIM, false);
        dots(378);
    }

    private void none() { mid("Aún no hay datos", 236, 28, 330, DIM, false); }

    private void today() {
        mid("Hoy", 82, 30, 200, WHITE, true);
        dots(378);
        if (s.empty) { none(); return; }
        y = 100;
        long lim = s.dayDrive > 9 * Engine.H ? 10 * Engine.H : 9 * Engine.H;
        row("Conducción", Engine.hm(s.dayDrive, false) + " de " + Engine.hm(lim, false),
                s.dayDrive > s.dayLimit ? RingView.ALERT : RingView.COLORS[Engine.DRIVE], false);
        if (s.act == Engine.REST) {
            row("Descanso", Engine.hm(s.elapsed, false), RingView.COLORS[Engine.REST], false);
            int h = s.elapsed < 9 * Engine.H ? 9 : s.elapsed < 11 * Engine.H ? 11 : s.elapsed < 24 * Engine.H ? 24 : 45;
            long at = s.actStart + h * Engine.H;
            row(h + " h a las", h > 11 ? day(at) : Engine.clock(at), WHITE, false);
        } else {
            boolean normal = now <= s.restNormalBy;
            if (plan != null && plan.by >= 0) {
                boolean full = now <= plan.by, less = now <= plan.byReduced;
                row("Acabar antes de", Engine.clock(full || plan.byReduced < 0 ? plan.by : plan.byReduced),
                        full ? RingView.COLORS[Engine.REST] : less ? RingView.COLORS[Engine.WORK] : RingView.ALERT, false);
            } else row(normal ? "Descanso antes de" : "Descanso 9 h antes de", Engine.clock(normal ? s.restNormalBy : s.restReducedBy),
                    normal ? RingView.COLORS[Engine.REST] : now <= s.restReducedBy ? RingView.COLORS[Engine.WORK] : RingView.ALERT, false);
            if (plan != null) row("Salida", day(plan.exit), RingView.COLORS[Engine.AVAIL], false);
            else row("Días de 10 h", s.extendedUsed + " de 2", s.extendedUsed > 2 ? RingView.ALERT : WHITE, false);
        }
        if (plan != null && s.act == Engine.REST) row("Salida", day(plan.exit), plan.level == Engine.Plan.GOOD ? RingView.COLORS[Engine.REST]
                : plan.level == Engine.Plan.REDUCED ? RingView.COLORS[Engine.WORK] : RingView.ALERT, true);
        else row("Reducidos", s.reducedUsed + " de 3", WHITE, true);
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
        y = 222;
        if (s.act == Engine.REST && s.elapsed < 45 * Engine.H) row("45 h a las", day(s.actStart + 45 * Engine.H), WHITE, false);
        else if (s.act != Engine.REST) row("Empezar antes de", s.weeklyBy < 0 ? "--" : day(s.weeklyBy), s.weeklyBy >= 0 && now > s.weeklyBy ? RingView.ALERT : WHITE, false);
        row("Debes", owed > 0 ? Engine.hm(owed, true) + " h" : "nada", owed > 0 ? amber : RingView.COLORS[Engine.REST], false);
        row("Semana", Engine.hm(s.weekDrive, false) + " de 56", s.weekDrive > 56 * Engine.H ? RingView.ALERT : WHITE, true);
    }
}
