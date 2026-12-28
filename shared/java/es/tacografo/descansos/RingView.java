package es.tacografo.descansos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/** Anillo con la cuenta atras principal. Se usa en el movil y en el reloj. */
final class RingView extends View {
    static final int[] COLORS = {0xFFFF7A59, 0xFFF2C14E, 0xFF6FB1FF, 0xFF4CD08A, 0xFFB4BCC6};
    static final int DIM = 0xFFB4BCC6, TRACK = 0xFF262C34, ALERT = 0xFFFF4D4D;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Engine.Status s;
    private long now;

    RingView(Context c) { super(c); }

    void set(Engine.Status s, long now) {
        this.s = s; this.now = now;
        setContentDescription(s.empty ? "Sin actividad" : (s.pauseDone ? "Pausa hecha" : Engine.NAMES[s.act]) + ". " + s.mainLabel + (s.complete ? "" : ": "
                + Engine.hm(s.mainAt - now, s.goal)));
        invalidate();
    }

    private void text(Canvas g, String t, float cx, float y, float size, float max, int color, boolean bold) {
        p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setColor(color);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT); p.setTextSize(size);
        float w = p.measureText(t);
        if (w > max) p.setTextSize(size * max / w);
        g.drawText(t, cx, y, p);
    }

    @Override protected void onDraw(Canvas g) {
        float d = Math.min(getWidth(), getHeight()), cx = getWidth() / 2f, cy = getHeight() / 2f;
        float st = d * 0.045f, r = d / 2 - st;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(st); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(TRACK);
        g.drawCircle(cx, cy, r, p);
        if (s == null || s.empty) {
            text(g, "Elige actividad", cx, cy + d * .03f, d * .09f, d * .75f, 0xFFFFFFFF, true);
            return;
        }
        int col = s.over ? ALERT : COLORS[s.act];
        float f = s.mainAt <= s.mainFrom ? 1 : (now - s.mainFrom) / (float) (s.mainAt - s.mainFrom);
        p.setColor(col);
        g.drawArc(cx - r, cy - r, cx + r, cy + r, -90, 360 * Math.max(0.002f, Math.min(1, f)), false, p);
        boolean rest = s.goal;
        text(g, (s.pauseDone ? "Pausa hecha" : Engine.NAMES[s.act]) + " " + Engine.hm(s.elapsed, false), cx, cy - d * .21f, d * .068f, d * .62f, col, true);
        text(g, s.complete ? "Completo" : Engine.hm(s.mainAt - now, rest), cx, cy + d * .055f, d * .25f, d * .76f, 0xFFFFFFFF, true);
        text(g, s.mainLabel, cx, cy + d * .16f, d * .062f, d * .78f, 0xFFFFFFFF, false);
        text(g, (s.complete ? "desde las " : rest ? "a las " : "antes de las ") + Engine.clock(s.mainAt), cx, cy + d * .25f, d * .062f, d * .65f, DIM, false);
    }
}
