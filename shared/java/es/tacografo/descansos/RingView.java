package es.tacografo.descansos;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

/** La cuenta atras principal, como un velocimetro. Los colores de las actividades los usan tambien el reloj y los avisos. */
final class RingView extends View {
    static final int[] COLORS = {0xFFFF7A59, 0xFFF2C14E, 0xFF6FB1FF, 0xFF4CD08A, 0xFFB4BCC6};
    static final int DIM = 0xFFB4BCC6, TRACK = 0xFF262C34, ALERT = 0xFFFF4D4D;
    /** El degradado de cada actividad: claro, oscuro y el fondo apagado de las tarjetas. */
    static final int[] LIGHT = {0xFFFF9E6B, 0xFFFFD978, 0xFF9CCBFF, 0xFF6BE7A4, 0xFFC9CFD7}, DEEP = {0xFFF0552F, 0xFFE39A1E, 0xFF3B84E8, 0xFF1FA866, 0xFF8C95A0},
            SHADE = {0xFF4A1D12, 0xFF45320C, 0xFF14304F, 0xFF0F3A26, 0xFF262C34};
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
        float high = getHeight() - getPaddingTop() - getPaddingBottom(), k = Math.min((getWidth() - getPaddingLeft() - getPaddingRight()) / 454f, high / 430f);
        g.translate(0, getPaddingTop() + (high - 430 * k) / 2);
        gauge.draw(getContext(), g, k, (getWidth() - 454 * k) / 2, s, now, false);
    }
}
