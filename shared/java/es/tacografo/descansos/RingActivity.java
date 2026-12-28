package es.tacografo.descansos;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Pantalla de la alarma, tambien con el movil bloqueado. */
public class RingActivity extends Activity {
    private final Handler h = new Handler(Looper.getMainLooper());
    private TextView clock;
    private int waits; // recien abierta, la alarma puede tardar un momento en empezar
    private final Runnable watch = new Runnable() {
        @Override public void run() {
            if (Ring.on) waits = 100;
            if (!Ring.on && ++waits > 6) { finish(); return; }
            String t = Engine.clock(System.currentTimeMillis());
            if (clock != null && !t.contentEquals(clock.getText())) clock.setText(t);
            h.postDelayed(this, 400);
        }
    };

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override @SuppressWarnings("deprecation") protected void onCreate(Bundle b) {
        super.onCreate(b);
        Alerts.note(this, "pantalla", 1);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Ring.watch(this)) { watch(); return; }
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setBackgroundColor(0xFF0F1317);
        phone(l);
        setContentView(l);
    }

    private void snooze() {
        String t = getIntent().getStringExtra("t"), x = getIntent().getStringExtra("x");
        int n = getIntent().getIntExtra("n", 0);
        Alerts.snooze(this, t, x, n);
        Sync.snooze(this, t, x, n, () -> { });
        finish();
    }

    /** Reloj: aro del color de la actividad, hora, simbolo, titulo y el mismo boton blanco. Medidas sobre 454 de ancho. */
    private void watch() {
        Engine.Status s = Engine.compute(Store.load(this), Store.now(this), java.time.ZoneId.systemDefault());
        int color = RingView.COLORS[s.empty ? Engine.AVAIL : s.act];
        float k = getResources().getDisplayMetrics().widthPixels / 454f;
        android.widget.FrameLayout f = new android.widget.FrameLayout(this);
        f.addView(new android.view.View(this) {
            final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(android.graphics.Canvas g) {
                float c = getWidth() / 2f, y = getHeight() / 2f;
                g.drawColor(0xFF000000);
                p.setStyle(android.graphics.Paint.Style.FILL);
                p.setShader(new android.graphics.RadialGradient(c, y, c * 0.95f, color & 0xFFFFFF | 0x38000000, color & 0xFFFFFF, android.graphics.Shader.TileMode.CLAMP));
                g.drawCircle(c, y, c, p);
                p.setShader(null);
                p.setStyle(android.graphics.Paint.Style.STROKE); p.setStrokeWidth(10 * k); p.setColor(color);
                g.drawCircle(c, y, c - 11 * k, p);
            }
        }, new android.widget.FrameLayout.LayoutParams(-1, -1));
        clock = at(f, Engine.clock(System.currentTimeMillis()), 34, 60, 300, RingView.DIM, false, k);
        android.widget.ImageView icon = new android.widget.ImageView(this);
        icon.setImageResource(s.empty ? R.drawable.ic_reloj : Alerts.ICONS[s.act]);
        icon.setColorFilter(color);
        put(f, icon, 46, 46, 107, k);
        at(f, getIntent().getStringExtra("t"), 36, 160, 370, 0xFFFFFFFF, true, k);
        TextView hint = at(f, "Desliza para parar", 23, 346, 300, 0xFFFFFFFF, true, k);
        int every = Ring.Settings.every(this);
        if (every > 0) {
            TextView b = at(f, "Posponer " + every + " min", 22, 393, 214, 0xFFFFFFFF, true, k);
            GradientDrawable g = new GradientDrawable();
            g.setColor(0xFF262C34); g.setCornerRadius(30 * k);
            b.setBackground(g);
            b.setOnClickListener(v -> snooze());
        }
        SlideView v = new SlideView(this, color, () -> { Alerts.stop(this); finish(); },
                full -> hint.setText(full ? "Suelta para parar" : "Desliza para parar"), true);
        put(f, v, 454, 400, 252, k);
        setContentView(f);
    }

    /** Coloca una vista centrada a lo ancho y con su centro a la altura y. */
    private void put(android.widget.FrameLayout f, android.view.View v, float w, float h, float y, float k) {
        android.widget.FrameLayout.LayoutParams p = new android.widget.FrameLayout.LayoutParams(Math.round(w * k), Math.round(h * k), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        p.topMargin = Math.round((y - h / 2) * k);
        f.addView(v, p);
    }

    private TextView at(android.widget.FrameLayout f, String s, float size, float y, float w, int color, boolean bold, float k) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextColor(color); t.setGravity(Gravity.CENTER); t.setMaxLines(1); t.setIncludeFontPadding(false);
        t.setAutoSizeTextTypeUniformWithConfiguration(Math.round(size * k * 0.55f), Math.round(size * k), 1, TypedValue.COMPLEX_UNIT_PX);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        put(f, t, w, size * 1.9f, y, k);
        return t;
    }

    /** Movil: hora grande, anillo con el simbolo de la actividad y boton de deslizar. */
    private void phone(LinearLayout l) {
        Engine.Status s = Engine.compute(Store.load(this), Store.now(this), java.time.ZoneId.systemDefault());
        int color = RingView.COLORS[s.empty ? Engine.AVAIL : s.act], tall = getResources().getConfiguration().screenHeightDp;
        l.setClipChildren(false);
        l.setClipToPadding(false);
        l.setPadding(dp(24), dp(28), dp(24), dp(28));
        clock = line(Engine.clock(System.currentTimeMillis()), tall < 700 ? 60 : 84, 0xFFFFFFFF, false);
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        clock.setIncludeFontPadding(false);
        l.addView(clock);
        l.addView(line(java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM",
                new java.util.Locale("es"))), 17, RingView.DIM, false));
        space(l);
        int size = dp(tall < 700 ? 110 : 164);
        android.widget.ImageView icon = new android.widget.ImageView(this);
        icon.setImageResource(s.empty ? R.drawable.ic_reloj : Alerts.ICONS[s.act]);
        icon.setColorFilter(color);
        icon.setPadding(size * 28 / 100, size * 28 / 100, size * 28 / 100, size * 28 / 100);
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setStroke(dp(9), color);
        icon.setBackground(ring);
        l.addView(icon, new LinearLayout.LayoutParams(size, size));
        TextView t = line(getIntent().getStringExtra("t"), 29, 0xFFFFFFFF, true);
        t.setPadding(0, dp(16), 0, dp(6));
        l.addView(t);
        l.addView(line(getIntent().getStringExtra("x"), 18, RingView.DIM, false));
        space(l);
        TextView hint = line("Desliza para parar", 16, 0xFFDDE1E6, true);
        l.addView(new SlideView(this, color, () -> { Alerts.stop(this); finish(); },
                full -> hint.setText(full ? "Suelta para parar" : "Desliza para parar")), new LinearLayout.LayoutParams(-1, dp(212)));
        hint.setPadding(0, dp(8), 0, dp(4));
        l.addView(hint);
        int every = Ring.Settings.every(this);
        if (every > 0) l.addView(button("Posponer " + every + " min", 0xFF1E242B, 0xFFFFFFFF, 60, 18, this::snooze));
    }

    private void space(LinearLayout l) { l.addView(new android.view.View(this), new LinearLayout.LayoutParams(1, 0, 1)); }

    private TextView line(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size); t.setTextColor(color); t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, 0, 0, dp(8));
        return t;
    }

    private TextView button(String s, int bg, int fg, int height, float size, Runnable r) {
        TextView t = line(s, size, fg, true);
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg); g.setCornerRadius(dp(24));
        t.setBackground(g); t.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(height));
        p.setMargins(0, dp(6), 0, 0);
        t.setLayoutParams(p);
        t.setOnClickListener(v -> { r.run(); finish(); });
        return t;
    }

    @Override protected void onResume() { super.onResume(); h.post(watch); }
    @Override protected void onPause() { h.removeCallbacks(watch); super.onPause(); }
}
