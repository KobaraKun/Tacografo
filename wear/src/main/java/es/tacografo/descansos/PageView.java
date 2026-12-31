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

/** Las tres paginas del reloj: cuenta atras, hoy y descanso semanal, en tres estilos con los mismos datos. Medidas sobre un ancho de 454. */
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

    /** COLOR: el fondo cambia con lo que se hace. DASH: un cuadro de mandos. PLAIN: el de siempre. */
    static final int COLOR = 0, DASH = 1, PLAIN = 2;
    /** El resplandor de cada actividad, de abajo arriba; en las paginas con filas, mas oscuro para que se lean los colores. */
    private static final int[] GLOW = {0xFFB9442A, 0xFF85600F, 0xFF2C5FA3, 0xFF1D7A4D, 0xFF4A525B}, FAR = {0xFF1A0B07, 0xFF171003, 0xFF06101C, 0xFF04140C, 0xFF0C0F12},
            ROWS = {0xFF58200F, 0xFF453106, 0xFF153255, 0xFF0F432A, 0xFF262C34};
    private int style, truck = RingView.COLORS[Engine.AVAIL], van = RingView.COLORS[Engine.WORK];
    /** Lo que acompaña a cada dato: sobre un fondo de color, mas claro. */
    private int soft = DIM;

    private final Gauge gauge = new Gauge();
    private String plate = "";
    private long work;
    private int L = 56, R = 398;

    PageView(Context c, int page) { super(c); this.page = page; if (page == 1) { L = 78; R = 376; } }

    void look(int style, int truck, int van) {
        this.style = style; soft = style == COLOR ? 0xFFE6E9ED : DIM;
        this.truck = truck != 0 ? truck : RingView.COLORS[Engine.AVAIL]; this.van = van != 0 ? van : RingView.COLORS[Engine.WORK];
    }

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
        text(a, L, y + 37, 26, R - L - w - 10, soft, false, Paint.Align.LEFT);
        y += 56;
        if (last) return;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1, k)); p.setColor(style == COLOR ? 0x33FFFFFF : LINE);
        g.drawLine(L * k, y * k, R * k, y * k, p);
    }

    private void dots(float at) {
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < DOTS; i++) {
            p.setColor(i == page ? WHITE : style == COLOR ? 0x55FFFFFF : 0xFF4A525B);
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
        if (style == COLOR && !s.empty) { filled(); return; }
        if (style == DASH && !s.empty) { dash(); return; }
        gauge.draw(getContext(), g, k, 0, s, now, true);
        dots(437);
        if (s.empty) {
            mid("Elige actividad", 340, 30, 230, WHITE, true);
            mid("Toca la pantalla", 380, 24, 230, DIM, false);
            return;
        }
        spoken();
    }

    /** El dibujo no se lee: esto es lo que se dice en voz alta. */
    private void spoken() {
        said.append(s.pauseDone ? "Pausa hecha" : s.name()).append(' ').append(Engine.hm(s.elapsed, false)).append(". ")
                .append(s.complete ? "Completo" : Engine.hm(s.mainAt - now, s.goal)).append(". ").append(s.mainLabel).append(". ")
                .append(s.complete ? "desde las " : s.goal ? "a las " : "antes de las ").append(Engine.clock(s.mainAt)).append(". ");
    }

    private void glow(int in, int out) {
        p.setStyle(Paint.Style.FILL); p.setColor(0xFF000000); // la transparencia de la pintura apagaria el resplandor
        p.setShader(new android.graphics.RadialGradient(227 * k, 470 * k, 440 * k, in, out, android.graphics.Shader.TileMode.CLAMP));
        g.drawRect(0, 0, 454 * k, 454 * k, p);
        p.setShader(null);
    }

    private void ring(float x, float y, float r, float w, float from, float sweep, int color) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w * k); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(color);
        g.drawArc((x - r) * k, (y - r) * k, (x + r) * k, (y + r) * k, from, sweep, false, p);
    }

    private void icon(int color, float x, float y, float size) {
        android.graphics.drawable.Drawable d = getContext().getDrawable(Alerts.ICONS[s.act]).mutate();
        d.setTint(color);
        d.setBounds(Math.round((x - size / 2) * k), Math.round((y - size / 2) * k), Math.round((x + size / 2) * k), Math.round((y + size / 2) * k));
        d.draw(g);
    }

    private String left() { return s.complete ? "Completo" : Engine.hm(s.mainAt - now, s.goal); }
    private String when() { return (s.complete ? "desde las " : s.goal ? "a las " : "antes de las ") + Engine.clock(s.mainAt); }
    /** De lo de hoy, lo que mas importa segun se conduce o se descansa. */
    private String extra() {
        if (s.act == Engine.REST) return plan == null ? "" : "Sales " + (plan.exit - now < 20 * Engine.H ? "a las " + Engine.clock(plan.exit) : day(plan.exit));
        return s.van && s.dayDrive == 0 ? "Hoy " + Engine.hm(work, false) + " de trabajo" : "Hoy " + Engine.hm(s.dayDrive, false) + " de " + (s.dayDrive > 9 * Engine.H ? 10 : 9) + ":00";
    }

    private void filled() {
        Scale q = Scale.of(s, now);
        int col = s.over ? RingView.ALERT : RingView.LIGHT[s.act];
        glow(s.over ? 0xFFA32020 : GLOW[s.act], s.over ? 0xFF1A0505 : FAR[s.act]);
        ring(227, 227, 209, 17, -90, 360, col & 0xFFFFFF | 0x2E000000);
        float part = s.over ? 1 : q.part(q.value);
        if (part > .002f) ring(227, 227, 209, 17, -90, 360 * part, col);
        icon(WHITE, 227, 92, 50);
        mid(left(), 232, 118, 330, WHITE, true);
        mid(s.mainLabel, 279, 29, 344, WHITE, true);
        mid(when(), 315, 27, 320, WHITE, false);
        mid(extra(), 352, 23, 270, 0xFFF3F5F7, false);
        dots(389);
        spoken();
    }

    private void dash() {
        Scale q = Scale.of(s, now);
        int col = s.over ? RingView.ALERT : RingView.COLORS[s.act];
        float part = s.over ? 1 : q.part(q.value);
        int[] zone = {RingView.COLORS[Engine.WORK], RingView.ALERT, RingView.COLORS[Engine.REST]};
        ring(227, 227, 215, 8, Scale.angle(0) - 90, 250, 0xFF23292F);
        if (part > .002f) ring(227, 227, 215, 8, Scale.angle(0) - 90, 250 * part, col);
        int n = (int) (q.max * 4 / q.step);
        for (int i = 0; i <= n; i++) {
            long t = i * q.step / 4;
            int c = i % 4 == 0 ? WHITE : 0xFFC3CAD2;
            for (long[] z : q.zones) if (t >= z[0] && t <= z[1]) c = zone[(int) z[2]];
            double a = Math.toRadians(Scale.angle(q.part(t)));
            float in = i % 4 == 0 ? 172 : i % 2 == 0 ? 180 : 188, x = (float) Math.sin(a), y = -(float) Math.cos(a);
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth((i % 4 == 0 ? 6 : 3) * k); p.setColor(c);
            g.drawLine((227 + in * x) * k, (227 + in * y) * k, (227 + 199 * x) * k, (227 + 199 * y) * k, p);
            if (i % 4 != 0) continue;
            float b = Scale.angle(q.part(t));
            double e = Math.toRadians(Math.abs(b) > 118 ? Math.signum(b) * 113 : b);
            p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setColor(0xFFC9C9CF); p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(27 * k);
            g.drawText(q.label(t), (227 + 146 * (float) Math.sin(e)) * k, (227 - 146 * (float) Math.cos(e) + 9) * k, p);
        }
        double a = Math.toRadians(Scale.angle(part));
        float x = (float) Math.sin(a), y = -(float) Math.cos(a);
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(10 * k); p.setColor(col);
        g.drawLine((227 + 50 * x) * k, (227 + 50 * y) * k, (227 + 124 * x) * k, (227 + 124 * y) * k, p);
        p.setStyle(Paint.Style.FILL); p.setColor(0xFF17191C); g.drawCircle(227 * k, 227 * k, 39 * k, p);
        ring(227, 227, 39, 3.5f, 0, 360, col);
        icon(col, 227, 227, 44);
        mid(left(), 343, 72, 190, WHITE, true);
        mid(s.mainLabel, 374, 24, 290, WHITE, true);
        mid(when(), 402, 22, 210, DIM, false);
        dots(430);
        spoken();
    }

    private void dial(float x, float y, float part, int color, String value, String name) {
        ring(x, y, 48, 12, 0, 360, color & 0xFFFFFF | 0x33000000);
        if (part > .004f) ring(x, y, 48, 12, -90, 360 * Math.min(1, part), color);
        text(value, x, y + 10, 28, 74, WHITE, true, Paint.Align.CENTER);
        text(name, x, y + 79, 20, 134, 0xFFC9C9CF, false, Paint.Align.CENTER);
    }

    /** Hoy en cuatro relojes pequeños, y debajo el vehiculo y la salida. */
    private void dials(boolean isVan, long done, long lim, int col) {
        int green = RingView.COLORS[Engine.REST], amber = RingView.COLORS[Engine.WORK];
        mid("Hoy", 62, 26, 200, WHITE, true);
        dots(432);
        if (s.empty) { none(); return; }
        java.util.List<String> foot = new java.util.ArrayList<>();
        dial(149, 134, done / (float) lim, col, Engine.hm(done, false), isVan ? "trabajo" : "de " + lim / Engine.H + " h");
        if (s.act == Engine.REST) {
            int h = s.elapsed < 9 * Engine.H ? 9 : s.elapsed < 11 * Engine.H ? 11 : s.elapsed < 24 * Engine.H ? 24 : 45;
            long at = s.actStart + h * Engine.H;
            dial(305, 134, s.elapsed / (float) (h * Engine.H), green, Engine.hm(s.elapsed, false), "Descanso");
            foot.add(h + " h a las " + (h > 11 ? day(at) : Engine.clock(at)));
        } else {
            boolean planned = plan != null && plan.by >= 0, full = planned ? now <= plan.by : now <= s.restNormalBy, less = planned ? now <= plan.byReduced : now <= s.restReducedBy;
            long by = planned ? full || plan.byReduced < 0 ? plan.by : plan.byReduced : full ? s.restNormalBy : s.restReducedBy;
            dial(305, 134, Math.max(0, by - now) / (13f * Engine.H), full ? green : less ? amber : RingView.ALERT, Engine.clock(by), planned || full ? "Acaba antes" : "9 h antes de");
        }
        dial(149, 278, s.weekDrive / (56f * Engine.H), s.weekDrive > 56 * Engine.H ? RingView.ALERT : RingView.COLORS[Engine.DRIVE], Engine.hm(s.weekDrive, false), "semana");
        dial(305, 278, s.reducedUsed / 3f, RingView.COLORS[Engine.AVAIL], s.reducedUsed + " de 3", "Reducidos");
        if (!plate.isEmpty() || s.van) foot.add(plate.isEmpty() ? "Furgón" : plate); else if (s.act != Engine.REST) foot.add("10 h: " + s.extendedUsed + " de 2");
        if (plan != null) foot.add((sameNext() ? "Mañana " : "Salida ") + (sameNext() ? Engine.clock(plan.exit) : day(plan.exit)));
        mid(String.join(" · ", foot), 399, 23, 278, WHITE, true);
    }

    private boolean sameNext() {
        return Instant.ofEpochMilli(plan.exit).atZone(ZoneId.systemDefault()).toLocalDate().equals(Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().plusDays(1));
    }

    private void none() { mid("Aún no hay datos", 236, 28, 330, DIM, false); }

    private void today() {
        boolean van = s.van && s.dayDrive == 0;
        long lim = van ? 13 * Engine.H : s.dayDrive > 9 * Engine.H ? 10 * Engine.H : 9 * Engine.H, done = s.empty ? 0 : van ? work : s.dayDrive;
        int col = !van && s.dayDrive > s.dayLimit ? RingView.ALERT : RingView.COLORS[van ? Engine.WORK : Engine.DRIVE];
        if (style == DASH) { dials(van, done, lim, col); return; }
        if (style == COLOR) glow(ROWS[van ? Engine.WORK : Engine.DRIVE], 0xFF080605);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(17 * k); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(style == COLOR ? col & 0xFFFFFF | 0x33000000 : RingView.TRACK);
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
            if (!plate.isEmpty() || s.van) row("Vehículo", plate.isEmpty() ? "Furgón" : plate, s.van ? this.van : truck, false);
            else row("Días de 10 h", s.extendedUsed + " de 2", s.extendedUsed > 2 ? RingView.ALERT : WHITE, false);
        }
        if (plan != null) {
            boolean next = sameNext();
            row(next ? "Mañana" : "Salida", next ? Engine.clock(plan.exit) : day(plan.exit), s.act != Engine.REST ? WHITE
                    : plan.level == Engine.Plan.GOOD ? green : plan.level == Engine.Plan.REDUCED ? amber : RingView.ALERT, true);
        } else row("Reducidos", s.reducedUsed + " de 3", WHITE, true);
        mid(van ? "sin tacógrafo" : Engine.hm(done, false) + " de " + lim / Engine.H + " h", 370, 22, 220, soft, false);
    }

    private void weekly() {
        if (style == COLOR) glow(ROWS[Engine.REST], 0xFF050807);
        L = style == PLAIN ? 56 : 76; R = 454 - L;
        if (style != PLAIN && !s.empty) {
            boolean off = s.act == Engine.REST;
            int c = RingView.COLORS[off ? Engine.REST : Engine.DRIVE];
            float f = off ? s.elapsed / (float) (45 * Engine.H + s.owed()) : s.weekDrive / (56f * Engine.H);
            ring(227, 227, 214, 10, 0, 360, c & 0xFFFFFF | 0x33000000);
            if (f > .002f) ring(227, 227, 214, 10, -90, 360 * Math.min(1, f), c);
        }
        dots(398);
        boolean in = s.act == Engine.REST && s.elapsed >= 24 * Engine.H;
        mid(in ? "Semanal en curso" : "Descanso semanal", 84, 27, 270, soft, false);
        if (s.empty) { none(); return; }
        long owed = s.owed();
        mid(Engine.hm(in ? s.elapsed : 45 * Engine.H + owed, !in) + " h", 154, 66, 330, WHITE, true);
        int amber = RingView.COLORS[Engine.WORK];
        if (s.wouldOwe > 0) mid(s.needFull ? "debería llegar a 45 h" : "si sales, debes " + Engine.hm(s.wouldOwe, true) + " h", 200, 25, 370, amber, false);
        else if (in) mid("hecho", 200, 25, 370, RingView.COLORS[Engine.REST], false);
        else if (owed > 0) mid("45 h + lo que debes", 200, 25, 370, amber, false);
        else if (s.needFull) mid("tiene que ser normal", 200, 25, 370, amber, false);
        else mid("o reducido desde 24 h", 200, 25, 370, soft, false);
        y = 218;
        if (s.act == Engine.REST && s.elapsed < 45 * Engine.H) row("45 h a las", day(s.actStart + 45 * Engine.H), WHITE, false);
        else if (s.act != Engine.REST) row("Empezar antes de", s.weeklyBy < 0 ? "--" : day(s.weeklyBy), s.weeklyBy >= 0 && now > s.weeklyBy ? RingView.ALERT : WHITE, false);
        row("Debes", owed > 0 ? Engine.hm(owed, true) + " h" : "nada", owed > 0 ? amber : RingView.COLORS[Engine.REST], false);
        row("Semana", Engine.hm(s.weekDrive, false) + " de 56", s.weekDrive > 56 * Engine.H ? RingView.ALERT : WHITE, true);
    }
}
