package es.tacografo.descansos;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Pagina con las esferas propias: se descargan y se instalan desde aqui. */
final class Caras extends ScrollView {
    private static final String[][] ALL = {{"disco", "Disco"}, {"gigante", "Gigante"}, {"agujas", "Agujas"}, {"cuadro", "Cuadro"}, {"aros", "Aros"}, {"digital", "Digital"}, {"diario", "Diario"}};
    /** La version de cada una en esferas/build.gradle. */
    private static final int[] VERSION = {3, 3, 3, 4, 4, 3, 5};
    private static final int[] PICTURES = {R.drawable.cara_disco, R.drawable.cara_gigante, R.drawable.cara_agujas, R.drawable.cara_cuadro, R.drawable.cara_aros, R.drawable.cara_digital, R.drawable.cara_diario};
    private final TextView[] state = new TextView[ALL.length];
    private final float k;
    private boolean busy;

    Caras(Activity a, float k) {
        super(a);
        this.k = k;
        setVerticalScrollBarEnabled(false);
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(px(48), px(44), px(48), px(120));
        TextView t = text("Esferas", 30, 0xFFFFFFFF, true);
        t.setGravity(Gravity.CENTER);
        l.addView(t, new LinearLayout.LayoutParams(-1, px(56)));
        for (int i = 0; i < ALL.length; i++) l.addView(row(i));
        TextView h = text("Luego, mantén pulsada tu esfera para elegirla y personalizarla.", 22, RingView.DIM, false);
        h.setGravity(Gravity.CENTER);
        h.setPadding(px(20), px(16), px(20), 0);
        l.addView(h);
        addView(l);
    }

    private int px(float v) { return Math.round(v * k); }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(getContext());
        t.setText(s); t.setTextColor(color); t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * k);
        t.setTypeface(bold ? android.graphics.Typeface.DEFAULT_BOLD : android.graphics.Typeface.DEFAULT);
        return t;
    }

    private View row(int i) {
        LinearLayout r = new LinearLayout(getContext());
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(12), px(10), px(16), px(10));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF1E242B); g.setCornerRadius(50 * k);
        r.setBackground(g);
        ImageView p = new ImageView(getContext());
        p.setImageResource(PICTURES[i]);
        r.addView(p, new LinearLayout.LayoutParams(px(84), px(84)));
        LinearLayout c = new LinearLayout(getContext());
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(px(16), 0, 0, 0);
        c.addView(text(ALL[i][1], 28, 0xFFFFFFFF, true));
        c.addView(state[i] = text("", 22, RingView.DIM, false));
        r.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
        r.setOnClickListener(v -> install(i));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = px(10);
        r.setLayoutParams(lp);
        return r;
    }

    private static int installed(Context c, String name) {
        try { return c.getPackageManager().getPackageInfo("es.tacografo.esfera." + name, 0).versionCode; }
        catch (PackageManager.NameNotFoundException e) { return 0; }
    }

    void refresh() {
        if (busy) return;
        for (int i = 0; i < ALL.length; i++) {
            int v = installed(getContext(), ALL[i][0]);
            set(i, v == 0 ? "Instalar" : v < VERSION[i] ? "Actualizar" : "Instalada", v < VERSION[i] ? RingView.COLORS[Engine.AVAIL] : RingView.COLORS[Engine.REST]);
        }
    }
    private void set(int i, String s, int color) { if (!s.contentEquals(state[i].getText())) { state[i].setText(s); state[i].setTextColor(color); } }

    private void install(int i) {
        Context c = getContext().getApplicationContext();
        if (busy) return;
        if (installed(c, ALL[i][0]) >= VERSION[i]) { toast("Mantén pulsada tu esfera para elegirla"); return; }
        if (!c.getPackageManager().canRequestPackageInstalls()) {
            toast(Update.askPermission(getContext()) ? "Permite a Descansos instalar apps" : "Este reloj no tiene ese ajuste");
            return;
        }
        busy = true;
        setKeepScreenOn(true);
        set(i, "Descargando…", RingView.COLORS[Engine.WORK]);
        Handler h = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            String bad = "";
            try { Installer.install(c, "esfera-" + ALL[i][0] + ".apk", "es.tacografo.esfera." + ALL[i][0]); } catch (Exception e) { bad = Update.reason(e); }
            String why = bad;
            h.post(() -> { busy = false; refresh(); h.postDelayed(() -> setKeepScreenOn(false), 30_000); if (!why.isEmpty()) toast(why); });
        }).start();
    }

    private void toast(String s) { Toast.makeText(getContext(), s, Toast.LENGTH_LONG).show(); }
}
