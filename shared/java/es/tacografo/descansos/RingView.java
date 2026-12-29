package es.tacografo.descansos;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

/** La cuenta atras principal, como un velocimetro. Los colores de las actividades los usan tambien el reloj y los avisos. */
final class RingView extends View {
    static final int[] COLORS = {0xFFFF7A59, 0xFFF2C14E, 0xFF6FB1FF, 0xFF4CD08A, 0xFFB4BCC6};
    static final int DIM = 0xFFB4BCC6, TRACK = 0xFF262C34, ALERT = 0xFFFF4D4D;
    private final Gauge gauge = new Gauge();
    private Engine.Status s;
    private long now;

    RingView(Context c) { super(c); }

    void set(Engine.Status s, long now) {
        this.s = s; this.now = now;
        setContentDescription(s.empty ? "Sin actividad" : (s.pauseDone ? "Pausa hecha" : s.name()) + ". " + s.mainLabel + (s.complete ? "" : ": "
                + Engine.hm(s.mainAt - now, s.goal)));
        invalidate();
    }

    @Override protected void onDraw(Canvas g) {
        if (s == null) return;
        // El dibujo mide 454 x 430: ocupa el alto y va centrado.
        float k = Math.min(getWidth() / 454f, getHeight() / 430f);
        gauge.draw(getContext(), g, k, (getWidth() - 454 * k) / 2, s, now, false);
    }
}
