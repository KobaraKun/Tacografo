package es.tacografo.descansos;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Mi cuadrante: las semanas, la lectura de la foto con su repaso y las horas de cada servicio. */
public class CuadranteActivity extends Activity {
    static final Locale ES = new Locale("es");
    private static final String[] SHORT = {"Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"}, LETTER = {"L", "M", "X", "J", "V", "S", "D"};
    static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES), MONTH = DateTimeFormatter.ofPattern("d MMM", ES);
    private static final int WHITE = 0xFFFFFFFF, DIM = RingView.DIM, LINK = Estilo.LINK, GREEN = RingView.COLORS[Engine.REST],
            AMBER = RingView.COLORS[Engine.WORK], DARK = 0xFF101418, CARD = 0xFF171C22, ITEM = 0xFF20262D;
    private static final int WEEKS = 0, READING = 1, REVIEW = 2, HOURS = 3, MONTHS = 4;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM yyyy", ES), WHOLE = DateTimeFormatter.ofPattern("MMMM yyyy", ES);
    /** Un color por servicio en el mes, para reconocerlo de un vistazo. */
    private static final int[] TINT = {0xFFC58AF9, 0xFF6FD3F2, 0xFFF2A65A, 0xFF5CC9B0, 0xFFF29CA3, 0xFF7FA8FF, 0xFFD6C46A, 0xFFB5D67A};

    private LinearLayout page, bar;
    private ScrollView scroll;
    private Turnos t;
    private static final String GALLERY = "com.sec.android.gallery3d";
    private boolean plain;
    private int screen = WEEKS;
    private String open = ""; // el servicio desplegado en las horas
    private List<Turnos.Shift> draft;
    private boolean fixing;
    private LocalDate month = LocalDate.now().withDayOfMonth(1);
    private Dias dias;

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private static LinearLayout.LayoutParams lp(int w, int h, float weight) { return new LinearLayout.LayoutParams(w, h, weight); }

    private LinearLayout.LayoutParams gap(int top) {
        LinearLayout.LayoutParams p = lp(-1, -2, 0);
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

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(14), dp(12), dp(14), dp(12));
        l.setBackground(box(CARD, 16));
        return l;
    }

    private TextView button(String s, boolean strong, Runnable r) {
        TextView v = text(s, 17, strong ? DARK : WHITE, true);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(54));
        v.setBackground(box(strong ? LINK : 0xFF262C34, 14));
        v.setOnClickListener(x -> r.run());
        return v;
    }

    private TextView link(String s, Runnable r) {
        TextView v = text(s, 16, LINK, true);
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setMinHeight(dp(50));
        v.setOnClickListener(x -> r.run());
        return v;
    }

    private void title(String s) {
        TextView v = text(s, 26, WHITE, true);
        v.setPadding(0, dp(6), 0, dp(6));
        page.addView(v);
    }

    private void note(String s) { page.addView(text(s, 15, DIM, false)); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Estilo.load(this);
        if (!Intent.ACTION_SEND.equals(getIntent().getAction()) && FamiliaActivity.instead(this)) return;
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(14), dp(16), dp(32));
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(Estilo.c(0xFF0F1317));
        scroll.addView(page);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Estilo.c(0xFF0F1317));
        Nav.place(this, root, scroll, bar = Nav.bar(this, this::tab));
        Nav.select(bar, getIntent().getBooleanExtra("horas", false) ? Nav.MORE : Nav.SHIFTS);
        setContentView(root);
        if (getIntent().getBooleanExtra("horas", false)) screen = HOURS;
        show();
        Paso.enter(scroll, Nav.SHIFTS);
        if (b == null) shared(getIntent());
        if (b == null) day(getIntent());
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); fresh = true; shared(i); day(i); }

    /** Desde el resumen de la jornada, a apuntar las horas extra. */
    private void day(Intent i) { try { if (i.getStringExtra("dia") != null) sheet(LocalDate.parse(i.getStringExtra("dia"))); } catch (java.time.DateTimeException ignored) { } }

    /** La foto compartida desde otra app, como WhatsApp. No se guarda nada sin repasarlo antes. */
    @SuppressWarnings("deprecation") private void shared(Intent i) {
        if (!Intent.ACTION_SEND.equals(i.getAction())) return;
        android.os.Parcelable u = i.getParcelableExtra(Intent.EXTRA_STREAM);
        if (!(u instanceof Uri) || !"content".equals(((Uri) u).getScheme())) return;
        if (i.getType() != null && i.getType().startsWith("image/")) withName(() -> read((Uri) u)); else pour((Uri) u);
    }

    private final int look = Estilo.turn;
    private boolean fresh = true;
    @Override protected void onPause() { Estilo.leave(); Paso.finish(); super.onPause(); }
    @Override protected void onResume() { super.onResume(); if (look != Estilo.turn) { recreate(); return; } if (!fresh && draft == null && Estilo.stale() && Estilo.opens(this) == Nav.TODAY) { open(Nav.TODAY); return; } fresh = false; if (screen == WEEKS || screen == MONTHS) { show(); if (!Intent.ACTION_SEND.equals(getIntent().getAction())) Novedades.check(this); } }

    @SuppressWarnings("deprecation") @Override public void onBackPressed() {
        boolean apart = getIntent().getBooleanExtra("horas", false);
        if (screen == WEEKS || apart) {
            if (!apart && !isTaskRoot() && !Intent.ACTION_SEND.equals(getIntent().getAction())) Paso.leave(scroll, Nav.SHIFTS);
            if (Paso.left()) Paso.close(this, super::onBackPressed); else super.onBackPressed();
            return;
        }
        if (screen == REVIEW) new Ventana(this).setTitle("¿Salir sin guardar?").setPositiveButton("Salir", (d, w) -> go(WEEKS)).setNegativeButton("Seguir", null).show();
        else go(WEEKS);
    }

    /** A otra pantalla de la barra. Con una foto a medio repasar, pregunta antes. */
    private void tab(int n) {
        if (screen == REVIEW) { onBackPressed(); return; }
        if (n == Nav.SHIFTS) { go(WEEKS); return; }
        Paso.leave(scroll, getIntent().getBooleanExtra("horas", false) ? Nav.MORE : Nav.SHIFTS);
        open(n);
    }

    private void open(int n) {
        Paso.close(this, () -> { startActivity(new Intent(this, HoyActivity.class).putExtra("tab", n).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NO_ANIMATION)); finish(); });
    }

    /** Semanas o mes, en el mismo sitio. */
    private void switcher(boolean months) {
        LinearLayout l = new LinearLayout(this);
        l.setPadding(dp(4), dp(4), dp(4), dp(4));
        l.setBackground(box(0xFF1E242B, 14));
        for (int i = 0; i < 2; i++) {
            boolean on = months == (i == 1);
            TextView v = text(i == 0 ? "Semanas" : "Mes", 16, on ? DARK : DIM, true);
            v.setGravity(Gravity.CENTER);
            if (on) v.setBackground(box(LINK, 11));
            int to = i == 0 ? WEEKS : MONTHS;
            v.setOnClickListener(x -> { if (screen == to) return; month = LocalDate.now().withDayOfMonth(1); go(to); });
            l.addView(v, lp(0, dp(40), 1));
        }
        page.addView(l, gap(2));
    }

    private void go(int s) { screen = s; show(); scroll.scrollTo(0, 0); }

    private void show() {
        t = Agenda.load(this);
        dias = Agenda.dias(this, t);
        page.removeAllViews();
        if (screen == WEEKS) weeks();
        else if (screen == READING) reading();
        else if (screen == REVIEW) review();
        else if (screen == MONTHS) month();
        else hours();
    }

    // ---- Las semanas

    static String range(LocalDate m) {
        LocalDate e = m.plusDays(6);
        return (m.getMonth() == e.getMonth() ? "" + m.getDayOfMonth() : MONTH.format(m)) .replace(".", "") + " – " + MONTH.format(e).replace(".", "");
    }

    private View weekHead(String a, String route, boolean expected) {
        LinearLayout l = row();
        l.addView(text(a, 16, WHITE, true), lp(0, -2, 1));
        if (expected) {
            TextView p = text("previsto", 14, DIM, false);
            p.setPadding(0, 0, dp(8), 0);
            l.addView(p);
        }
        if (!route.isEmpty()) l.addView(text("Ruta " + route, 16, LINK, true));
        return l;
    }

    private void weeks() {
        title("Turnos");
        switcher(false);
        LocalDate today = LocalDate.now(), m = Turnos.monday(today);
        if (t.days.isEmpty()) {
            page.addView(new View(this), lp(-1, dp(14), 0));
            note("Dale la foto del cuadrante y la app busca tu nombre, apunta tus servicios y tus días libres, y pone sola la próxima salida.");
            page.addView(button("Leer una foto", true, this::pick), gap(18));
            TextView v = text("También puedes compartirla desde WhatsApp: Compartir → Descansos. Se lee en el móvil, sin subirla a ningún sitio.", 14, DIM, false);
            v.setPadding(0, dp(12), 0, dp(6));
            page.addView(v);
            nameRow();
            page.addView(link("Volcar un archivo de turnos", this::file));
            return;
        }
        if (t.missingHours(today)) {
            TextView v = text("Faltan horas de salida. Tócalo para ponerlas.", 15, AMBER, true);
            v.setPadding(dp(14), dp(12), dp(14), dp(12));
            v.setBackground(box(0x24F2C14E, 14));
            v.setOnClickListener(x -> go(HOURS));
            page.addView(v, gap(4));
        }
        if (Familia.stale(Store.prefs(this).getString("familiaEnviado", ""), t, today)) {
            TextView v = text("Tus turnos han cambiado desde que los enviaste. Toca para mandarlos otra vez.", 15, LINK, true);
            v.setPadding(dp(14), dp(12), dp(14), dp(12));
            v.setBackground(box(0x246FB1FE, 14));
            v.setOnClickListener(x -> family());
            page.addView(v, gap(4));
        }
        for (int w = 0; w < 5; w++) {
            LocalDate mon = m.plusWeeks(w);
            LinearLayout c = card();
            if (w == 0) ((GradientDrawable) c.getBackground()).setStroke(dp(2), Estilo.c(LINK));
            String route = "";
            boolean expected = true;
            Turnos.Shift[] s = new Turnos.Shift[7];
            for (int i = 0; i < 7; i++) {
                s[i] = t.on(mon.plusDays(i));
                if (s[i] != null) { route = s[i].route; expected &= s[i].expected; }
            }
            c.addView(weekHead(range(mon), route, expected && !route.isEmpty()));
            LinearLayout n = new LinearLayout(this), r = new LinearLayout(this);
            for (int i = 0; i < 7; i++) {
                LinearLayout.LayoutParams p = lp(0, -1, 1), q = lp(0, -2, 1);
                if (i > 0) { p.setMarginStart(dp(4)); q.setMarginStart(dp(4)); }
                TextView x = text(LETTER[i], 13, DIM, false);
                x.setGravity(Gravity.CENTER);
                n.addView(x, q);
                r.addView(cell(mon.plusDays(i), today, (getResources().getDisplayMetrics().widthPixels - dp(32 + 28 + 24)) / 7 - dp(3)), p);
            }
            c.addView(n, gap(8));
            c.addView(r, gap(3));
            page.addView(c, gap(9));
        }
        page.addView(text("Toca un día para el vehículo, las horas extra o una nota.", 14, DIM, false), gap(12));
        LinearLayout l = row();
        l.addView(button("Leer foto", true, this::pick), lp(0, -2, 1));
        LinearLayout.LayoutParams hp = lp(0, -2, 1);
        hp.setMarginStart(dp(9));
        l.addView(button("Horas de salida", false, () -> go(HOURS)), hp);
        page.addView(l, gap(14));
        LinearLayout k = row();
        boolean sheet = !t.sheet(today).isEmpty();
        if (sheet) k.addView(button("Hoja para casa", false, this::paper), lp(0, -2, 1));
        LinearLayout.LayoutParams kp = lp(0, -2, 1);
        if (sheet) kp.setMarginStart(dp(9));
        k.addView(button("Marcar días", false, () -> mark(today)), kp);
        page.addView(k, gap(9));
        android.appwidget.AppWidgetManager wm = android.appwidget.AppWidgetManager.getInstance(this);
        android.content.ComponentName wc = new android.content.ComponentName(this, Widget.class);
        if (wm != null && wm.isRequestPinAppWidgetSupported() && wm.getAppWidgetIds(wc).length == 0)
            page.addView(link("Poner el widget en la pantalla de inicio", () -> wm.requestPinAppWidget(wc, null, null)));
        nameRow();
        page.addView(link("Volcar un archivo de turnos", this::file));
        TextView out = link("Quitar el cuadrante", () -> new Ventana(this).setTitle("¿Quitar el cuadrante?")
                .setMessage("Se borran los días guardados. Las horas de cada servicio se quedan.")
                .setPositiveButton("Quitar", (d, w) -> { t.days.clear(); Agenda.save(this, t); show(); }).setNegativeButton("Cancelar", null).show());
        out.setTextColor(0xFFFF7A7A);
        page.addView(out);
    }

    /** La hoja para casa: imprimirla o mandarla. Si a algun servicio le falta la hora, lo dice antes. */
    private String who() {
        String s = Agenda.name(this);
        return s.equals(s.toUpperCase(ES)) && s.length() > 1 ? big(s.toLowerCase(ES)) : s;
    }

    /** Los turnos para quien tiene Descansos solo para verlos. */
    private void family() {
        try { FamiliaActivity.send(this, t, who()); show(); } catch (java.io.IOException | RuntimeException e) { toast("No se ha podido preparar el archivo"); }
    }

    private void paper() {
        LocalDate today = LocalDate.now();
        List<LocalDate> w = t.sheet(today);
        if (w.isEmpty()) return;
        String who = who();
        Hoja h = new Hoja(t, w, who);
        h.feast = d -> !Calendario.on(this, d).isEmpty();
        List<String> no = t.noHour(w, today);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(18), dp(18), dp(18), dp(18));
        l.setBackground(box(CARD, 16));
        AlertDialog q = new AlertDialog.Builder(this).setView(l).create();
        l.addView(text("Hoja para casa", 20, WHITE, true));
        l.addView(text(h.range(), 16, DIM, false), gap(2));
        if (!no.isEmpty()) {
            TextView v = text("Saldrá sin hora: " + String.join(", ", no) + ". Tócalo para ponerla.", 15, AMBER, true);
            v.setPadding(dp(14), dp(12), dp(14), dp(12));
            v.setBackground(box(0x24F2C14E, 14));
            v.setOnClickListener(x -> { q.dismiss(); go(HOURS); });
            l.addView(v, gap(12));
        }
        LinearLayout r = row();
        r.addView(button("Imprimir", true, () -> {
            q.dismiss();
            try { h.print(this); } catch (RuntimeException e) { toast("Este móvil no puede imprimir. Prueba con Enviar."); }
        }), lp(0, -2, 1));
        LinearLayout.LayoutParams p = lp(0, -2, 1);
        p.setMarginStart(dp(9));
        r.addView(button("Abrir PDF", false, () -> {
            q.dismiss();
            try { h.open(this); } catch (android.content.ActivityNotFoundException e) { toast("No hay ninguna app para abrir PDF en este móvil"); }
            catch (java.io.IOException | RuntimeException e) { toast("No se ha podido preparar la hoja"); }
        }), p);
        l.addView(r, gap(16));
        l.addView(button("Enviar foto", false, () -> {
            q.dismiss();
            try { h.send(this); } catch (java.io.IOException | RuntimeException e) { toast("No se ha podido preparar la hoja"); }
        }), gap(9));
        l.addView(text("O a su móvil, si tiene Descansos. Al abrirlo se le ponen al día.", 15, DIM, false), gap(18));
        l.addView(button("Enviar a su Descansos", false, () -> { q.dismiss(); family(); }), gap(9));
        TextView v = link("Aún no tiene la app: mandarle el enlace", () -> { q.dismiss(); FamiliaActivity.sendApp(this); });
        v.setGravity(Gravity.CENTER);
        l.addView(v, gap(4));
        q.show();
        Noche.paint(this, q);
        q.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
    }

    private void nameRow() {
        String n = Agenda.name(this);
        page.addView(link("Tu nombre en el cuadrante: " + (n.isEmpty() ? "ponlo aquí" : n), () -> askName(this::show)));
    }

    private void askName(Runnable then) {
        ask("¿Cómo sales en el cuadrante?", "Tu nombre, como está escrito", Agenda.name(this), s -> { Agenda.setName(this, s); then.run(); });
    }

    private void withName(Runnable r) { if (Agenda.name(this).isEmpty()) askName(r); else r.run(); }

    private void ask(String title, String hint, String now, Consumer<String> done) {
        EditText e = new EditText(this);
        e.setHint(hint); e.setSingleLine(true);
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); // sin corrector
        e.setText(now); e.setSelection(e.length());
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
        new Ventana(this).setTitle(title).setView(e).setPositiveButton("Guardar", (d, w) -> {
            String s = e.getText().toString().replaceAll("[|\\n]", " ").trim();
            if (!s.isEmpty()) done.accept(s);
        }).setNegativeButton("Cancelar", null).show();
    }

    static String hm(int m) { return String.format(Locale.ROOT, "%02d:%02d", m / 60, m % 60); }

    private void time(int now, java.util.function.IntConsumer done) {
        int m = now < 0 ? 6 * 60 : now;
        Hora.pick(this, "¿A qué hora sales?", m, false, done);
    }

    // ---- El mes entero y la ficha de cada dia

    private static String big(String s) { return s.substring(0, 1).toUpperCase(ES) + s.substring(1); }

    /** Minutos extra: «1 h», «1 h 30 min». */
    static String extra(int m) { return m == 0 ? "0 h" : (m >= 60 ? m / 60 + " h" : "") + (m >= 60 && m % 60 > 0 ? " " : "") + (m % 60 > 0 ? m % 60 + " min" : ""); }

    /** El vehiculo de siempre en un dia que aun no ha llegado: mas apagado, porque puede cambiar. */
    static final int MAYBE = 0xFF98A2AD;

    /** El color de cada servicio, el mismo aqui y en el widget. */
    static int tint(Turnos t, String service) {
        if (Estilo.tint(service) != 0) return Estilo.tint(service);
        int i = 0;
        for (String x : t.services.keySet()) { if (x.equals(service)) return TINT[i % TINT.length]; i++; }
        return WHITE;
    }

    private TextView arrow(String s, String what, int by) {
        TextView v = text(s, 30, LINK, true);
        v.setGravity(Gravity.CENTER);
        v.setContentDescription(what);
        v.setOnClickListener(x -> { month = month.plusMonths(by); show(); });
        return v;
    }

    private void month() {
        LocalDate today = LocalDate.now(), end = month.plusMonths(1);
        title("Turnos");
        switcher(true);
        LinearLayout h = row();
        h.addView(text(big(WHOLE.format(month)), 20, WHITE, true), lp(0, -2, 1));
        h.addView(arrow("‹", "Mes anterior", -1), lp(dp(50), dp(50), 0));
        h.addView(arrow("›", "Mes siguiente", 1), lp(dp(50), dp(50), 0));
        page.addView(h, gap(4));
        LinearLayout r = new LinearLayout(this);
        for (String x : LETTER) { TextView v = text(x, 14, DIM, false); v.setGravity(Gravity.CENTER); r.addView(v, lp(0, -2, 1)); }
        page.addView(r, gap(4));
        for (LocalDate m = Turnos.monday(month); m.isBefore(end); m = m.plusWeeks(1)) {
            r = new LinearLayout(this);
            for (int i = 0; i < 7; i++) {
                LinearLayout.LayoutParams p = lp(0, -1, 1);
                if (i > 0) p.setMarginStart(dp(4));
                LocalDate d = m.plusDays(i);
                r.addView(d.getMonth() == month.getMonth() ? cell(d, today, (getResources().getDisplayMetrics().widthPixels - dp(32 + 24)) / 7 - dp(3)) : new View(this), p);
            }
            page.addView(r, gap(5));
        }
        feasts();
        int[] n = dias.month(month, today, t);
        LinearLayout c = card();
        sum(c, month.isAfter(today) ? "Días de trabajo" : "Días trabajados", "" + n[0], WHITE);
        sum(c, "Días de furgón", "" + n[1], n[1] > 0 ? Estilo.car(true) : WHITE);
        sum(c, "Horas extra apuntadas", extra(n[2]), WHITE);
        int year = month.getYear(), used = t.holidays(year, Store.prefs(this).getBoolean("vacacionesLab", false)), all = holidays(year);
        sum(c, "Vacaciones de " + year, (all > 0 ? used + " de " + all : used == 1 ? "1 día" : used + " días") + "  ›", used > 0 ? Marca.ink(1) : LINK);
        c.getChildAt(c.getChildCount() - 1).setOnClickListener(v -> holidaySettings(year));
        if (all > 0) sum(c, all >= used ? "Te quedan" : "Te pasas", Math.abs(all - used) == 1 ? "1 día" : Math.abs(all - used) + " días", all >= used ? Marca.ink(1) : RingView.ALERT);
        page.addView(c, gap(14));
        if (Estilo.shows("extras")) extras(today);
        if (Estilo.shows("mes")) monthly(today);
        page.addView(button("Marcar vacaciones, baja o festivos", false, () -> mark(month.isAfter(today) ? month : today)), gap(9));
        page.addView(text("Toca un día para el vehículo, las horas extra o una nota.", 14, DIM, false), gap(12));
    }

    /** Que festivos son los numeros en rojo de ese mes. */
    private void feasts() {
        if (!Estilo.shows("festivos")) return;
        Festivos f = Calendario.get(this);
        List<String> n = new ArrayList<>();
        for (LocalDate d = month; d.getMonth() == month.getMonth(); d = d.plusDays(1)) if (!f.on(d).isEmpty()) n.add(d.getDayOfMonth() + " " + (f.on(d).startsWith("Festivo") ? "local" : f.on(d)));
        if (!n.isEmpty()) page.addView(text("Festivos: " + String.join(" · ", n) + (f.known(month.getYear()) ? "" : ". Aún sin publicar, pueden cambiar"), 14, Calendario.RED, false), gap(8));
        if (f.town.isEmpty()) page.addView(link("Poner los dos de tu ayuntamiento", () -> Calendario.town(this, this::show)));
    }

    /** Las horas extra del mes: por turno, el total y por semanas, para comparar con la nomina. */
    private void extras(LocalDate today) {
        LocalDate end = month.plusMonths(1);
        java.util.Map<String, Integer> m = dias.extras(month, end, t);
        if (m.isEmpty()) return;
        LinearLayout c = card();
        c.addView(text("Horas extra", 17, WHITE, true));
        for (java.util.Map.Entry<String, Integer> e : m.entrySet()) sum(c, e.getKey(), extra(e.getValue()), t.services.containsKey(e.getKey()) ? tint(t, e.getKey()) : WHITE);
        String name = WHOLE.format(month);
        sum(c, "Total de " + name, extra(Dias.total(m)), AMBER);
        TextView w = text("Por semanas", 14, DIM, true);
        w.setPadding(0, dp(12), 0, 0);
        c.addView(w);
        for (LocalDate d = Turnos.monday(month); d.isBefore(end); d = d.plusWeeks(1)) {
            // Solo los dias de este mes: asi las semanas suman lo mismo que el total.
            LocalDate a = d.isBefore(month) ? month : d, b = d.plusWeeks(1).isAfter(end) ? end : d.plusWeeks(1);
            int n = Dias.total(dias.extras(a, b, t));
            boolean now = !today.isBefore(d) && today.isBefore(d.plusWeeks(1));
            if (n > 0 || now) sum(c, now ? "Esta semana" : "Del " + a.getDayOfMonth() + " al " + b.minusDays(1).getDayOfMonth(), n == 0 ? "0" : extra(n), WHITE);
        }
        page.addView(c, gap(9));
    }

    /** El resumen del mes: que servicios ha hecho, lo que ha librado y lo que ha conducido. */
    private void monthly(LocalDate today) {
        java.util.Map<String, Integer> n = new java.util.HashMap<>();
        LocalDate end = month.plusMonths(1);
        int free = 0, all = 0;
        for (LocalDate d = month; d.isBefore(end); d = d.plusDays(1)) {
            Turnos.Shift s = t.on(d);
            if (s == null || !month.isAfter(today) && d.isAfter(today)) continue;
            if (s.free) free++;
            else { all++; n.merge(s.service.isEmpty() ? s.route.isEmpty() ? "Sin servicio" : "Ruta " + s.route : s.service, 1, Integer::sum); }
        }
        if (all + free == 0) return;
        LinearLayout c = card();
        String name = big(WHOLE.format(month));
        c.addView(text("Resumen de " + name.substring(0, 1).toLowerCase(ES) + name.substring(1), 17, WHITE, true));
        List<String> l = new ArrayList<>(n.keySet());
        l.sort((a, b) -> n.get(b).equals(n.get(a)) ? a.compareTo(b) : n.get(b) - n.get(a));
        if (all > 0) {
            LinearLayout bar = new LinearLayout(this);
            for (String s : l) {
                View v = new View(this);
                GradientDrawable g = new GradientDrawable();
                g.setColor(t.services.containsKey(s) ? tint(t, s) : DIM); g.setCornerRadius(dp(5));
                v.setBackground(g);
                LinearLayout.LayoutParams p = lp(0, dp(13), n.get(s));
                if (bar.getChildCount() > 0) p.setMarginStart(dp(3));
                bar.addView(v, p);
            }
            c.addView(bar, gap(10));
        }
        for (String s : l) sum(c, s, n.get(s) == 1 ? "1 día" : n.get(s) + " días", t.services.containsKey(s) ? tint(t, s) : WHITE);
        sum(c, "Días libres", "" + free, GREEN);
        // La app guarda 56 dias de actividades: de antes no se puede decir.
        long from = month.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(), now = System.currentTimeMillis(), to = Math.min(now, end.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()), drive = 0;
        List<Engine.Ev> e = Store.real(this);
        for (int i = 0; i < e.size(); i++) if (e.get(i).type == Engine.DRIVE) drive += Math.max(0, Math.min(to, i + 1 < e.size() ? e.get(i + 1).start : now) - Math.max(from, e.get(i).start));
        if (drive > 0 && from >= now - Store.KEEP) sum(c, "Conduciendo", Engine.hm(drive, false), WHITE);
        page.addView(c, gap(9));
    }

    /** Los dias de vacaciones que tiene ese año; 0 si no los ha puesto. Se guardan como "2027|30". */
    private int holidays(int year) {
        for (String x : Store.prefs(this).getString("vacaciones", "").split("\n")) if (x.startsWith(year + "|")) return Integer.parseInt(x.substring(5));
        return 0;
    }

    private void holidaySettings(int year) {
        int all = holidays(year);
        boolean lab = Store.prefs(this).getBoolean("vacacionesLab", false);
        new Ventana(this).setTitle("Vacaciones de " + year).setRows(new String[][]{{"Días que tienes", all > 0 ? "" + all : "Poner"}, {"Se cuentan", lab ? "De lunes a viernes" : "Todos los días"}}, (d, i) -> {
            if (i == 1) {
                new Ventana(this).setTitle("¿Qué días se cuentan?").setSingleChoiceItems(new String[]{"Todos los días", "De lunes a viernes"}, lab ? 1 : 0, (e, w) -> {
                    Store.prefs(this).edit().putBoolean("vacacionesLab", w == 1).commit();
                    show();
                    holidaySettings(year);
                }).setNegativeButton("Cancelar", null).show();
                return;
            }
            EditText e = new EditText(this);
            e.setHint("Por ejemplo, 30");
            e.setSingleLine(true);
            e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(3)});
            e.setText(all > 0 ? "" + all : "");
            e.setSelection(e.length());
            new Ventana(this).setTitle("¿Cuántos días tienes en " + year + "?").setView(e).setPositiveButton("Guardar", (x, w) -> {
                StringBuilder b = new StringBuilder();
                for (String l : Store.prefs(this).getString("vacaciones", "").split("\n")) if (!l.isEmpty() && !l.startsWith(year + "|")) b.append(l).append('\n');
                String s = e.getText().toString().trim();
                if (!s.isEmpty() && Integer.parseInt(s) > 0) b.append(year).append('|').append(Integer.parseInt(s)).append('\n');
                Store.prefs(this).edit().putString("vacaciones", b.toString()).commit();
                show();
            }).setNegativeButton("Cancelar", null).show();
        }).setPositiveButton("Listo", null).show();
    }

    /** Marcar del dia tal al dia cual: vacaciones, baja, festivo o libre, o quitar lo marcado. */
    private void mark(LocalDate first) {
        LocalDate[] at = {first, first};
        int[] what = {1};
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        Runnable[] paint = {null};
        paint[0] = () -> {
            l.removeAllViews();
            for (int i : new int[]{1, 2, 3, 0, -1}) {
                LinearLayout r = row();
                r.setPadding(dp(16), dp(6), dp(16), dp(6));
                r.setMinimumHeight(dp(48));
                GradientDrawable g = box(ITEM, 14);
                if (what[0] == i) g.setStroke(dp(2), Estilo.c(LINK));
                r.setBackground(g);
                View c = new View(this);
                c.setBackground(box(i < 0 ? 0 : Marca.ink(i), 5));
                LinearLayout.LayoutParams p = lp(dp(16), dp(16), 0);
                p.setMarginEnd(dp(12));
                if (i >= 0) r.addView(c, p);
                r.addView(text(i < 0 ? "Quitar lo marcado" : Turnos.MARKS[i], 17, i < 0 ? 0xFFFF7A7A : WHITE, what[0] == i), lp(0, -2, 1));
                r.setSelected(what[0] == i);
                r.setOnClickListener(v -> { what[0] = i; paint[0].run(); });
                l.addView(r, gap(l.getChildCount() == 0 ? 0 : 7));
            }
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setPadding(dp(16), dp(2), dp(16), dp(2));
            c.setBackground(box(ITEM, 14));
            for (int i = 0; i < 2; i++) {
                int n = i;
                View v = value(i == 0 ? "Desde" : "Hasta", WHEN.format(at[i]).replace(".", ""), WHITE, () -> date(at[n], d -> {
                    at[n] = d;
                    if (n == 0 && at[1].isBefore(d) || n == 1 && d.isBefore(at[0])) at[1 - n] = d;
                    paint[0].run();
                }));
                if (i == 0) ((LinearLayout) v).getChildAt(0).setVisibility(View.GONE);
                c.addView(v);
            }
            l.addView(c, gap(12));
            long days = at[1].toEpochDay() - at[0].toEpochDay() + 1;
            l.addView(text(days == 1 ? "1 día" : days + " días", 15, DIM, false), gap(8));
        };
        paint[0].run();
        new Ventana(this).setTitle("Marcar días").setView(l).setPositiveButton("Guardar", (d, w) -> {
            if (at[1].toEpochDay() - at[0].toEpochDay() > 366) { toast("Como mucho, un año de una vez"); return; }
            t.mark(at[0], at[1], what[0]);
            Agenda.save(this, t);
            Agenda.refresh(this);
            month = at[0].withDayOfMonth(1);
            go(MONTHS);
        }).setNegativeButton("Cancelar", null).show();
    }

    private void date(LocalDate now, Consumer<LocalDate> done) {
        Fecha.pick(this, "Elige el día", now, null, null, done);
    }

    private void sum(LinearLayout c, String a, String b, int color) {
        LinearLayout l = row();
        l.setMinimumHeight(dp(38));
        l.addView(text(a, 16, DIM, false), lp(0, -2, 1));
        l.addView(text(b, 17, color, true));
        c.addView(l);
    }

    private TextView small(String s, float size, int color, boolean bold) {
        TextView v = text(s, size, color, bold);
        v.setGravity(Gravity.CENTER);
        v.setMaxLines(1);
        return v;
    }

    /** El color del servicio; apagado si solo es posible. */
    static int ink(Turnos t, Turnos.Shift s) { return !s.service.isEmpty() ? tint(t, s.service) : s.maybe.isEmpty() ? DIM : Estilo.mix(tint(t, s.maybe), 0xFF20262D, .38f); }

    /** wide: sitio para las letras; las que no caben van mas pequeñas, no cortadas. */
    private View cell(LocalDate d, LocalDate today, int wide) {
        Turnos.Shift s = t.on(d);
        Dias.Day x = dias.days.get(d);
        boolean free = s != null && s.free, sure = s != null && !s.expected;
        String feast = Calendario.on(this, d);
        String plate = dias.of(d, t), l = Dias.letters(plate);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(1), dp(5), dp(1), dp(5));
        c.setMinimumHeight(dp(64));
        GradientDrawable g = box(free ? sure ? Marca.fill(s.mark()) : GREEN & 0xFFFFFF | 0x2A000000 : sure ? 0xFF262D35 : 0xFF1C2228, 10);
        if (d.equals(today)) g.setStroke(dp(2), Estilo.c(LINK));
        c.setBackground(g);
        c.addView(small(d.getDayOfMonth() + (x != null && !x.note.isEmpty() ? " •" : ""), 15, !feast.isEmpty() ? Calendario.RED : free ? Marca.ink(s.mark()) : sure ? WHITE : DIM, true));
        if (s != null) c.addView(small(s.brief(), 11, free ? Marca.ink(s.mark()) : ink(t, s), true));
        List<String> two = dias.marks(d);
        if (two.size() > 1) for (String x2 : two.subList(0, Math.min(3, two.size()))) c.addView(small(x2, 12, Estilo.plate(dias.van(x2)), false));
        else if (!l.isEmpty()) c.addView(small(l, 12, dias.van(plate) ? Estilo.car(true) : d.isAfter(today) && dias.known(d).isEmpty() ? MAYBE : Estilo.plate(false), false));
        else if (s != null && t.van(s)) c.addView(small("Furgón", 11, Estilo.car(true), false));
        if (x != null && x.extra > 0) c.addView(small("+" + x.extra / 60 + (x.extra % 60 > 0 ? ":" + String.format(Locale.ROOT, "%02d", x.extra % 60) : " h"), 12, GREEN, true));
        for (int i = 1; i < c.getChildCount(); i++) {
            TextView v = (TextView) c.getChildAt(i);
            float w = v.getPaint().measureText(v.getText().toString());
            if (w > wide) v.setTextSize(TypedValue.COMPLEX_UNIT_PX, v.getTextSize() * wide / w * .98f);
        }
        c.setContentDescription(LONG.format(d) + (feast.isEmpty() ? "" : ", " + feast) + ": " + (s == null ? "sin datos" : s.title()) + (two.size() > 1 ? ", " + String.join(" y ", two) : l.isEmpty() ? "" : ", " + l) + (x != null && x.extra > 0 ? ", " + extra(x.extra) + " extra" : ""));
        c.setOnClickListener(v -> sheet(d));
        return c;
    }

    private LinearLayout field(String label, View value) {
        LinearLayout r = row(), q = new LinearLayout(this);
        r.setPadding(dp(14), dp(9), dp(8), dp(9));
        r.setMinimumHeight(dp(64));
        r.setBackground(box(ITEM, 14));
        q.setOrientation(LinearLayout.VERTICAL);
        q.addView(text(label, 14, DIM, false));
        q.addView(value);
        r.addView(q, lp(0, -2, 1));
        return r;
    }

    /** Un dia: que vehiculo, cuantas horas extra y una nota. */
    private void sheet(LocalDate d) {
        Turnos.Shift now = t.on(d);
        Dias.Day old = dias.days.getOrDefault(d, new Dias.Day());
        int m = now == null ? -1 : t.minute(now);
        int[] extra = {old.extra};
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(18), dp(18), dp(18), dp(10));
        l.setBackground(box(CARD, 16));
        ScrollView sv = new ScrollView(this);
        sv.addView(l);
        AlertDialog q = new AlertDialog.Builder(this).setView(sv).create();
        l.addView(text(big(LONG.format(d)), 20, WHITE, true));
        String feast = Calendario.on(this, d);
        if (!feast.isEmpty()) l.addView(text(feast.startsWith("Festivo") ? feast : "Festivo: " + feast, 15, Calendario.RED, true));
        l.addView(text(now == null ? "Sin datos" : now.title() + (now.free ? "" : m < 0 ? " · sin hora" : " · " + hm(m) + (t.before(now) ? " de la noche anterior" : "")) + (!now.expected ? "" : now.maybe.isEmpty() || now.free ? " · previsto" : ". Te tocó " + (now.of == 1 ? "la última vez" : now.seen + " de las últimas " + now.of + " veces") + " en la Ruta " + now.route + "."), 15, DIM, false));

        Llevados cars = new Llevados(d, now);
        l.addView(cars.box, gap(5));

        LinearLayout r;
        TextView hours = text(extra(extra[0]), 18, WHITE, true);
        r = field("Horas extra", hours);
        for (int by : new int[]{-30, 30}) {
            TextView b = text(by < 0 ? "−" : "+", 28, LINK, true);
            b.setGravity(Gravity.CENTER);
            b.setContentDescription(by < 0 ? "Quitar media hora" : "Añadir media hora");
            b.setOnClickListener(v -> { extra[0] = Math.max(0, Math.min(16 * 60, extra[0] + by)); hours.setText(extra(extra[0])); });
            r.addView(b, lp(dp(52), dp(48), 0));
        }
        l.addView(r, gap(9));

        EditText note = new EditText(this);
        note.setHint("Escribe lo que quieras");
        note.setHintTextColor(DIM);
        note.setTextColor(WHITE);
        note.setTextSize(17);
        note.setBackground(null);
        note.setPadding(0, dp(2), 0, 0);
        note.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        note.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(200)});
        note.setText(old.note);
        l.addView(field("Nota", note), gap(9));

        l.addView(button("Guardar", true, () -> {
            cars.save();
            Dias x = Agenda.dias(this, Agenda.load(this));
            x.day(d).extra = extra[0];
            x.day(d).note = Dias.clean(note.getText().toString());
            Agenda.save(this, x);
            q.dismiss();
            show();
        }), gap(14));
        TextView e = link("Cambiar el servicio o la hora", () -> { q.dismiss(); edit(d, now); });
        e.setGravity(Gravity.CENTER);
        l.addView(e, gap(2));
        q.show();
        Noche.paint(this, q);
        q.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        // Los campos de un dialogo no sacan el teclado si no se le dice.
        q.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | android.view.WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        q.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN | android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    /** Los vehiculos de un dia, cada uno con su hora de empezar y de acabar. Nada se guarda hasta «Guardar». */
    private final class Llevados {
        final LinearLayout box = new LinearLayout(CuadranteActivity.this);
        private final LocalDate d;
        private final Turnos.Shift now;
        private final List<Dias.Use> all;
        private final List<Boolean> vans = new ArrayList<>();
        private final int[] shift;
        private boolean touched;

        Llevados(LocalDate d, Turnos.Shift now) {
            this.d = d; this.now = now;
            all = dias.uses(d);
            if (all.isEmpty()) all.add(new Dias.Use(dias.of(d, t), Dias.NO, Dias.NO));
            for (Dias.Use u : all) vans.add(dias.van(u.plate));
            int last = all.size() - 1;
            if (Dias.letters(all.get(last).plate).isEmpty()) vans.set(last, now != null && t.van(now));
            shift = Agenda.shift(CuadranteActivity.this, t, d);
            box.setOrientation(LinearLayout.VERTICAL);
            paint();
        }

        private int from(int i) { return all.get(i).from != Dias.NO ? all.get(i).from : i == 0 ? shift[0] : all.get(i - 1).to; }
        private int to(int i) { return all.get(i).to != Dias.NO ? all.get(i).to : i < all.size() - 1 ? all.get(i + 1).from : shift[1]; }

        private void paint() {
            box.removeAllViews();
            boolean many = all.size() > 1;
            for (int i = 0; i < all.size(); i++) {
                int n = i;
                Dias.Use u = all.get(i);
                String s = Dias.letters(u.plate);
                android.text.SpannableStringBuilder b = new android.text.SpannableStringBuilder(s.isEmpty() ? "" : Picker.name(u.plate));
                if (s.isEmpty()) b.append(vans.get(i) ? "Furgón" : u.plate.equals(Dias.NONE) ? "Camión" : "Elegir"); else if (vans.get(i)) b.append(" · Furgón");
                LinearLayout r = field(many ? "Vehículo " + (i + 1) : "Vehículo", text("", 18, WHITE, true));
                LinearLayout q = (LinearLayout) r.getChildAt(0);
                ((TextView) q.getChildAt(1)).setText(b);
                String at = new Dias.Use("", from(i), to(i)).hours();
                if (many) q.addView(text(at.isEmpty() ? "Sin hora" : at, 16, LINK, true));
                r.addView(text("›", 24, LINK, true));
                r.setPadding(dp(14), dp(9), dp(16), dp(9));
                r.setOnClickListener(v -> { if (many) options(n); else pick(n); });
                box.addView(r, gap(9));
            }
            if (!Dias.letters(all.get(all.size() - 1).plate).isEmpty()) {
                TextView more = link("+ Añadir otro vehículo", () -> pick(all.size()));
                more.setGravity(Gravity.CENTER);
                box.addView(more, gap(2));
            }
        }

        private void pick(int i) {
            Turnos.Hours h = now == null || now.free ? null : t.services.get(now.service);
            Picker.show(CuadranteActivity.this, i > 0 ? "¿Cuál más llevaste?" : "¿Qué llevas ese día?", i < all.size() ? all.get(i).plate : "", h == null ? "" : h.plate, now == null ? "" : now.service, false, (p, f) -> {
                if (i < all.size()) { all.set(i, new Dias.Use(p, all.get(i).from, all.get(i).to)); vans.set(i, f); touched = true; paint(); return; }
                hour("¿A qué hora cogiste " + Dias.letters(p) + "?", from(i - 1) == Dias.NO ? 12 * 60 : from(i - 1) + 60, m -> {
                    if (all.get(i - 1).to != Dias.NO && all.get(i - 1).to > m) all.get(i - 1).to = Dias.NO;
                    all.add(new Dias.Use(p, m, Dias.NO)); vans.add(f); sort();
                });
            });
        }

        private void options(int i) {
            String s = Dias.letters(all.get(i).plate);
            new Ventana(CuadranteActivity.this).setTitle(s.isEmpty() ? "Vehículo " + (i + 1) : s).setItems(new String[]{"Hora de empezar", "Hora de acabar", "Cambiar el vehículo", "Quitarlo"}, (x, k) -> {
                if (k == 0) hour("¿A qué hora empezaste con " + s + "?", from(i), m -> {
                    // El de antes acababa justo ahi: se mueve con el.
                    if (i > 0 && all.get(i - 1).to != Dias.NO && (all.get(i - 1).to == from(i) || all.get(i - 1).to > m)) all.get(i - 1).to = m;
                    all.get(i).from = m; sort();
                });
                else if (k == 1) hour("¿A qué hora acabaste con " + s + "?", to(i), m -> {
                    if (i < all.size() - 1 && (all.get(i + 1).from == to(i) || all.get(i + 1).from < m)) all.get(i + 1).from = m;
                    all.get(i).to = m; sort();
                });
                else if (k == 2) pick(i);
                else { all.remove(i); vans.remove(i); touched = true; paint(); }
            }).setNegativeButton("Cerrar", null).show();
        }

        private void hour(String title, int at, java.util.function.IntConsumer done) {
            Hora.pick(CuadranteActivity.this, title, Math.floorMod(at == Dias.NO ? 12 * 60 : at, 1440), true, m -> done.accept(place(m)));
        }

        /** Las 02:00 de un turno que empieza a las 18:00 son ya del dia siguiente. */
        private int place(int m) {
            if (shift[0] == Dias.NO) return m;
            int from = shift[0] - 180;
            return from + Math.floorMod(m - from, 1440);
        }

        private void sort() {
            touched = true;
            for (int i = 1; i < all.size(); i++) for (int k = i; k > 0 && all.get(k).from != Dias.NO && all.get(k - 1).from != Dias.NO && all.get(k).from < all.get(k - 1).from; k--) {
                java.util.Collections.swap(all, k, k - 1);
                java.util.Collections.swap(vans, k, k - 1);
            }
            paint();
        }

        void save() {
            if (!touched) return;
            Turnos now = Agenda.load(CuadranteActivity.this);
            Dias x = Agenda.dias(CuadranteActivity.this, now);
            x.set(d, all);
            Agenda.save(CuadranteActivity.this, x);
            if (now.drive(d, vans.get(vans.size() - 1))) Agenda.save(CuadranteActivity.this, now);
        }
    }

    /** Un dia suelto: cambiar el servicio, librar o salir a otra hora. */
    private void edit(LocalDate d, Turnos.Shift now) {
        Turnos.Shift s = new Turnos.Shift(d);
        if (now != null) { s.route = now.route; s.free = now.free; s.service = now.service; s.minute = now.minute; s.van = now.van; s.was = now.was; }
        int m = t.minute(s);
        List<String> n = new ArrayList<>();
        List<Runnable> r = new ArrayList<>();
        n.add(now == null || s.service.isEmpty() && !s.free ? "Poner el servicio" : "Cambiar el servicio");
        r.add(() -> service(s, () -> keep(s)));
        if (!s.free) { n.add("Marcar libre"); r.add(() -> { s.free = true; s.service = ""; s.minute = -1; s.van = -1; s.was = ""; keep(s); }); }
        if (!s.free && !s.service.isEmpty()) { n.add("Salir a otra hora solo este día"); r.add(() -> time(m, x -> { s.minute = x; keep(s); })); }
        if (s.minute >= 0) { n.add("Volver a la hora de siempre"); r.add(() -> { s.minute = -1; keep(s); }); }
        String day = LONG.format(d), what = now == null ? "Sin datos" : s.title() + (s.free ? "" : m < 0 ? " · sin hora" : " · " + hm(m) + (t.before(s) ? " de la noche anterior" : "")) + (t.van(s) ? " · furgón" : "") + (now.expected ? " · previsto" : "");
        new Ventana(this).setTitle(day.substring(0, 1).toUpperCase(ES) + day.substring(1) + "\n" + what)
                .setItems(n.toArray(new String[0]), (x, i) -> r.get(i).run()).setNegativeButton("Cerrar", null).show();
    }

    private void keep(Turnos.Shift s) {
        List<Turnos.Shift> l = new ArrayList<>();
        l.add(s);
        t.days.remove(s.date);
        t.merge(l);
        Agenda.save(this, t);
        show();
    }

    private void service(Turnos.Shift s, Runnable done) {
        List<String> n = new ArrayList<>(java.util.Arrays.asList(Turnos.MARKS));
        String under = draft == null && t.days.get(s.date) == null ? "-" : Turnos.hidden(s);
        for (String x : t.services.keySet()) if (!n.contains(x)) n.add(x);
        if (draft != null) for (Turnos.Shift x : draft) if (!x.free && !x.service.isEmpty() && !n.contains(x.service)) n.add(x.service);
        n.add("Otro…");
        new Ventana(this).setTitle("¿Qué te toca?").setItems(n.toArray(new String[0]), (d, i) -> {
            if (i == n.size() - 1) { other(s, done); return; }
            s.free = i < Turnos.MARKS.length; s.service = i == 0 ? "" : n.get(i); s.minute = -1;
            s.was = i > 0 && s.free ? under : "";
            done.run();
        }).show();
    }

    /** Al corregir un nombre mal leido, se corrige de una vez en todos los dias que lo llevan. */
    private void other(Turnos.Shift s, Runnable done) {
        String old = s.service;
        ask("Otro servicio", "Nombre del servicio", old, x -> {
            s.free = false; s.service = x; s.minute = -1; s.was = "";
            List<Turnos.Shift> l = new ArrayList<>();
            if (draft != null && !old.isEmpty()) for (Turnos.Shift q : draft) if (!q.free && q.service.equals(old)) l.add(q);
            if (l.isEmpty()) { done.run(); return; }
            new Ventana(this).setTitle("¿Cambiarlo también en los demás?").setMessage("«" + old + "» sale en otros " + l.size() + (l.size() == 1 ? " día." : " días."))
                    .setPositiveButton("En todos", (d, w) -> { for (Turnos.Shift q : l) q.service = x; done.run(); }).setNegativeButton("Solo este", (d, w) -> done.run()).setOnCancelListener(d -> done.run()).show();
        });
    }

    // ---- La foto

    private void pick() {
        withName(() -> {
            // La Galeria de Samsung, si esta; si no, o si su foto no se pudo abrir, el selector de Android.
            Intent any = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
            Intent[] ways = {new Intent(any).setPackage(GALLERY), new Intent(Intent.ACTION_PICK).setType("image/*").setPackage(GALLERY), any};
            for (int i = plain ? 2 : 0; i < 3; i++) try { startActivityForResult(ways[i], 1); return; } catch (RuntimeException ignored) { }
            toast("No se pueden abrir las fotos en este móvil");
        });
    }

    @Override protected void onActivityResult(int q, int r, Intent i) {
        super.onActivityResult(q, r, i);
        if (q == 1 && r == RESULT_OK && i != null && i.getData() != null) read(i.getData());
        if (q == 2 && r == RESULT_OK && i != null && i.getData() != null) pour(i.getData());
    }

    // ---- Turnos de otra app, en un archivo

    @SuppressWarnings("deprecation") private void file() {
        try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), 2); }
        catch (RuntimeException e) { toast("No se pueden abrir archivos en este móvil"); }
    }

    private void pour(Uri u) {
        new Thread(() -> {
            String s = FamiliaActivity.text(this, u);
            boolean family = s != null && Familia.read(s) != null;
            Volcado r = s == null || family ? null : Volcado.read(s);
            runOnUiThread(() -> {
                if (isFinishing()) return;
                if (family) { startActivity(new Intent(this, FamiliaActivity.class).putExtra("turnos", s)); finish(); }
                else if (FamiliaActivity.on(this)) { toast("Ese archivo no es de turnos de Descansos"); FamiliaActivity.instead(this); }
                else offer(r);
            });
        }).start();
    }

    private void offer(Volcado v) {
        if (v == null) { toast("Ese archivo no es de turnos de Descansos"); return; }
        new Ventana(this).setTitle("¿Volcar estos turnos?")
                .setMessage("Del " + LONG.format(v.days.firstKey()) + " al " + LONG.format(v.days.lastKey()) + ".\n\n" + v.days.size() + " días, " + v.plates() + " con matrícula y " + extra(v.extra())
                        + " extra.\n\nLo que apuntó tu tarjeta, lo que ya tengas escrito y los próximos turnos del cuadrante no cambian.")
                .setPositiveButton("Volcar", (d, w) -> {
                    LocalDate today = LocalDate.now();
                    t = Agenda.load(this);
                    dias = Agenda.dias(this, t);
                    v.pour(t, dias, today);
                    Agenda.save(this, t);
                    Agenda.save(this, dias);
                    month = (v.days.lastKey().isBefore(today) ? v.days.lastKey() : today).withDayOfMonth(1);
                    go(MONTHS);
                    toast("Turnos volcados. Con ‹ ves los meses de antes.");
                }).setNegativeButton("Cancelar", null).show();
    }

    private void reading() {
        title("Leyendo la foto…");
        note("Tarda unos segundos.");
        android.widget.ProgressBar p = new android.widget.ProgressBar(this);
        page.addView(p, gap(40));
    }

    private void read(Uri u) {
        go(READING);
        String name = Agenda.name(this);
        Lector.read(this, u, name, new ArrayList<>(t.services.keySet()), p -> {
            if (isFinishing() || isDestroyed() || screen != READING) return;
            plain = p == null;
            if (p == null) { fail("No se ha podido abrir la foto. Prueba con «Otra foto»: saldrá el selector de Android."); return; }
            List<Cuadrante.Week> w = p.weeks;
            if (w.isEmpty()) {
                fail(p.words < 20 ? "Casi no se lee texto en la foto. Usa la imagen original, no una foto de la pantalla."
                        : "No encuentro a «" + name + "» en ese cuadrante. Mira que el nombre esté igual y que se vean los días y las fechas.");
                return;
            }
            draft = new ArrayList<>();
            for (Cuadrante.Week x : w) for (int i = 0; i < 7; i++) {
                Turnos.Shift s = new Turnos.Shift(x.monday.plusDays(i));
                s.route = x.route; s.free = x.days[i].free; s.service = x.days[i].service;
                draft.add(t.under(s)); // lo marcado a mano no lo borra el cuadrante
            }
            fixing = false;
            go(REVIEW);
        });
    }

    private void fail(String s) {
        go(WEEKS);
        new Ventana(this).setTitle("No he podido leerlo").setMessage(s).setPositiveButton("Otra foto", (d, w) -> pick()).setNegativeButton("Cerrar", null).setNeutralButton("Cambiar nombre", (d, w) -> askName(this::show)).show();
    }

    // ---- El repaso

    private static boolean unread(Turnos.Shift s) { return !s.free && s.service.isEmpty(); }

    private void review() {
        title("¿Está bien?");
        note(fixing ? "Toca el día que quieras cambiar." : "No se guarda nada hasta que toques Guardar.");
        for (int w = 0; w + 7 <= draft.size(); w += 7) {
            LinearLayout c = card();
            c.addView(weekHead(range(draft.get(w).date), draft.get(w).route, false));
            for (int i = 0; i < 7; ) {
                Turnos.Shift s = draft.get(w + i), old = t.days.get(s.date);
                boolean changed = old != null && !s.same(old);
                int j = i + 1;
                while (j < 7 && !fixing && !changed && !unread(s) && s.was.isEmpty() && draft.get(w + j).was.isEmpty() && s.same(draft.get(w + j)) && (t.days.get(draft.get(w + j).date) == null || draft.get(w + j).same(t.days.get(draft.get(w + j).date)))) j++;
                View line = new View(this);
                line.setBackgroundColor(Estilo.c(0xFF2A313A));
                LinearLayout.LayoutParams lh = lp(-1, dp(1), 0);
                lh.topMargin = i == 0 ? dp(8) : 0;
                c.addView(line, lh);
                LinearLayout r = row();
                r.setMinimumHeight(dp(44));
                r.addView(text(j - i == 1 ? SHORT[i] : LETTER[i] + (j - i == 2 ? " y " : " a ") + LETTER[j - 1], 14, DIM, false), lp(dp(54), -2, 0));
                LinearLayout q = new LinearLayout(this);
                q.setOrientation(LinearLayout.VERTICAL);
                q.addView(text(unread(s) ? "Sin leer: tócalo" : s.title(), 16, unread(s) ? RingView.ALERT : s.free ? Marca.ink(s.mark()) : WHITE, true));
                if (!s.was.isEmpty()) q.addView(text("Lo marcaste tú. En el cuadrante: " + (s.was.startsWith("T") && s.was.length() > 1 ? s.was.substring(1) : s.was.equals("L") ? "Libre" : "sin leer"), 14, DIM, false));
                if (changed) q.addView(text("Antes: " + old.title(), 14, AMBER, false));
                r.addView(q, lp(0, -2, 1));
                if (fixing || unread(s)) {
                    r.addView(text("›", 20, LINK, true));
                    r.setOnClickListener(v -> service(s, this::show));
                }
                c.addView(r);
                i = j;
            }
            page.addView(c, gap(10));
        }
        LinearLayout b = row();
        b.addView(button(fixing ? "Listo" : "Corregir", false, () -> { fixing = !fixing; show(); }), lp(0, -2, 1));
        LinearLayout.LayoutParams p = lp(0, -2, 1.5f);
        p.setMarginStart(dp(10));
        b.addView(button("Guardar", true, () -> {
            for (Turnos.Shift s : draft) if (unread(s)) { toast("Falta el " + LONG.format(s.date) + ". Tócalo para ponerlo."); return; }
            t.merge(draft);
            Agenda.save(this, t);
            draft = null;
            go(t.missingHours(LocalDate.now()) ? HOURS : WEEKS);
        }), p);
        page.addView(b, gap(16));
    }

    // ---- Las horas

    private void hours() {
        title("Hora de salida");
        note("Toca un servicio para cambiarlo. Vale también para los próximos cuadrantes.");
        List<String> l = t.used(LocalDate.now());
        for (String s : l) {
            Turnos.Hours h = t.services.computeIfAbsent(s, k -> new Turnos.Hours());
            boolean on = s.equals(open);
            LinearLayout c = card(), r = row(), q = new LinearLayout(this);
            c.setPadding(dp(14), dp(4), dp(14), dp(4));
            r.setMinimumHeight(dp(60));
            q.setOrientation(LinearLayout.VERTICAL);
            q.addView(text(s, 16, WHITE, true));
            List<String> has = new ArrayList<>();
            if (h.saturday >= 0) has.add("Sábados a las " + hm(h.saturday));
            if (h.before) has.add("la noche anterior");
            if (h.van) has.add("furgón");
            if (!h.plate.isEmpty()) has.add("siempre " + Dias.letters(h.plate));
            if (!has.isEmpty()) q.addView(text(big(String.join(" · ", has)), 14, DIM, false));
            r.addView(q, lp(0, -2, 1));
            r.addView(text(h.normal < 0 ? "Poner" : hm(h.normal), 18, h.normal < 0 ? LINK : WHITE, true));
            if (h.normal >= 0) {
                TextView v = text("›", 22, LINK, true);
                v.setRotation(on ? -90 : 90);
                LinearLayout.LayoutParams vp = lp(-2, -2, 0);
                vp.setMarginStart(dp(12));
                r.addView(v, vp);
            }
            r.setOnClickListener(v -> {
                if (h.normal < 0) { time(-1, x -> { h.normal = x; saveHours(); }); return; }
                open = on ? "" : s;
                show();
            });
            c.addView(r);
            if (on) {
                c.addView(value("Hora de salida", hm(h.normal), LINK, () -> time(h.normal, x -> { h.normal = x; saveHours(); })));
                c.addView(value("Los sábados", h.saturday < 0 ? "Igual" : hm(h.saturday), h.saturday < 0 ? DIM : LINK, () -> saturday(h)));
                c.addView(toggle("Sale la noche anterior", "El lunes del cuadrante empieza el domingo", h.before, x -> h.before = x));
                c.addView(toggle("Con furgón", "Sin tacógrafo", h.van, x -> { h.van = x; if (dias.van(h.plate) != x) h.plate = ""; }));
                // El de siempre sale el primero al elegir y, si no se elige otro, es el que se apunta.
                c.addView(value("Vehículo de siempre", h.plate.isEmpty() ? "Cambia" : Dias.letters(h.plate), h.plate.isEmpty() ? DIM : Estilo.car(dias.van(h.plate)),
                        () -> Picker.show(this, s, h.plate, h.plate, s, true, (p, van) -> { h.plate = p; if (!p.isEmpty()) h.van = van; saveHours(); })));
            }
            page.addView(c, gap(10));
        }
        if (l.isEmpty()) note("Primero lee la foto del cuadrante.");
        page.addView(button("Listo", true, () -> { if (getIntent().getBooleanExtra("horas", false)) finish(); else go(WEEKS); }), gap(16));
    }

    private View value(String title, String now, int color, Runnable r) {
        LinearLayout o = new LinearLayout(this), l = row();
        o.setOrientation(LinearLayout.VERTICAL);
        View line = new View(this);
        line.setBackgroundColor(Estilo.c(0xFF2A313A));
        o.addView(line, lp(-1, dp(1), 0));
        l.setMinimumHeight(dp(52));
        l.addView(text(title, 15, WHITE, true), lp(0, -2, 1));
        l.addView(text(now + "  ›", 17, color, true));
        l.setOnClickListener(x -> r.run());
        o.addView(l);
        return o;
    }

    private void saturday(Turnos.Hours h) {
        Runnable other = () -> time(h.saturday < 0 ? h.normal : h.saturday, x -> { h.saturday = x; saveHours(); });
        if (h.saturday < 0) { other.run(); return; }
        new Ventana(this).setTitle("Los sábados").setItems(new String[]{"Cambiar la hora", "Igual que los demás días"}, (d, i) -> {
            if (i == 0) other.run(); else { h.saturday = -1; saveHours(); }
        }).setNegativeButton("Cancelar", null).show();
    }

    private View toggle(String title, String sub, boolean on, Consumer<Boolean> set) {
        LinearLayout o = new LinearLayout(this);
        o.setOrientation(LinearLayout.VERTICAL);
        View line = new View(this);
        line.setBackgroundColor(Estilo.c(0xFF2A313A));
        o.addView(line, lp(-1, dp(1), 0));
        LinearLayout l = row();
        l.setMinimumHeight(dp(56));
        LinearLayout q = new LinearLayout(this);
        q.setOrientation(LinearLayout.VERTICAL);
        q.addView(text(title, 15, WHITE, true));
        q.addView(text(sub, 13.5f, DIM, false));
        l.addView(q, lp(0, -2, 1));
        Estilo.Palanca s = new Estilo.Palanca(this, LINK);
        s.setChecked(on);
        s.setClickable(false);
        s.setFocusable(false);
        l.addView(s);
        l.setContentDescription(title + (on ? ", activado" : ", desactivado"));
        l.setOnClickListener(v -> { set.accept(!on); saveHours(); });
        o.addView(l);
        return o;
    }

    private void saveHours() { Agenda.save(this, t); show(); }
}
