package es.tacografo.descansos;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

/** Elegir un dia en un mes como el de Turnos, con lo que toca cada dia. */
final class Fecha {
    private static final int WHITE = 0xFFFFFFFF, DIM = RingView.DIM;
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", CuadranteActivity.ES);
    private final Activity a;
    private final Turnos t;
    private final LocalDate min, max;
    private final LinearLayout l;
    private LocalDate on, month;

    /** min y max pueden ser null. */
    static void pick(Activity a, String title, LocalDate now, LocalDate min, LocalDate max, Consumer<LocalDate> done) {
        Fecha f = new Fecha(a, now, min, max);
        new Ventana(a).setTitle(title).setView(f.l).setPositiveButton("Guardar", (d, w) -> done.accept(f.on)).setNegativeButton("Cancelar", null).show();
    }

    private Fecha(Activity a, LocalDate now, LocalDate min, LocalDate max) {
        this.a = a; this.min = min; this.max = max;
        on = now; month = now.withDayOfMonth(1);
        t = Agenda.load(a);
        l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        draw();
    }

    private int dp(float v) { return Math.round(v * a.getResources().getDisplayMetrics().density); }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView v = new TextView(a);
        v.setText(s); v.setTextSize(size); v.setTextColor(Estilo.c(color)); v.setGravity(Gravity.CENTER); v.setMaxLines(1);
        if (bold) Estilo.bold(v);
        return v;
    }

    private TextView arrow(String s, String what, int by) {
        TextView v = text(s, 28, Estilo.LINK, true);
        LocalDate to = month.plusMonths(by);
        boolean ok = by < 0 ? min == null || !to.plusMonths(1).minusDays(1).isBefore(min) : max == null || !to.isAfter(max);
        v.setAlpha(ok ? 1 : .25f);
        v.setContentDescription(what);
        if (ok) v.setOnClickListener(x -> { month = to; draw(); });
        return v;
    }

    private void draw() {
        l.removeAllViews();
        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        String m = MONTH.format(month);
        TextView name = text(m.substring(0, 1).toUpperCase(CuadranteActivity.ES) + m.substring(1), 18, WHITE, true);
        head.addView(arrow("‹", "Mes anterior", -1), new LinearLayout.LayoutParams(dp(52), dp(46)));
        head.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(arrow("›", "Mes siguiente", 1), new LinearLayout.LayoutParams(dp(52), dp(46)));
        l.addView(head);
        LinearLayout days = new LinearLayout(a);
        for (String s : new String[]{"L", "M", "X", "J", "V", "S", "D"}) days.addView(text(s, 13, DIM, false), new LinearLayout.LayoutParams(0, -2, 1));
        l.addView(days);
        LocalDate d = month.minusDays(month.getDayOfWeek().getValue() - 1);
        // Siempre seis filas, para que la ventana no cambie de alto al pasar de mes.
        for (int w = 0; w < 6; w++) {
            LinearLayout r = new LinearLayout(a);
            for (int i = 0; i < 7; i++, d = d.plusDays(1)) {
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(48), 1);
                p.setMargins(dp(2), dp(2), dp(2), dp(2));
                r.addView(cell(d), p);
            }
            l.addView(r);
        }
    }

    private LinearLayout cell(LocalDate d) {
        LinearLayout c = new LinearLayout(a);
        if (d.getMonthValue() != month.getMonthValue()) return c;
        Turnos.Shift s = t.on(d);
        boolean free = s != null && s.free, ok = (min == null || !d.isBefore(min)) && (max == null || !d.isAfter(max));
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(Estilo.r(10)));
        g.setColor(free ? Marca.fill(s.mark()) : Estilo.c(0xFF262D35));
        if (d.equals(on)) g.setStroke(dp(2.5f), Estilo.c(Estilo.LINK));
        c.setBackground(g);
        c.addView(text("" + d.getDayOfMonth(), 15.5f, !Calendario.on(a, d).isEmpty() ? Calendario.RED : free ? Marca.ink(s.mark()) : WHITE, true));
        if (s != null) c.addView(text(s.brief(), 9.5f, free ? Marca.ink(s.mark()) : s.service.isEmpty() ? DIM : CuadranteActivity.tint(t, s.service), true));
        c.setAlpha(ok ? 1 : .3f);
        c.setSelected(d.equals(on));
        c.setContentDescription(CuadranteActivity.LONG.format(d) + (s == null ? "" : ", " + s.title()));
        LocalDate day = d;
        if (ok) c.setOnClickListener(v -> { on = day; draw(); });
        return c;
    }
}
