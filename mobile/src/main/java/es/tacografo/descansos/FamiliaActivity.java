package es.tacografo.descansos;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Solo para ver los turnos de otra persona, con el archivo que ella manda. Ese movil no lleva tacografo, avisos ni preguntas. */
public class FamiliaActivity extends Activity {
    private static final Locale ES = CuadranteActivity.ES;
    private static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES), NAME = DateTimeFormatter.ofPattern("EEEE", ES),
            WHOLE = DateTimeFormatter.ofPattern("MMMM yyyy", ES), SENT = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM, HH:mm", ES), DOW = DateTimeFormatter.ofPattern("EEE", ES);
    private static final int WHITE = 0xFFFFFFFF, DIM = RingView.DIM, LINK = Estilo.LINK, CARD = 0xFF171C22;

    private LinearLayout page;
    private Turnos t;
    private String who = "";
    private LocalDate month = LocalDate.now().withDayOfMonth(1);
    /** En el movil de quien los manda: se enseña, pero no se guarda. */
    private Familia look;

    static boolean on(Context c) { return Store.prefs(c).getBoolean("familia", false); }

    /** Este movil pasa a ser solo para ver. */
    static void turnOn(Context c) { Store.prefs(c).edit().putBoolean("familia", true).commit(); }

    /** Si este movil es solo para ver, abre esto en vez de la app. */
    static boolean instead(Activity a) {
        if (!on(a)) return false;
        a.startActivity(new Intent(a, FamiliaActivity.class));
        a.finish();
        return true;
    }

    // ---- Quien los manda

    static final String APP = "https://github.com/KobaraKun/Tacografo/releases/latest/download/descansos-movil.apk";

    /** El archivo, a WhatsApp o a donde se quiera. */
    static void send(Activity a, Turnos t, String name) throws IOException {
        String s = Familia.write(t, LocalDate.now(), name, LocalDateTime.now());
        File dir = new File(a.getCacheDir(), "hoja"), f = new File(dir, "Turnos" + (name.isEmpty() ? "" : " de " + name.replaceAll("[^\\p{L}\\p{N} ]", "")) + ".txt");
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(s.getBytes(StandardCharsets.UTF_8)); }
        Uri u = FileProvider.getUriForFile(a, a.getPackageName() + ".archivos", f);
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(android.content.ClipData.newRawUri("Turnos", u));
        a.startActivity(Intent.createChooser(i, "Enviar los turnos").putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, new android.content.ComponentName[]{new android.content.ComponentName(a, CuadranteActivity.class)}));
        Store.prefs(a).edit().putString("familiaEnviado", s).commit();
    }

    static void sendApp(Activity a) {
        a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,
                "Instala Descansos para ver mis turnos:\n" + APP + "\n\nLuego toca el archivo de turnos que te mando y elige Descansos."), "Mandar el enlace de la app")
                .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, new android.content.ComponentName[]{new android.content.ComponentName(a, CuadranteActivity.class)}));
    }

    // ---- Quien los recibe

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
        show();
        if (b == null) take(getIntent());
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); take(i); }
    @Override protected void onResume() {
        super.onResume();
        show();
        if (!on(this) || checked) return;
        // Se mira al abrirla y solo aqui: ese movil no recibe avisos.
        checked = true;
        getSystemService(android.app.job.JobScheduler.class).cancel(7);
        Update.run(this, false, false, r -> { if (r == Update.AVAILABLE) updated(r, false); });
    }

    private boolean checked;

    /** Abierto desde WhatsApp con «Abrir con», o pasado por la pantalla de turnos si llega con Compartir. */
    private void take(Intent i) {
        String s = i.getStringExtra("turnos");
        if (s != null) { got(Familia.read(s)); return; }
        Uri u = i.getData();
        if (!Intent.ACTION_VIEW.equals(i.getAction()) || u == null || !"content".equals(u.getScheme())) return;
        new Thread(() -> {
            String x = text(this, u);
            Familia f = x == null ? null : Familia.read(x);
            runOnUiThread(() -> {
                if (isFinishing()) return;
                if (f != null) got(f);
                else if (x != null && x.replace("\uFEFF", "").startsWith(Copia.HEAD) && !on(this)) { Copias.pending = x; startActivity(new Intent(this, MainActivity.class)); finish(); }
                else other(u);
            });
        }).start();
    }

    /** Un texto que no es nuestro: que lo abra otra app. */
    private void other(Uri u) {
        try {
            startActivity(Intent.createChooser(new Intent(Intent.ACTION_VIEW).setDataAndType(u, "text/plain").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "No es de Descansos. Abrir con")
                    .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, new android.content.ComponentName[]{new android.content.ComponentName(this, FamiliaActivity.class)}));
        } catch (RuntimeException e) { toast("Ese archivo no es de Descansos"); }
        if (!on(this)) finish();
    }

    /** Lo que pone un archivo; null si no se puede leer. */
    static String text(Context c, Uri u) {
        try (InputStream in = c.getContentResolver().openInputStream(u)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] x = new byte[8192];
            for (int n; b.size() < 1 << 20 && (n = in.read(x)) > 0; ) b.write(x, 0, n);
            return b.toString("UTF-8");
        } catch (Exception e) { return null; }
    }

    private boolean own() { return !on(this) && (!Store.real(this).isEmpty() || !Agenda.load(this).days.isEmpty()); }

    private void got(Familia f) {
        if (f == null) { toast("Ese archivo no es de turnos de Descansos"); if (!on(this)) finish(); return; }
        if (f.newer) { new Ventana(this).setTitle("Hay que actualizar").setMessage("Ese archivo es de una versión más nueva de Descansos. Actualiza la app y vuelve a abrirlo.")
                .setPositiveButton("Actualizar", (d, w) -> update()).setNegativeButton("Ahora no", null).show(); return; }
        month = LocalDate.now().withDayOfMonth(1);
        if (own()) { look = f; show(); return; }
        Turnos r = f.over(on(this) ? Agenda.load(this) : new Turnos());
        // Sin pasar por Agenda.save, que ademas prepara avisos y el reloj.
        Store.prefs(this).edit().putBoolean("familia", true).putString("turnos", r.days()).putString("servicios", r.services())
                .putString("familiaDe", f.name).putString("familiaCuando", f.when == null ? "" : f.when.toString()).commit();
        Widget.update(this);
        show();
        toast("Turnos al día");
    }

    private void show() {
        SharedPreferences p = Store.prefs(this);
        if (look != null) { t = look.t; who = look.name; } else { t = on(this) ? Agenda.load(this) : new Turnos(); who = p.getString("familiaDe", ""); }
        page.removeAllViews();
        TextView h = text(who.isEmpty() ? "Turnos" : "Turnos de " + who, 26, WHITE, true);
        h.setPadding(0, dp(6), 0, dp(4));
        page.addView(h);
        if (look != null) page.addView(text("Así lo verá quien lo reciba. En tu móvil no cambia nada.", 15, RingView.COLORS[Engine.WORK], true), gap(2));
        if (t.days.isEmpty()) {
            page.addView(text("Aún no tienes ninguno.\n\nPide que te los manden desde Descansos por WhatsApp. Toca el archivo y elige Descansos para abrirlo.", 16, DIM, false), gap(8));
            foot();
            return;
        }
        LocalDate today = LocalDate.now();
        page.addView(day("Hoy, ", today), gap(8));
        page.addView(day("Mañana, ", today.plusDays(1)), gap(8));
        LocalDate next = month.plusMonths(1);
        grid(month, true);
        // Lo que ya se sabe del mes siguiente sale debajo, sin tener que buscarlo.
        if (t.days.ceilingKey(next) != null && t.days.ceilingKey(next).isBefore(next.plusMonths(1))) grid(next, false);
        page.addView(text("Toca un día para verlo entero.", 14, DIM, false), gap(12));
        String when = look != null ? look.when == null ? "" : look.when.toString() : p.getString("familiaCuando", "");
        try { if (!when.isEmpty()) page.addView(text("Enviado el " + SENT.format(LocalDateTime.parse(when)) + ".", 14, DIM, false), gap(2)); } catch (RuntimeException ignored) { }
        foot();
    }

    private void foot() {
        if (look != null) { page.addView(link("Volver", this::finish), gap(8)); return; }
        android.appwidget.AppWidgetManager wm = android.appwidget.AppWidgetManager.getInstance(this);
        android.content.ComponentName wc = new android.content.ComponentName(this, Widget.class);
        if (!t.days.isEmpty() && wm != null && wm.isRequestPinAppWidgetSupported() && wm.getAppWidgetIds(wc).length == 0)
            page.addView(link("Poner el widget en la pantalla de inicio", () -> wm.requestPinAppWidget(wc, null, null)), gap(8));
        page.addView(link("Buscar actualización", () -> { toast("Buscando…"); Update.run(this, false, true, r -> updated(r, false)); }));
        page.addView(link("Usar Descansos para mis jornadas", () -> new Ventana(this).setTitle("¿Usar Descansos para tus jornadas?")
                .setMessage("Se abre la app completa, con el tacógrafo y los avisos. Los turnos" + (who.isEmpty() ? " que ves aquí" : " de " + who) + " se quitan de este móvil.")
                .setPositiveButton("Cambiar", (d, w) -> {
                    Store.prefs(this).edit().remove("familia").remove("familiaDe").remove("familiaCuando").remove("turnos").remove("servicios").commit();
                    Widget.update(this);
                    startActivity(new Intent(this, MainActivity.class));
                    finish();
                }).setNegativeButton("Cancelar", null).show()));
    }

    private String hour(Turnos.Shift s) { int m = s == null ? -1 : t.minute(s); return m < 0 ? "" : CuadranteActivity.hm(m); }

    private View day(String name, LocalDate d) {
        Turnos.Shift s = t.days.get(d);
        LinearLayout r = new LinearLayout(this), q = new LinearLayout(this), k = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), dp(12), dp(16), dp(12));
        r.setBackground(box(CARD, 16));
        q.setOrientation(LinearLayout.VERTICAL); k.setOrientation(LinearLayout.VERTICAL);
        q.addView(text(name + NAME.format(d), 15, DIM, false));
        q.addView(text(s == null ? "Sin datos" : s.title(), 20, s == null ? DIM : s.free ? Marca.ink(s.mark()) : WHITE, true));
        r.addView(q, lp(0, -2, 1));
        k.setGravity(Gravity.END);
        if (s != null && !t.eve(s).isEmpty()) { TextView e = text(t.eve(s), 14, DIM, false); e.setGravity(Gravity.END); k.addView(e); }
        TextView h = text(hour(s), 24, WHITE, true);
        h.setGravity(Gravity.END);
        k.addView(h);
        r.addView(k);
        r.setOnClickListener(v -> open(d));
        return r;
    }

    private void open(LocalDate d) {
        Turnos.Shift s = t.days.get(d);
        String x = LONG.format(d), e = s == null ? "" : t.eve(s);
        new Ventana(this).setTitle(x.substring(0, 1).toUpperCase(ES) + x.substring(1)).setMessage(s == null ? "Sin datos" : s.title()
                + (s.free ? "" : hour(s).isEmpty() ? "\nSin hora" : e.isEmpty() ? "\nEmpieza a las " + hour(s) : "\nEmpieza el " + e.replace(" ", " por la ") + ", a las " + hour(s))).setPositiveButton("Vale", null).show();
    }

    private void grid(LocalDate m, boolean arrows) {
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setMinimumHeight(dp(50));
        String x = WHOLE.format(m);
        h.addView(text(x.substring(0, 1).toUpperCase(ES) + x.substring(1), 20, WHITE, true), lp(0, -2, 1));
        if (arrows) for (int by : new int[]{-1, 1}) {
            TextView v = text(by < 0 ? "‹" : "›", 30, LINK, true);
            v.setGravity(Gravity.CENTER);
            v.setContentDescription(by < 0 ? "Mes anterior" : "Mes siguiente");
            v.setOnClickListener(y -> { month = month.plusMonths(by); show(); });
            h.addView(v, lp(dp(50), dp(50), 0));
        }
        page.addView(h, gap(10));
        LinearLayout r = new LinearLayout(this);
        for (String l : new String[]{"L", "M", "X", "J", "V", "S", "D"}) { TextView v = text(l, 14, DIM, false); v.setGravity(Gravity.CENTER); r.addView(v, lp(0, -2, 1)); }
        page.addView(r, gap(2));
        for (LocalDate w = Turnos.monday(m); w.isBefore(m.plusMonths(1)); w = w.plusWeeks(1)) {
            // Las semanas de este mes que ya han pasado y no tienen nada solo harian bajar mas.
            if (arrows && w.plusDays(6).isBefore(LocalDate.now()) && (t.days.ceilingKey(m) == null || !t.days.ceilingKey(m).isBefore(w.plusWeeks(1)))) continue;
            r = new LinearLayout(this);
            for (int i = 0; i < 7; i++) {
                LinearLayout.LayoutParams p = lp(0, -1, 1);
                if (i > 0) p.setMarginStart(dp(4));
                LocalDate d = w.plusDays(i);
                r.addView(d.getMonth() == m.getMonth() ? cell(d) : new View(this), p);
            }
            page.addView(r, gap(5));
        }
    }

    private View cell(LocalDate d) {
        Turnos.Shift s = t.days.get(d);
        boolean free = s != null && s.free;
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(1), dp(6), dp(1), dp(6));
        c.setMinimumHeight(dp(66));
        GradientDrawable g = box(free ? Marca.fill(s.mark()) : s != null ? 0xFF262D35 : 0xFF1C2228, 10);
        if (d.equals(LocalDate.now())) g.setStroke(dp(2), Estilo.c(LINK));
        c.setBackground(g);
        small(c, "" + d.getDayOfMonth(), 16, free ? Marca.ink(s.mark()) : s != null ? WHITE : DIM);
        if (s != null) small(c, !free && s.service.isEmpty() ? "?" : s.brief(), 11.5f, free ? Marca.ink(s.mark()) : s.service.isEmpty() ? DIM : CuadranteActivity.tint(t, s.service));
        String e = s == null || t.eve(s).isEmpty() ? "" : DOW.format(d.minusDays(1)).replace(".", "") + " ";
        if (!hour(s).isEmpty()) small(c, e + hour(s), 13, WHITE);
        c.setContentDescription(LONG.format(d) + ": " + (s == null ? "sin datos" : s.title() + (hour(s).isEmpty() ? "" : ", " + e + hour(s))));
        c.setOnClickListener(v -> open(d));
        return c;
    }

    /** En una linea; si no cabe, mas pequeño. */
    private void small(LinearLayout c, String s, float size, int color) {
        TextView v = text(s, size, color, true);
        v.setGravity(Gravity.CENTER);
        v.setMaxLines(1);
        float room = (getResources().getDisplayMetrics().widthPixels - dp(32 + 24)) / 7f - dp(3), w = v.getPaint().measureText(s);
        if (w > room) v.setTextSize(TypedValue.COMPLEX_UNIT_PX, v.getTextSize() * room / w * .98f);
        c.addView(v);
    }

    // ---- Actualizar

    private void update() { toast("Descargando…"); Update.run(this, true, true, r -> updated(r, true)); }

    private void updated(int r, boolean install) {
        if (isFinishing() || isDestroyed()) return;
        if (r == Update.AVAILABLE) new Ventana(this).setTitle("Hay una versión nueva").setMessage("Android te pedirá confirmación. No pierdes nada.")
                .setPositiveButton("Actualizar", (d, w) -> update()).setNegativeButton("Ahora no", null).show();
        else if (r == Update.NEEDS_PERMISSION) new Ventana(this).setTitle("Falta un permiso").setMessage("Permite a Descansos instalar sus actualizaciones y vuelve a tocar Actualizar. Solo hace falta una vez.")
                .setPositiveButton("Permitir", (d, w) -> { if (!Update.askPermission(this)) toast("No se puede abrir ese ajuste"); }).setNegativeButton("Ahora no", null).show();
        else if (r == Update.FAILED) new Ventana(this).setTitle("No se ha podido actualizar").setMessage(Update.why).setPositiveButton("Reintentar", (d, w) -> update()).setNegativeButton("Cerrar", null).show();
        else if (r == Update.NONE) toast(on(this) ? "No te hace falta actualizar" : "Ya tienes la última versión");
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private static LinearLayout.LayoutParams lp(int w, int h, float weight) { return new LinearLayout.LayoutParams(w, h, weight); }
    private LinearLayout.LayoutParams gap(int top) { LinearLayout.LayoutParams p = lp(-1, -2, 0); p.topMargin = dp(top); return p; }

    private TextView text(CharSequence s, float size, int color, boolean bold) {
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

    private TextView link(String s, Runnable r) {
        TextView v = text(s, 16, LINK, true);
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setMinHeight(dp(50));
        v.setOnClickListener(x -> r.run());
        return v;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
