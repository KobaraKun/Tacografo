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
    private final Runnable watch = new Runnable() {
        @Override public void run() { if (Ring.on) h.postDelayed(this, 400); else finish(); }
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
        l.addView(line(getIntent().getStringExtra("t"), small ? 15 : 30, 0xFFFFFFFF, true));
        if (!small) l.addView(line(getIntent().getStringExtra("x"), 18, RingView.DIM, false));
        l.addView(button("PARAR", RingView.ALERT, 0xFFFFFFFF, small ? 52 : 110, small ? 18 : 30, () -> Alerts.hush(this)));
        int every = Ring.Settings.every(this);
        if (every > 0) l.addView(button("Posponer " + every + " min", 0xFF262C34, 0xFFFFFFFF, small ? 36 : 72, small ? 13 : 20,
                () -> Alerts.snooze(this, getIntent().getStringExtra("t"), getIntent().getStringExtra("x"), getIntent().getIntExtra("n", 0))));
        setContentView(l);
    }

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
        p.setMargins(0, dp(height > 60 ? 20 : 6), 0, 0);
        t.setLayoutParams(p);
        t.setOnClickListener(v -> { r.run(); finish(); });
        return t;
    }

    @Override protected void onResume() { super.onResume(); h.post(watch); }
    @Override protected void onPause() { h.removeCallbacks(watch); super.onPause(); }
}
