package es.tacografo.descansos;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.IntConsumer;

/** El modo cabina: el velocimetro y los cuatro botones en grande, para verlo de un vistazo en el soporte. De pie o tumbado. */
final class Cabina extends LinearLayout {
    private static final int DARK = 0xFF101418, SOFT = 0xFFA6A6AC;
    private static final int[] ORDER = {Engine.DRIVE, Engine.REST, Engine.WORK, Engine.AVAIL};
    private static final String[] NAMES = {"Conducir", "Trabajo", "Dispon.", "Descanso"};
    private final RingView ring;
    private final TextView clock, cont, day, limit, side, stop;
    private final boolean wide;

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView v = new TextView(getContext());
        v.setText(s); v.setTextSize(size); v.setTextColor(color); v.setGravity(Gravity.CENTER);
        if (bold) Estilo.bold(v);
        return v;
    }

    Cabina(Activity a, IntConsumer act, Runnable close) {
        super(a);
        wide = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        setBackgroundColor(0xFF000000);
        setClickable(true); // lo de debajo no se toca
        setOrientation(wide ? HORIZONTAL : VERTICAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(dp(16), dp(10), dp(16), dp(16));
        LinearLayout top = new LinearLayout(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(clock = text("", 19, SOFT, true));
        top.addView(side = text("", 17, SOFT, true), new LayoutParams(0, -2, 1));
        TextView x = text("✕", 22, SOFT, true);
        x.setContentDescription("Cerrar el modo cabina");
        x.setOnClickListener(v -> close.run());
        top.addView(x, new LayoutParams(dp(56), dp(48)));
        stop = text("Parar la alarma", 20, 0xFFFFFFFF, true);
        GradientDrawable red = new GradientDrawable();
        red.setColor(0xFFB3261E); red.setCornerRadius(dp(20));
        stop.setBackground(red);
        stop.setOnClickListener(v -> { Alerts.stop(a); stop.setVisibility(GONE); });
        stop.setVisibility(GONE);
        ring = new RingView(a);
        LinearLayout sums = new LinearLayout(a);
        LinearLayout one = new LinearLayout(a), two = new LinearLayout(a);
        one.setOrientation(VERTICAL); two.setOrientation(VERTICAL);
        one.addView(cont = text("", 27, 0xFFFFFFFF, true)); one.addView(text("seguidas", 15, SOFT, false));
        two.addView(day = text("", 27, 0xFFFFFFFF, true)); two.addView(limit = text("", 15, SOFT, false));
        sums.addView(one, new LayoutParams(0, -2, 1)); sums.addView(two, new LayoutParams(0, -2, 1));
        LinearLayout grid = new LinearLayout(a);
        grid.setOrientation(VERTICAL);
        for (int i = 0; i < 4; i += 2) {
            LinearLayout r = new LinearLayout(a);
            for (int k = i; k < i + 2; k++) {
                LayoutParams p = new LayoutParams(0, -1, 1);
                p.setMargins(k > i ? dp(5) : 0, dp(5), k > i ? 0 : dp(5), dp(5));
                r.addView(tile(ORDER[k], act), p);
            }
            grid.addView(r, wide ? new LayoutParams(-1, 0, 1) : new LayoutParams(-1, dp(104)));
        }
        if (wide) {
            addView(ring, new LayoutParams(0, -1, 1));
            LinearLayout right = new LinearLayout(a);
            right.setOrientation(VERTICAL);
            right.setPadding(dp(16), 0, 0, 0);
            right.addView(top);
            right.addView(stop, new LayoutParams(-1, dp(56)));
            right.addView(grid, new LayoutParams(-1, 0, 1));
            addView(right, new LayoutParams(0, -1, 1));
        } else {
            addView(top, new LayoutParams(-1, -2));
            addView(stop, new LayoutParams(-1, dp(64)));
            addView(ring, new LayoutParams(-1, 0, 1));
            LayoutParams p = new LayoutParams(-1, -2);
            p.setMargins(0, dp(8), 0, dp(14));
            addView(sums, p);
            addView(grid, new LayoutParams(-1, -2));
        }
    }

    private View tile(int type, IntConsumer act) {
        boolean on = type == Engine.DRIVE; // solo se ve conduciendo
        LinearLayout c = new LinearLayout(getContext());
        c.setOrientation(VERTICAL);
        c.setGravity(Gravity.CENTER);
        ImageView i = new ImageView(getContext());
        i.setImageResource(Alerts.ICONS[type]);
        i.setColorFilter(on ? DARK : RingView.COLORS[type]);
        c.addView(i, new LayoutParams(dp(38), dp(38)));
        TextView t = text(NAMES[type], 20, on ? DARK : 0xFFFFFFFF, true);
        t.setPadding(0, dp(5), 0, 0);
        c.addView(t);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, on ? new int[]{RingView.LIGHT[type], RingView.DEEP[type]} : new int[]{0xFF1C1C20, 0xFF1C1C20});
        g.setCornerRadius(dp(26));
        c.setBackground(g);
        c.setContentDescription(Engine.NAMES[type] + ", en grande");
        c.setOnClickListener(v -> { v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); act.accept(type); });
        return c;
    }

    void set(Engine.Status s, long now) {
        ring.set(s, now);
        clock.setText(Engine.clock(now));
        String today = Engine.hm(s.dayDrive, false), of = (s.dayDrive > 9 * Engine.H ? "10" : "9") + ":00";
        side.setText(wide ? "Hoy " + today + " de " + of : "Conducción");
        cont.setText(Engine.hm(s.cont, false));
        day.setText(today);
        limit.setText("hoy, de " + of);
        stop.setVisibility(Ring.on ? VISIBLE : GONE);
    }
}
