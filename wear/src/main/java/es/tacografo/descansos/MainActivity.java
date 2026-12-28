package es.tacografo.descansos;

import android.Manifest;
import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.ZoneId;

/** Reloj: anillo a pantalla completa; al tocarlo salen las cuatro actividades. */
public class MainActivity extends Activity {
    private static final String[] SHORT = {"Conducir", "Trabajo", "Dispon.", "Descanso"};
    private final Handler h = new Handler(Looper.getMainLooper());
    private RingView ring;
    private LinearLayout menu;
    private final Runnable tick = new Runnable() {
        @Override public void run() { refresh(); h.postDelayed(this, 1000); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        ring = new RingView(this);
        ring.setOnClickListener(v -> menu.setVisibility(View.VISIBLE));
        root.addView(ring, new FrameLayout.LayoutParams(-1, -1));

        menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setBackgroundColor(0xFF000000);
        menu.setClickable(true);
        int pad = Math.round(getResources().getDisplayMetrics().widthPixels * 0.10f);
        menu.setPadding(pad, pad, pad, 0);
        int[] order = {Engine.DRIVE, Engine.REST, Engine.WORK, Engine.AVAIL};
        for (int row = 0; row < 2; row++) {
            LinearLayout line = new LinearLayout(this);
            for (int k = 0; k < 2; k++) line.addView(button(order[row * 2 + k]), cell(0, -1));
            menu.addView(line, new LinearLayout.LayoutParams(-1, 0, 1));
        }
        TextView ver = new TextView(this);
        ver.setText("v1." + Update.current(this)); ver.setTextSize(11); ver.setTextColor(RingView.DIM);
        ver.setGravity(Gravity.CENTER);
        menu.addView(ver, new LinearLayout.LayoutParams(-1, pad));
        menu.setVisibility(View.GONE);
        root.addView(menu, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    private LinearLayout.LayoutParams cell(int w, int height) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, height, 1);
        int m = Math.round(3 * getResources().getDisplayMetrics().density);
        p.setMargins(m, m, m, m);
        return p;
    }

    private View button(int type) {
        TextView t = new TextView(this);
        t.setText(SHORT[type]); t.setTextSize(15); t.setTextColor(0xFF101418); t.setGravity(Gravity.CENTER);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setSingleLine(true);
        GradientDrawable g = new GradientDrawable();
        g.setColor(RingView.COLORS[type]);
        g.setCornerRadius(22 * getResources().getDisplayMetrics().density);
        t.setBackground(g);
        t.setOnClickListener(v -> {
            Store.switchTo(this, type);
            v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            menu.setVisibility(View.GONE);
            refresh();
        });
        return t;
    }

    private void refresh() {
        long now = System.currentTimeMillis();
        ring.set(Engine.compute(Store.load(this), now, ZoneId.systemDefault()), now);
    }

    private boolean offered;

    private void autoUpdate() {
        Update.plan(this);
        Update.run(this, false, false, r -> {
            if (r != Update.AVAILABLE || offered || isFinishing() || isDestroyed()) return;
            offered = true;
            new android.app.AlertDialog.Builder(this).setMessage("Hay una versión nueva. ¿Actualizar?")
                    .setPositiveButton("Sí", (d, w) -> { toast("Descargando…"); Update.run(this, true, true, this::updated); })
                    .setNegativeButton("No", null).show();
        });
    }

    private void updated(int r) {
        if (isFinishing() || isDestroyed()) return;
        if (r == Update.NEEDS_PERMISSION) {
            offered = false; // al volver de los ajustes se ofrece otra vez
            if (Update.askPermission(this)) toast("Permite a Descansos instalar apps");
            else toast("Este reloj no tiene ese ajuste");
        } else if (r != Update.STARTED) toast("No se ha podido actualizar");
    }

    private void toast(String s) { android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_LONG).show(); }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { Alerts.schedule(this); }
    @Override protected void onResume() { super.onResume(); Sync.pull(this); autoUpdate(); Alerts.schedule(this); h.post(tick); }
    @Override protected void onPause() { h.removeCallbacks(tick); menu.setVisibility(View.GONE); super.onPause(); }
}
