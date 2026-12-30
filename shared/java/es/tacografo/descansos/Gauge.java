package es.tacografo.descansos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

/** El velocimetro, igual en el movil y en el reloj. Medidas sobre un ancho de 454, con el centro en 227, 227. */
final class Gauge {
    private static final int WHITE = 0xFFFFFFFF, DIM = RingView.DIM, HUB = 0xFF2B333B;
    private static final int[] ZONES = {RingView.COLORS[Engine.WORK], RingView.ALERT, RingView.COLORS[Engine.REST]};
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path needle = new Path();
    /** La letra: la pone el movil al abrirse. */
    static Typeface plain = Typeface.DEFAULT, bold = Typeface.DEFAULT_BOLD;
    private Canvas g;
    private float k, dx;

    private void text(String t, float x, float base, float size, float max, int color, boolean bold) {
        p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setColor(color);
        p.setTypeface(bold ? Gauge.bold : plain); p.setTextSize(size * k);
        float w = p.measureText(t);
        if (w > max * k) p.setTextSize(size * k * max * k / w);
        g.drawText(t, dx + x * k, base * k, p);
    }

    private static float x(float a, float r) { return 227 + r * (float) Math.sin(Math.toRadians(a)); }
    private static float y(float a, float r) { return 227 - r * (float) Math.cos(Math.toRadians(a)); }

    private void arc(float a, float b, int color) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(22 * k); p.setStrokeCap(Paint.Cap.BUTT); p.setColor(color);
        g.drawArc(dx + 27 * k, 27 * k, dx + 427 * k, 427 * k, Scale.angle(a) - 90, 250 * (b - a), false, p);
    }

    /** watch: las letras de abajo, mas juntas, para que quepan en el circulo. */
    void draw(Context c, Canvas canvas, float unit, float left, Engine.Status s, long now, boolean watch) {
        g = canvas; k = unit; dx = left;
        Scale q = Scale.of(s, now);
        int col = s.empty ? DIM : s.over ? RingView.ALERT : RingView.COLORS[s.act];
        float part = s.over ? 1 : q.part(q.value);
        arc(0, 1, HUB);
        for (long[] z : q.zones) arc(q.part(z[0]), q.part(z[1]), ZONES[(int) z[2]] & 0xFFFFFF | 0x55000000);
        if (part > 0.002f && !watch && !s.over && !s.empty)
            p.setShader(new android.graphics.LinearGradient(dx + 27 * k, 400 * k, dx + 427 * k, 27 * k, RingView.DEEP[s.act], RingView.LIGHT[s.act], android.graphics.Shader.TileMode.CLAMP));
        if (part > 0.002f) arc(0, part, col);
        p.setShader(null);
        int n = (int) (q.max * 2 / q.step);
        for (int i = 0; i <= n; i++) {
            long t = i * q.step / 2;
            float a = Scale.angle(q.part(t));
            boolean big = i % 2 == 0;
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth((big ? 4 : 2) * k); p.setColor(big ? WHITE : 0xFF7B858F);
            g.drawLine(dx + x(a, 184) * k, y(a, 184) * k, dx + x(a, big ? 166 : 175) * k, y(a, big ? 166 : 175) * k, p);
            if (!big) continue;
            float b = Math.abs(a) > 118 ? Math.signum(a) * 115 : a; // hueco para la cifra grande
            text(q.label(t), x(b, 147), y(b, 147) + 8.5f, 24, 60, WHITE, true);
        }
        g.save();
        g.rotate(Scale.angle(part), dx + 227 * k, 227 * k);
        needle.rewind();
        needle.moveTo(dx + 219 * k, 227 * k); needle.lineTo(dx + 224.4f * k, 104 * k); needle.quadTo(dx + 227 * k, 99 * k, dx + 229.6f * k, 104 * k);
        needle.lineTo(dx + 235 * k, 227 * k); needle.close();
        p.setStyle(Paint.Style.FILL); p.setColor(col);
        g.drawPath(needle, p);
        g.restore();
        p.setColor(HUB); g.drawCircle(dx + 227 * k, 227 * k, 46 * k, p);
        p.setColor(0xFF12161A); g.drawCircle(dx + 227 * k, 227 * k, 43 * k, p);
        if (s.empty) return;
        Drawable d = c.getDrawable(Alerts.ICONS[s.act]).mutate();
        d.setTint(col);
        d.setBounds(Math.round(dx + 202 * k), Math.round(202 * k), Math.round(dx + 252 * k), Math.round(252 * k));
        d.draw(g);
        text(s.complete ? "Completo" : Engine.hm(s.mainAt - now, s.goal), 227, watch ? 352 : 358, watch ? 84 : 92, 196, WHITE, true);
        text(s.mainLabel, 227, watch ? 384 : 393, watch ? 25 : 24, watch ? 300 : 400, WHITE, true);
        text((s.complete ? "desde las " : s.goal ? "a las " : "antes de las ") + Engine.clock(s.mainAt), 227, watch ? 411 : 421, watch ? 23 : 22, watch ? 215 : 400, DIM, false);
    }
}
