package es.tacografo.descansos;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.IntConsumer;

/** La barra de abajo: Hoy, Turnos, Semana y Mas. */
final class Nav {
    static final int TODAY = 0, SHIFTS = 1, WEEK = 2, MORE = 3;
    private static final String[] NAMES = {"Hoy", "Turnos", "Semana", "Más"};
    private static final int[] ICONS = {R.drawable.ic_nav_hoy, R.drawable.ic_nav_turnos, R.drawable.ic_nav_semana, R.drawable.ic_nav_mas};

    static LinearLayout bar(Activity a, IntConsumer go) {
        float d = a.getResources().getDisplayMetrics().density;
        LinearLayout l = new LinearLayout(a);
        l.setBackgroundColor(0xFF151A1F);
        for (int i = 0; i < 4; i++) {
            int n = i;
            LinearLayout c = new LinearLayout(a);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setGravity(Gravity.CENTER);
            ImageView v = new ImageView(a);
            v.setImageResource(ICONS[i]);
            c.addView(v, new LinearLayout.LayoutParams(Math.round(25 * d), Math.round(25 * d)));
            TextView t = new TextView(a);
            t.setText(NAMES[i]); t.setTextSize(13); t.setTypeface(Typeface.DEFAULT_BOLD); t.setMaxLines(1); t.setGravity(Gravity.CENTER);
            t.setPadding(0, Math.round(3 * d), 0, 0);
            c.addView(t);
            c.setContentDescription("Ir a " + NAMES[i]);
            c.setOnClickListener(x -> go.accept(n));
            l.addView(c, new LinearLayout.LayoutParams(0, Math.round(66 * d), 1));
        }
        return l;
    }

    static void select(LinearLayout bar, int on) {
        for (int i = 0; i < 4; i++) {
            LinearLayout c = (LinearLayout) bar.getChildAt(i);
            int color = i == on ? RingView.COLORS[Engine.AVAIL] : RingView.DIM;
            ((ImageView) c.getChildAt(0)).setColorFilter(color);
            ((TextView) c.getChildAt(1)).setTextColor(color);
            c.setSelected(i == on);
        }
    }

    private Nav() { }
}
