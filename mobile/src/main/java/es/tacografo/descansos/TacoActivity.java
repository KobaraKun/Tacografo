package es.tacografo.descansos;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.time.ZoneId;

/** Prueba de conexion con el tacografo por Bluetooth. Solo lee y no toca las jornadas. */
@SuppressLint("MissingPermission")
public class TacoActivity extends Activity {
    private static final int WHITE = 0xFFFFFFFF, DIM = RingView.DIM, LINK = Estilo.LINK, GREEN = RingView.COLORS[Engine.REST],
            AMBER = RingView.COLORS[Engine.WORK], DARK = 0xFF101418;
    private static final int NAME = 14;

    private LinearLayout page;
    private TacoLink link;
    private int step = -1;
    private String found = "", problem = "", took = "";

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private LinearLayout.LayoutParams gap(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        return p;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(s); v.setTextSize(Estilo.s(size)); v.setTextColor(Estilo.c(color));
        if (bold) Estilo.bold(v);
        return v;
    }

    private GradientDrawable box(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Estilo.c(color)); g.setCornerRadius(dp(Estilo.r(radius)));
        return g;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16), dp(10), dp(16), dp(12));
        l.setBackground(box(0xFF171C22, 16));
        page.addView(l, gap(12));
        return l;
    }

    private void line(LinearLayout to, String sign, int color, String title, String sub) {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(0, dp(8), 0, dp(8));
        TextView s = text(sign, 16, color, true);
        s.setGravity(Gravity.CENTER);
        s.setBackground(box(color & 0xFFFFFF | 0x26000000, 16));
        l.addView(s, new LinearLayout.LayoutParams(dp(32), dp(32)));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(12), 0, 0, 0);
        t.addView(text(title, 16, WHITE, true));
        if (sub != null) t.addView(text(sub, 14, DIM, false));
        l.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        to.addView(l);
    }

    private void row(LinearLayout to, String a, String b, int color) {
        LinearLayout l = new LinearLayout(this);
        l.setPadding(0, dp(8), 0, 0);
        l.addView(text(a, 16, DIM, false), new LinearLayout.LayoutParams(0, -2, 1));
        l.addView(text(b, 16, color, true));
        to.addView(l);
    }

    private TextView button(String s, boolean strong, Runnable r) {
        TextView v = text(s, 17, strong ? DARK : WHITE, true);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(54));
        v.setBackground(box(strong ? LINK : 0xFF262C34, 14));
        v.setOnClickListener(x -> r.run());
        return v;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Estilo.load(this);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(14), dp(16), dp(32));
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(Estilo.c(0xFF0F1317));
        s.addView(page);
        setContentView(s);
    }

    @Override protected void onResume() { super.onResume(); show(); }
    @Override protected void onDestroy() { if (link != null) link.stop(); super.onDestroy(); }

    private boolean allowed() {
        return checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    /** El manual del tacografo avisa: con un nombre de mas de 14 letras, la conexion falla. */
    private String longName() {
        BluetoothAdapter a = Build.VERSION.SDK_INT >= 31 && allowed() ? TacoLink.adapter(this) : null;
        String n = a == null ? null : a.getName();
        return n != null && n.length() > NAME ? n : null;
    }

    private void show() {
        page.removeAllViews();
        TextView t = text("Probar el tacógrafo", 26, WHITE, true);
        t.setPadding(0, dp(6), 0, dp(4));
        page.addView(t);
        if (step < 0) before(); else if (step == TacoLink.DONE) result(); else if (step == TacoLink.FAILED) failed(); else working();
    }

    private void before() {
        page.addView(text("Solo lee. No cambia nada en el tacógrafo ni en tus jornadas.", 15, DIM, false));
        LinearLayout c = card();
        line(c, "1", DIM, "Camión parado y contacto puesto", "Con tu tarjeta metida en la ranura 1");
        line(c, "2", DIM, "Permite los datos ITS", "En el tacógrafo: menú del conductor, ajustes, datos ITS: sí");
        line(c, "3", DIM, "Pon el tacógrafo a esperar", "Menú del conductor, Bluetooth, y OK hasta que pida conectar");
        String n = longName();
        if (n != null) {
            LinearLayout w = card();
            line(w, "!", AMBER, "Acorta el nombre del móvil", "Se llama «" + n + "». El tacógrafo solo admite " + NAME + " letras: ponle, por ejemplo, «Móvil». Luego vuelve aquí.");
            w.addView(button("Cambiar el nombre", false, () -> open(Settings.ACTION_BLUETOOTH_SETTINGS)), gap(6));
        }
        page.addView(button("Buscar tacógrafo", n == null, this::start), gap(16));
    }

    private void open(String action) { try { startActivity(new Intent(action)); } catch (RuntimeException e) { toast("Ábrelo en los ajustes de Android"); } }

    private void start() {
        if (Build.VERSION.SDK_INT < 31 || !getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) { toast("Hace falta Android 12 o posterior y Bluetooth"); return; }
        long now = System.currentTimeMillis();
        Engine.Status s = Engine.compute(Store.real(this), now, ZoneId.systemDefault());
        if (!s.empty && s.act == Engine.DRIVE) { toast("Hazlo con el camión parado. Ahora tienes marcada Conducción."); return; }
        if (!allowed()) { requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT}, 1); return; }
        BluetoothAdapter a = TacoLink.adapter(this);
        if (a == null) { toast("Este móvil no tiene Bluetooth"); return; }
        if (!a.isEnabled()) { startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), 2); return; }
        if (link != null) link.stop();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        found = problem = took = "";
        step = TacoLink.SEARCH;
        link = new TacoLink(this, (k, d) -> {
            if (k == TacoLink.FOUND) found = d == null ? "" : d;
            if (k == TacoLink.FAILED) problem = d;
            if (k == TacoLink.DONE) took = String.format(new java.util.Locale("es"), "%.1f", Long.parseLong(d) / 1000f);
            step = k;
            if (k >= TacoLink.DONE) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            if (!isFinishing() && !isDestroyed()) show();
        });
        show();
        link.start();
    }

    @Override public void onRequestPermissionsResult(int q, String[] p, int[] r) {
        if (allowed()) { if (longName() != null) show(); else start(); }
        else toast("Sin ese permiso no se puede buscar el tacógrafo");
    }

    @Override protected void onActivityResult(int q, int r, Intent i) { super.onActivityResult(q, r, i); if (q == 2 && r == RESULT_OK) start(); }

    private void done(LinearLayout c, int upTo) {
        line(c, "✓", GREEN, "Bluetooth encendido", null);
        if (upTo > TacoLink.SEARCH) line(c, "✓", GREEN, "Tacógrafo encontrado", found.isEmpty() ? null : found);
        if (upTo > TacoLink.PAIR) line(c, "✓", GREEN, link.known() ? "Ya estaba vinculado" : "Vinculado", null);
    }

    private void working() {
        LinearLayout c = card();
        done(c, step);
        if (step == TacoLink.SEARCH) line(c, "…", AMBER, "Buscando el tacógrafo", "Hasta 30 segundos");
        else if (step == TacoLink.FOUND) line(c, "…", AMBER, "Conectando", null);
        else if (step == TacoLink.PAIR) line(c, "…", AMBER, "Vinculando", "Android te enseña un número de seis cifras. Si es el mismo que sale en el tacógrafo, acepta en el móvil y en el tacógrafo.");
        else line(c, "…", AMBER, step == TacoLink.OPEN ? "Abriendo la conversación" : "Leyendo tus tiempos", null);
        page.addView(button("Cancelar", false, () -> { link.stop(); step = -1; getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); show(); }), gap(16));
    }

    private static String hm(int m) { return m < 0 ? "no lo da" : Engine.hm(m * Engine.MIN, false); }

    private void result() {
        Taco.Session s = link.session;
        LinearLayout c = card();
        line(c, "✓", GREEN, "Conectado", "La lectura ha tardado " + took + " s" + (link.known() ? ", sin volver a vincular" : ""));
        LinearLayout t = card();
        t.addView(text("Lo que dice el tacógrafo", 17, WHITE, true));
        int a = s.state();
        row(t, "Actividad", a < 0 ? "no la da" : Engine.NAMES[a], a < 0 ? DIM : RingView.COLORS[a]);
        row(t, "Conducción seguida", hm(s.minutes(Taco.CONT)), WHITE);
        row(t, "Pausa acumulada", hm(s.minutes(Taco.BREAK)), WHITE);
        row(t, "Conducción de hoy", hm(s.minutes(Taco.DAY)), RingView.COLORS[Engine.DRIVE]);
        row(t, "Conducción de la semana", hm(s.minutes(Taco.WEEK)), WHITE);
        row(t, "Conducción en 2 semanas", hm(s.minutes(Taco.TWO)), WHITE);
        Engine.Status e = Engine.compute(Store.real(this), System.currentTimeMillis(), ZoneId.systemDefault());
        LinearLayout p = card();
        p.addView(text("Lo que dice la app", 17, WHITE, true));
        String verdict;
        int color = AMBER, day = s.minutes(Taco.DAY);
        if (e.empty) verdict = "La app aún no tiene actividades para comparar.";
        else {
            row(p, "Conducción seguida", Engine.hm(e.cont, false), WHITE);
            row(p, "Conducción de hoy", Engine.hm(e.dayDrive, false), RingView.COLORS[Engine.DRIVE]);
            row(p, "Conducción en 2 semanas", Engine.hm(e.fortDrive, false), WHITE);
            long d = Math.abs(day - e.dayDrive / Engine.MIN);
            if (day < 0) verdict = "El tacógrafo no ha dado la conducción de hoy.";
            else if (d <= 5) { verdict = d == 0 ? "La de hoy coincide" : "La de hoy coincide (" + d + " min de diferencia)"; color = GREEN; }
            else verdict = "La de hoy no coincide: " + d + " min de diferencia";
        }
        TextView v = text(verdict, 15, color, true);
        v.setPadding(dp(12), dp(9), dp(12), dp(9));
        v.setBackground(box(color & 0xFFFFFF | 0x24000000, 12));
        p.addView(v, gap(12));
        TextView more = text(link.known() ? "Ha entrado sin volver a vincular: así se podría usar a diario." : "Prueba otra vez dentro de un minuto: si entra sin pedir el número, se podría usar a diario.", 15, DIM, false);
        page.addView(more, gap(14));
        buttons("Otra vez");
    }

    private void failed() {
        LinearLayout c = card();
        line(c, "✗", RingView.ALERT, "No ha funcionado", problem);
        LinearLayout q = card();
        q.addView(text("Qué puedes mirar", 17, WHITE, true));
        TextView t = text("• Que el tacógrafo esté esperando la conexión y los datos ITS estén en sí.\n• Que hayas aceptado el número en los dos.\n• Si ya lo habías vinculado, olvídalo en los ajustes de Bluetooth del móvil y prueba otra vez.\n\nSi sigue igual, copia el resultado y mándamelo.", 15, DIM, false);
        q.addView(t, gap(6));
        buttons("Probar otra vez");
    }

    private void buttons(String again) {
        LinearLayout l = new LinearLayout(this);
        l.addView(button(again, false, this::again), new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1.3f);
        p.setMarginStart(dp(10));
        l.addView(button("Copiar resultado", true, this::copy), p);
        page.addView(l, gap(16));
    }

    private void again() { step = -1; show(); }

    private void copy() {
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Prueba del tacógrafo", link.log()));
        toast("Copiado. Pégalo en el chat.");
    }
}
