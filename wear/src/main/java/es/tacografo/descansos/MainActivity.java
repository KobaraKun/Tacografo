package es.tacografo.descansos;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.ZoneId;

/** Reloj: paginas que se pasan deslizando o con el bisel; al tocar la primera salen las cuatro actividades. */
public class MainActivity extends Activity {
    private static final String[] SHORT = {"Conducir", "Trabajo", "Dispon.", "Descanso"};
    private static final int[] ORDER = {Engine.DRIVE, Engine.REST, Engine.WORK, Engine.AVAIL};
    private final Handler h = new Handler(Looper.getMainLooper());
    private final PageView[] pages = new PageView[PageView.PAGES];
    private final LinearLayout[] buttons = new LinearLayout[4];
    private Pager pager;
    private Caras faces;
    private Engine.Plan plan;
    private long work; // lo trabajado hoy, para los dias de furgon
    private String plate = "";
    private String planned = ""; // el plan solo cambia con el minuto o los datos
    private FrameLayout menu;
    private TextView truck;
    private float unit;
    private boolean all; // hoy lleva camion aunque el cuadrante diga furgon: los cuatro botones, hasta cerrar el menu
    private long turned;
    private final Runnable tick = new Runnable() {
        @Override public void run() { refresh(); h.postDelayed(this, 1000); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        int width = getResources().getDisplayMetrics().widthPixels;
        float k = width / 454f;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        pager = new Pager(this, width);
        for (int i = 0; i < pages.length; i++) pager.add(pages[i] = new PageView(this, i));
        pager.add(faces = new Caras(this, k));
        pages[0].setOnClickListener(v -> { all = false; refresh(); menu.setVisibility(View.VISIBLE); });
        root.addView(pager, new FrameLayout.LayoutParams(-1, -1));

        menu = new FrameLayout(this);
        menu.setBackgroundColor(0xFF000000);
        menu.setClickable(true);
        for (int i = 0; i < 4; i++) {
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Math.round(165 * k), Math.round(165 * k));
            p.leftMargin = Math.round((i % 2 == 0 ? 58 : 231) * k);
            p.topMargin = Math.round((i < 2 ? 58 : 231) * k);
            menu.addView(button(ORDER[i], k), p);
        }
        unit = k;
        truck = new TextView(this);
        truck.setText("Voy con camión"); truck.setTextSize(TypedValue.COMPLEX_UNIT_PX, 25 * k); truck.setTextColor(RingView.COLORS[Engine.AVAIL]);
        truck.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        truck.setGravity(Gravity.CENTER);
        truck.setOnClickListener(v -> { all = true; refresh(); });
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(Math.round(250 * k), Math.round(60 * k), Gravity.CENTER_HORIZONTAL);
        tp.topMargin = Math.round(326 * k);
        menu.addView(truck, tp);
        TextView ver = new TextView(this);
        ver.setText("v1." + Update.current(this)); ver.setTextSize(TypedValue.COMPLEX_UNIT_PX, 20 * k); ver.setTextColor(RingView.DIM);
        ver.setGravity(Gravity.CENTER);
        menu.addView(ver, new FrameLayout.LayoutParams(-1, Math.round(44 * k), Gravity.BOTTOM));
        menu.setVisibility(View.GONE);
        root.addView(menu, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    private View button(int type, float k) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        ImageView i = new ImageView(this);
        i.setImageResource(Alerts.ICONS[type]);
        l.addView(i, new LinearLayout.LayoutParams(Math.round(58 * k), Math.round(58 * k)));
        TextView t = new TextView(this);
        t.setText(SHORT[type]); t.setTextSize(TypedValue.COMPLEX_UNIT_PX, 27 * k); t.setGravity(Gravity.CENTER);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setSingleLine(true);
        l.addView(t);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(46 * k);
        l.setBackground(g);
        l.setOnClickListener(v -> {
            Store.switchTo(this, type);
            v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            menu.setVisibility(View.GONE);
            refresh();
        });
        return buttons[type] = l;
    }

    private void refresh() {
        long now = System.currentTimeMillis();
        Engine.Status s = Store.status(this, Store.load(this), now, false);
        String key = now / Engine.MIN + Store.stamp(this);
        s.van = Store.van(this, s, now, false) == 1;
        if (!key.equals(planned)) {
            planned = key;
            java.util.List<Engine.Ev> l = Store.load(this);
            plan = Store.plan(this, l, s, now, false);
            plate = Store.plate(this, s, now);
            work = 0;
            if (s.van && s.dayStart >= 0) for (Engine.Block b : Engine.blocks(l, s, now)) if (b.gap == null) { if (b.open) work = b.total[Engine.WORK]; break; }
        }
        android.content.SharedPreferences q = Store.prefs(this);
        int look = q.getInt("estiloReloj", 0);
        for (PageView p : pages) p.look(look, q.getInt("estiloCamion", 0), q.getInt("estiloFurgon", 0));
        for (PageView p : pages) p.set(s, plan, now, plate, work);
        // Dias de furgon: solo trabajo y descanso, salvo que diga que va con camion.
        boolean less = s.van && !all;
        for (int type : ORDER) {
            buttons[type].setVisibility(less && (type == Engine.DRIVE || type == Engine.AVAIL) ? View.GONE : View.VISIBLE);
            FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) buttons[type].getLayoutParams();
            boolean left = type == Engine.WORK || type == Engine.DRIVE;
            int top = Math.round((less ? 145 : type == Engine.WORK || type == Engine.AVAIL ? 231 : 58) * unit);
            if (p.topMargin != top) { p.topMargin = top; p.leftMargin = Math.round((left ? 58 : 231) * unit); buttons[type].setLayoutParams(p); }
        }
        ((TextView) buttons[Engine.WORK].getChildAt(1)).setText(less ? "Furgón" : SHORT[Engine.WORK]);
        truck.setVisibility(less ? View.VISIBLE : View.GONE);
        faces.refresh();
        for (int i = 0; i < 4; i++) {
            boolean on = !s.empty && s.act == i;
            ((GradientDrawable) buttons[i].getBackground()).setColor(on ? RingView.COLORS[i] : look == PageView.PLAIN ? 0xFF1E242B : RingView.COLORS[i] & 0xFFFFFF | 0x33000000);
            ((ImageView) buttons[i].getChildAt(0)).setColorFilter(on ? 0xFF101418 : RingView.COLORS[i]);
            ((TextView) buttons[i].getChildAt(1)).setTextColor(on ? 0xFF101418 : 0xFFFFFFFF);
        }
    }

    /** Bisel o corona: un giro, una pagina. */
    @Override public boolean onGenericMotionEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_SCROLL || !e.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)) return super.onGenericMotionEvent(e);
        float v = -e.getAxisValue(MotionEvent.AXIS_SCROLL);
        if (v != 0 && e.getEventTime() - turned > 350 && menu.getVisibility() != View.VISIBLE) {
            turned = e.getEventTime();
            pager.step(v > 0 ? 1 : -1);
        }
        return true;
    }

    private boolean offered;

    private void autoUpdate() {
        Update.plan(this);
        Update.run(this, false, false, r -> {
            if (r != Update.AVAILABLE || offered || isFinishing() || isDestroyed()) return;
            offered = true;
            new android.app.AlertDialog.Builder(this).setMessage("Hay una versión nueva. ¿Actualizar?")
                    .setPositiveButton("Sí", (d, w) -> download())
                    .setNegativeButton("No", null).show();
        });
    }

    private android.app.AlertDialog loading;

    /** Con la pantalla encendida: si se apaga, el reloj frena la descarga y no deja salir la pregunta de Android. */
    private void download() {
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Update.progress = 0;
        loading = new android.app.AlertDialog.Builder(this).setMessage("Descargando…").setCancelable(false).show();
        h.post(percent);
        Update.run(this, true, true, this::updated);
    }

    private final Runnable percent = new Runnable() {
        @Override public void run() {
            if (loading == null) return;
            loading.setMessage(Update.progress >= 100 ? "Preparando la instalación…" : "Descargando… " + Update.progress + " %");
            h.postDelayed(this, 500);
        }
    };

    private void updated(int r) {
        if (loading != null && !isDestroyed()) loading.dismiss();
        loading = null;
        h.postDelayed(() -> getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON), 60_000);
        if (isFinishing() || isDestroyed()) return;
        if (r == Update.NEEDS_PERMISSION) {
            offered = false; // al volver de los ajustes se ofrece otra vez
            if (Update.askPermission(this)) toast("Permite a Descansos instalar apps");
            else toast("Este reloj no tiene ese ajuste");
        } else if (r == Update.FAILED) {
            new android.app.AlertDialog.Builder(this).setMessage("No se ha podido actualizar. " + Update.why)
                    .setPositiveButton("Otra vez", (d, w) -> download()).setNegativeButton("Cerrar", null).show();
        }
        else if (r != Update.STARTED) toast("No se ha podido actualizar");
    }

    private void toast(String s) { android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_LONG).show(); }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { Alerts.schedule(this); }
    @Override protected void onResume() { super.onResume(); Sync.pull(this); autoUpdate(); Alerts.schedule(this); h.post(tick); }
    @Override protected void onPause() { h.removeCallbacks(tick); menu.setVisibility(View.GONE); pager.go(0, false); super.onPause(); }
}
