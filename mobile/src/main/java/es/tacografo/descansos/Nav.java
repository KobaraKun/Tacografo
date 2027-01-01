package es.tacografo.descansos;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.function.IntConsumer;

/** La barra de abajo: Hoy, Turnos, Semana y Mas. Flotante, como las de Samsung, o pegada al borde como la de antes. */
final class Nav {
    static final int TODAY = 0, SHIFTS = 1, WEEK = 2, MORE = 3;
    private static final String[] NAMES = {"Hoy", "Turnos", "Semana", "Más"};
    private static final int[] ICONS = {R.drawable.ic_nav_hoy, R.drawable.ic_nav_turnos, R.drawable.ic_nav_semana, R.drawable.ic_nav_mas};
    /** Las formas de Personalizar, en el orden de Estilo.BAR. */
    static final int FLOAT = 0, MARK = 1, SMALL = 2, PLAIN = 3;
    /** El color de la actividad en vez de uno fijo. */
    static final int AUTO = -1;
    private static final int WHITE_ONE = Estilo.APP.length - 1;
    /** La ultima pestana marcada, para que la marca salga de ella al abrir otra pantalla. */
    private static int last = -1;
    /** El color del movil bajo la barra pegada, para volver a el. */
    private static Integer system;

    static int look(Context c) { int n = Estilo.prefs(c).getInt("estiloBarra", FLOAT); return n < 0 || n > PLAIN ? FLOAT : n; }

    /** El color elegido: su numero en Estilo.APP, o AUTO. La de antes sigue con el de la app. */
    static int chosen(Context c) {
        int n = Estilo.prefs(c).getInt("estiloBarraColor", look(c) == FLOAT ? AUTO : Estilo.accent);
        return n < AUTO || n >= Estilo.APP.length ? AUTO : n;
    }

    private static int tone(Context c, Engine.Status s) {
        int n = chosen(c);
        if (n != AUTO) return Estilo.APP[n];
        return s == null || s.empty ? Estilo.APP[Estilo.accent] : s.over ? RingView.ALERT : RingView.COLORS[s.act];
    }

    static LinearLayout bar(Activity a, IntConsumer go) {
        long now = Store.now(a);
        Bar l = new Bar(a, look(a), chosen(a) == AUTO ? tone(a, Store.status(a, Store.load(a), now, Store.testing(a))) : tone(a, null));
        for (int i = 0; i < 4; i++) {
            int n = i;
            LinearLayout c = new LinearLayout(a);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setGravity(Gravity.CENTER);
            ImageView v = new ImageView(a);
            v.setImageResource(ICONS[i]);
            c.addView(v, new LinearLayout.LayoutParams(l.dp(l.look == SMALL ? 27 : 25), l.dp(l.look == SMALL ? 27 : 25)));
            TextView t = new TextView(a);
            t.setText(NAMES[i]); t.setTextSize(l.look == FLOAT ? 12 : 13); Estilo.bold(t); t.setMaxLines(1); t.setGravity(Gravity.CENTER);
            t.setPadding(0, l.dp(l.look == FLOAT ? 1 : 3), 0, 0);
            if (l.look == SMALL) t.setVisibility(View.GONE);
            c.addView(t);
            c.setContentDescription("Ir a " + NAMES[i]);
            c.setOnClickListener(x -> go.accept(n));
            l.addView(c, new LinearLayout.LayoutParams(0, l.floats() ? -1 : l.dp(66), 1));
        }
        return l;
    }

    static void select(LinearLayout bar, int on) { ((Bar) bar).select(on); }

    /** En Automatico, al cambiar de actividad. */
    static void tint(LinearLayout bar, Engine.Status s) { ((Bar) bar).tint(tone(bar.getContext(), s)); }

    /** La pantalla con su barra. Si flota, lo de dentro llega hasta el borde y pasa por detras. */
    @SuppressWarnings("deprecation") static void place(Activity a, LinearLayout root, View content, LinearLayout bar) {
        Bar b = (Bar) bar;
        FrameLayout body = new FrameLayout(a);
        if (content.getParent() != null) ((ViewGroup) content.getParent()).removeView(content);
        body.addView(content, new FrameLayout.LayoutParams(-1, -1));
        View decor = a.getWindow().getDecorView();
        if (system == null) system = a.getWindow().getNavigationBarColor();
        int behind = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        decor.setSystemUiVisibility(b.floats() ? decor.getSystemUiVisibility() | behind : decor.getSystemUiVisibility() & ~behind);
        if (!b.floats()) {
            a.getWindow().setNavigationBarColor(system);
            room(content, 0);
            root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
            root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
            return;
        }
        a.getWindow().setNavigationBarColor(Color.TRANSPARENT);
        FrameLayout both = new FrameLayout(a);
        both.addView(body, new FrameLayout.LayoutParams(-1, -1));
        int screen = a.getResources().getConfiguration().screenWidthDp, high = b.dp(b.look == SMALL ? 56 : 62);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(b.dp(b.look == SMALL ? 232 : Math.min(screen - 28, 440)), high, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        both.addView(bar, p);
        under(bar, content, 0);
        // Al pasar por detras de los gestos, Android deja de apartar tambien la barra de la hora: se aparta aqui.
        root.setOnApplyWindowInsetsListener((v, i) -> { root.setPadding(0, i.getSystemWindowInsetTop(), 0, 0); under(bar, content, i.getSystemWindowInsetBottom()); return i; });
        root.addView(both, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    /** Por encima de la raya de gestos o de los botones del movil. */
    private static void under(LinearLayout bar, View content, int system) {
        Bar b = (Bar) bar;
        ViewGroup.MarginLayoutParams p = (ViewGroup.MarginLayoutParams) bar.getLayoutParams();
        p.bottomMargin = Math.max(b.dp(14), system + b.dp(4));
        bar.setLayoutParams(p);
        room(content, p.height + p.bottomMargin);
    }

    /** Sitio al final para que lo ultimo se pueda subir por encima de la barra. */
    private static void room(View v, int bottom) {
        if (v instanceof ScrollView) { ((ScrollView) v).setClipToPadding(false); v.setPadding(0, 0, 0, bottom); }
        else if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) room(((ViewGroup) v).getChildAt(i), bottom);
    }

    /** La barra y su marca, que se desliza de una pestana a otra. */
    private static final class Bar extends LinearLayout {
        final int look;
        private final float d;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int tone, on = -1;
        private float at;
        private ValueAnimator move;

        Bar(Context c, int look, int tone) {
            super(c);
            this.look = look;
            this.tone = tone;
            d = getResources().getDisplayMetrics().density;
            setWillNotDraw(false);
            if (!floats()) { setBackgroundColor(Estilo.c(0xFF151A1F)); return; }
            GradientDrawable g = new GradientDrawable();
            g.setColor(Estilo.c(0xFF20262D));
            g.setCornerRadius(dp(31));
            g.setStroke(Math.max(1, dp(1)), Estilo.c(0xFF2A313A));
            setBackground(g);
            setPadding(dp(5), dp(5), dp(5), dp(5));
            setElevation(dp(6));
            // Lo que pasa por detras no se pulsa por los bordes.
            setClickable(true);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        boolean floats() { return look == FLOAT || look == SMALL; }
        int dp(float v) { return Math.round(v * d); }

        void select(int n) {
            int before = Paso.left() ? last : on;
            float from = move != null && move.isRunning() ? at : before;
            if (move != null) move.cancel();
            move = null;
            on = last = n;
            paint();
            at = n;
            if (look == PLAIN || from < 0 || from == n || !Paso.moves(getContext())) { invalidate(); return; }
            at = from;
            ValueAnimator m = move = ValueAnimator.ofFloat(from, n).setDuration(Paso.LONG);
            m.setInterpolator(Paso.EASE);
            m.addUpdateListener(x -> { at = (float) x.getAnimatedValue(); invalidate(); });
            // Con la pantalla ya colocada, para que se vea desde el principio.
            getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() {
                    getViewTreeObserver().removeOnPreDrawListener(this);
                    if (move == m) m.start();
                    return true;
                }
            });
            invalidate();
        }

        void tint(int color) { if (color != tone) { tone = color; paint(); invalidate(); } }

        private boolean plain() { return tone == Estilo.APP[WHITE_ONE] || tone == RingView.COLORS[Engine.UNKNOWN]; }

        private void paint() {
            boolean light = (Color.red(tone) * 299 + Color.green(tone) * 587 + Color.blue(tone) * 114) / 1000 > 150;
            int mine = look == SMALL ? light ? 0xFF101418 : 0xFFFFFFFF : look == FLOAT && plain() ? 0xFFFFFFFF : tone;
            for (int i = 0; i < getChildCount(); i++) {
                LinearLayout c = (LinearLayout) getChildAt(i);
                TextView t = (TextView) c.getChildAt(1);
                int color = i == on ? mine : RingView.DIM;
                ((ImageView) c.getChildAt(0)).setColorFilter(color);
                t.setTextColor(color);
                if (look == FLOAT) t.setTypeface(Gauge.plain == null ? Typeface.DEFAULT : Gauge.plain, i == on ? Typeface.BOLD : Typeface.NORMAL);
                c.setSelected(i == on);
            }
        }

        private float middle(int i) { View c = getChildAt(i); return c.getLeft() + c.getWidth() / 2f; }

        @Override protected void onDraw(Canvas g) {
            super.onDraw(g);
            if (look == PLAIN || on < 0 || getChildCount() == 0) return;
            int a = Math.max(0, Math.min(3, (int) Math.floor(at))), b = Math.min(3, a + 1);
            float x = middle(a) + (middle(b) - middle(a)) * (at - a), y = getHeight() / 2f, w, h;
            if (look == MARK) {
                View c = getChildAt(on), i = ((ViewGroup) c).getChildAt(0);
                y = c.getTop() + i.getTop() + i.getHeight() / 2f;
                w = dp(56); h = dp(30);
            } else { w = Math.min(look == SMALL ? dp(50) : dp(78), getChildAt(0).getWidth()); h = getHeight() - getPaddingTop() - getPaddingBottom(); }
            paint.setColor(look == SMALL ? tone : look == FLOAT && plain() ? 0x1FFFFFFF : tone & 0xFFFFFF | 0x38000000);
            g.drawRoundRect(x - w / 2, y - h / 2, x + w / 2, y + h / 2, h / 2, h / 2, paint);
        }
    }

    private Nav() { }
}
