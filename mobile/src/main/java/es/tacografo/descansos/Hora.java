package es.tacografo.descansos;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.function.IntConsumer;

/** Poner una hora, con las ruedas de Samsung o con botones, segun lo que se haya elegido en Personalizar. */
final class Hora {
    private static final int WHITE = 0xFFFFFFFF, DIM = RingView.DIM, DARK = 0xFF101418;

    /** Una rueda sin fin. Se mueve con el dedo, con un toque en el de arriba o el de abajo, y se para siempre en un numero. */
    static final class Rueda extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int count, step;
        private final float row;
        private final IntConsumer change;
        private float at, last, down;
        private boolean moved;
        private int told;
        private VelocityTracker speed;
        private ValueAnimator run;

        Rueda(Context c, int count, int step, int value, IntConsumer change) {
            super(c);
            this.count = count; this.step = step; this.change = change;
            row = 56 * getResources().getDisplayMetrics().density;
            at = told = value / step;
            p.setTextAlign(Paint.Align.CENTER);
            setFocusable(true);
            say();
        }

        int value() { return Math.floorMod(Math.round(at), count) * step; }
        private void say() { setContentDescription((count == 24 ? "Hora " : "Minutos ") + value()); }

        /** Por el camino mas corto. */
        void set(int value) {
            float to = value / step, turn = Math.round((at - to) / count) * count;
            go(to + turn);
        }

        private void go(float to) {
            if (run != null) run.cancel();
            run = ValueAnimator.ofFloat(at, Math.round(to)).setDuration(Math.min(900, 180 + Math.round(Math.abs(to - at) * 45)));
            run.setInterpolator(new DecelerateInterpolator(1.8f));
            run.addUpdateListener(a -> move((float) a.getAnimatedValue()));
            run.start();
        }

        private void move(float to) {
            at = to;
            if (Math.round(at) != told) { told = Math.round(at); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); say(); change.accept(value()); }
            invalidate();
        }

        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), Math.round(row * 3.3f)); }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (speed == null) speed = VelocityTracker.obtain();
            speed.addMovement(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    getParent().requestDisallowInterceptTouchEvent(true);
                    if (run != null) run.cancel();
                    last = down = e.getY(); moved = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (Math.abs(e.getY() - down) > row * .12f) moved = true;
                    if (moved) move(at - (e.getY() - last) / row);
                    last = e.getY();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    speed.computeCurrentVelocity(1000);
                    float v = moved ? -speed.getYVelocity() / row : 0;
                    speed.recycle(); speed = null;
                    if (!moved && e.getActionMasked() == MotionEvent.ACTION_UP) { performClick(); go(Math.round(at) + Math.round((e.getY() - getHeight() / 2f) / row)); }
                    else go(at + Math.max(-count, Math.min(count, v * .22f)));
                    return true;
                default: return true;
            }
        }

        @Override public boolean performClick() { return super.performClick(); }

        @Override protected void onDraw(Canvas g) {
            float mid = getHeight() / 2f, d = row / 56;
            p.setTypeface(Gauge.bold);
            for (int i = Math.round(at) - 2; i <= Math.round(at) + 2; i++) {
                float off = i - at, k = Math.min(1, Math.abs(off));
                p.setTextSize((44 - 13 * k) * d);
                p.setColor(WHITE);
                p.setAlpha(Math.round(255 * Math.max(0, Math.abs(off) < 1 ? 1 - .62f * k : .38f - .38f * Math.min(1, (Math.abs(off) - 1) / .45f))));
                int n = Math.floorMod(i, count) * step;
                g.drawText((n < 10 ? "0" : "") + n, getWidth() / 2f, mid + off * row * (1 - .04f * Math.abs(off)) - (p.ascent() + p.descent()) / 2, p);
            }
        }
    }

    private static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    private static TextView chip(Activity a, String s, float size, boolean on, Runnable r) {
        TextView v = new TextView(a);
        v.setText(s); v.setTextSize(size); v.setGravity(Gravity.CENTER); v.setMaxLines(1);
        Estilo.bold(v);
        light(v, on);
        v.setOnClickListener(x -> r.run());
        return v;
    }

    private static void light(TextView v, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Estilo.c(on ? Estilo.LINK : 0xFF262C34)); g.setCornerRadius(dp(v.getContext(), Estilo.r(13)));
        v.setBackground(g);
        v.setTextColor(on ? DARK : WHITE);
        v.setSelected(on);
    }

    /** Las horas de salida puestas en los servicios, como mucho cuatro. */
    static int[] usual(Context c) {
        TreeSet<Integer> l = new TreeSet<>();
        for (Turnos.Hours h : Agenda.load(c).services.values()) { if (h.normal >= 0) l.add(h.normal); }
        List<Integer> r = new ArrayList<>(l);
        while (r.size() > 4) r.remove(r.size() / 2);
        return r.stream().mapToInt(i -> i).toArray();
    }

    static String text(int m) { return (m / 60 < 10 ? "0" : "") + m / 60 + ":" + (m % 60 < 10 ? "0" : "") + m % 60; }

    /** exact: minuto a minuto, para corregir lo que ya ha pasado; si no, de cinco en cinco y con las horas de siempre a mano. */
    static void pick(Activity a, String title, int now, boolean exact, IntConsumer done) {
        if (Estilo.hours == 1 && !exact) { buttons(a, title, now, done); return; }
        LinearLayout all = new LinearLayout(a), l = new LinearLayout(a);
        all.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        int[] at = {now / 60, now % 60};
        int step = exact || now % 5 != 0 ? 1 : 5;
        int[] fast = exact ? new int[0] : usual(a);
        TextView[] chips = new TextView[fast.length];
        Runnable paint = () -> { for (int i = 0; i < fast.length; i++) if (chips[i] != null) light(chips[i], fast[i] == at[0] * 60 + at[1]); };
        Rueda h = new Rueda(a, 24, 1, at[0], x -> { at[0] = x; paint.run(); }), m = new Rueda(a, 60 / step, step, at[1], x -> { at[1] = x; paint.run(); });
        TextView dots = new TextView(a);
        dots.setText(":"); dots.setTextSize(38); dots.setTextColor(WHITE); dots.setPadding(0, 0, 0, dp(a, 6));
        Estilo.bold(dots);
        l.addView(h, new LinearLayout.LayoutParams(dp(a, 104), -2));
        l.addView(dots);
        l.addView(m, new LinearLayout.LayoutParams(dp(a, 104), -2));
        all.addView(l);
        if (fast.length > 1) {
            LinearLayout c = new LinearLayout(a);
            for (int i = 0; i < fast.length; i++) {
                int f = fast[i];
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(a, 44), 1);
                p.setMarginStart(i == 0 ? 0 : dp(a, 7));
                c.addView(chips[i] = chip(a, text(f), 16, f == now, () -> { h.set(f / 60); if (f % step == 0) m.set(f % 60); }), p);
            }
            all.addView(c);
        }
        new Ventana(a).setTitle(title).setView(all).setPositiveButton("Guardar", (d, w) -> done.accept(h.value() * 60 + m.value())).setNegativeButton("Cancelar", null).show();
    }

    private static void buttons(Activity a, String title, int now, IntConsumer done) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        int[] at = {now / 60, now % 60};
        TextView big = new TextView(a);
        big.setTextSize(44); big.setTextColor(WHITE); big.setGravity(Gravity.CENTER);
        Estilo.bold(big);
        l.addView(big);
        List<TextView> hs = new ArrayList<>(), ms = new ArrayList<>();
        Runnable paint = () -> {
            big.setText(text(at[0] * 60 + at[1]));
            for (int i = 0; i < 24; i++) light(hs.get(i), i == at[0]);
            for (int i = 0; i < 12; i++) light(ms.get(i), i * 5 == at[1]);
        };
        grid(a, l, "Hora", 24, 1, hs, x -> { at[0] = x; paint.run(); });
        grid(a, l, "Minutos", 12, 5, ms, x -> { at[1] = x; paint.run(); });
        paint.run();
        AlertDialog d = new Ventana(a).setTitle(title).setView(l).setPositiveButton("Guardar", (x, w) -> done.accept(at[0] * 60 + at[1])).setNegativeButton("Cancelar", null).show();
    }

    private static void grid(Activity a, LinearLayout to, String name, int n, int by, List<TextView> keep, IntConsumer r) {
        TextView t = new TextView(a);
        t.setText(name); t.setTextSize(14); t.setTextColor(DIM); t.setPadding(dp(a, 2), dp(a, 8), 0, dp(a, 5));
        to.addView(t);
        LinearLayout row = null;
        for (int i = 0; i < n; i++) {
            int v = i * by;
            if (i % 6 == 0) { row = new LinearLayout(a); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(a, 44)); p.topMargin = i == 0 ? 0 : dp(a, 6); to.addView(row, p); }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
            p.setMarginStart(i % 6 == 0 ? 0 : dp(a, 6));
            TextView c = chip(a, (v < 10 ? "0" : "") + v, 17, false, () -> r.accept(v));
            c.setContentDescription(name + " " + v);
            keep.add(c);
            row.addView(c, p);
        }
    }

    private Hora() { }
}
