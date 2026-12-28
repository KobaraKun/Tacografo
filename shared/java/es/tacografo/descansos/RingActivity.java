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
        boolean small = getResources().getConfiguration().smallestScreenWidthDp < 300;
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setBackgroundColor(0xFF0F1317);
        int pad = dp(small ? 26 : 24);
        l.setPadding(pad, pad, pad, pad);
        if (!small) { phone(l); setContentView(l); return; }
        l.addView(line(getIntent().getStringExtra("t"), 15, 0xFFFFFFFF, true));
        l.addView(button("PARAR", RingView.ALERT, 0xFFFFFFFF, 52, 18, () -> Alerts.hush(this)));
        int every = Ring.Settings.every(this);
        if (every > 0) l.addView(button("Posponer " + every + " min", 0xFF262C34, 0xFFFFFFFF, 36, 13,
                () -> Alerts.snooze(this, getIntent().getStringExtra("t"), getIntent().getStringExtra("x"), getIntent().getIntExtra("n", 0))));
        setContentView(l);
    }

    private void snooze() {
        Alerts.snooze(this, getIntent().getStringExtra("t"), getIntent().getStringExtra("x"), getIntent().getIntExtra("n", 0));
        finish();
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
        l.addView(new SlideView(this, Ring.Settings.style(this), color, () -> { Alerts.hush(this); finish(); },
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
