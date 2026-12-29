package es.tacografo.descansos;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Mi cuadrante: las semanas, la lectura de la foto con su repaso y las horas de cada servicio. */
public class CuadranteActivity extends Activity {
    static final Locale ES = new Locale("es");
    private static final String[] SHORT = {"Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"}, LETTER = {"L", "M", "X", "J", "V", "S", "D"};
    private static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES), MONTH = DateTimeFormatter.ofPattern("d MMM", ES);
    private static final int WHITE = 0xFFFFFFFF, DIM = RingView.DIM, LINK = RingView.COLORS[Engine.AVAIL], GREEN = RingView.COLORS[Engine.REST],
            AMBER = RingView.COLORS[Engine.WORK], DARK = 0xFF101418, CARD = 0xFF171C22, ITEM = 0xFF20262D;
    private static final int WEEKS = 0, READING = 1, REVIEW = 2, HOURS = 3;

    private LinearLayout page;
    private ScrollView scroll;
    private Turnos t;
    private int screen = WEEKS;
    private List<Turnos.Shift> draft;
    private boolean fixing;

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private static LinearLayout.LayoutParams lp(int w, int h, float weight) { return new LinearLayout.LayoutParams(w, h, weight); }

    private LinearLayout.LayoutParams gap(int top) {
        LinearLayout.LayoutParams p = lp(-1, -2, 0);
        p.topMargin = dp(top);
        return p;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(s); v.setTextSize(size); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private GradientDrawable box(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radius));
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
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(14), dp(16), dp(32));
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF0F1317);
        scroll.addView(page);
        setContentView(scroll);
        if (getIntent().getBooleanExtra("horas", false)) screen = HOURS;
        show();
        if (b == null) shared(getIntent());
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); shared(i); }

    /** La foto compartida desde otra app, como WhatsApp. No se guarda nada sin repasarlo antes. */
    @SuppressWarnings("deprecation") private void shared(Intent i) {
        if (!Intent.ACTION_SEND.equals(i.getAction())) return;
        android.os.Parcelable u = i.getParcelableExtra(Intent.EXTRA_STREAM);
        if (u instanceof Uri && "content".equals(((Uri) u).getScheme())) withName(() -> read((Uri) u));
    }

    @Override protected void onResume() { super.onResume(); if (screen == WEEKS) show(); }

    @SuppressWarnings("deprecation") @Override public void onBackPressed() {
        if (screen == WEEKS || getIntent().getBooleanExtra("horas", false)) { super.onBackPressed(); return; }
        if (screen == REVIEW) new AlertDialog.Builder(this).setTitle("¿Salir sin guardar?").setPositiveButton("Salir", (d, w) -> go(WEEKS)).setNegativeButton("Seguir", null).show();
        else go(WEEKS);
    }

    private void go(int s) { screen = s; show(); scroll.scrollTo(0, 0); }

    private void show() {
        t = Agenda.load(this);
        page.removeAllViews();
        if (screen == WEEKS) weeks();
        else if (screen == READING) reading();
        else if (screen == REVIEW) review();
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
        title("Mi cuadrante");
        LocalDate today = LocalDate.now(), m = Turnos.monday(today);
        if (t.days.isEmpty()) {
            note("Dale la foto del cuadrante y la app busca tu nombre, apunta tus servicios y tus días libres, y pone sola la próxima salida.");
            page.addView(button("Leer una foto", true, this::pick), gap(18));
            TextView v = text("También puedes compartirla desde WhatsApp: Compartir → Descansos. Se lee en el móvil, sin subirla a ningún sitio.", 14, DIM, false);
            v.setPadding(0, dp(12), 0, dp(6));
            page.addView(v);
            nameRow();
            return;
        }
        if (t.missingHours(today)) {
            TextView v = text("Faltan horas de salida. Tócalo para ponerlas.", 15, AMBER, true);
            v.setPadding(dp(14), dp(12), dp(14), dp(12));
            v.setBackground(box(0x24F2C14E, 14));
            v.setOnClickListener(x -> go(HOURS));
            page.addView(v, gap(4));
        }
        for (int w = 0; w < 5; w++) {
            LocalDate mon = m.plusWeeks(w);
            LinearLayout c = card();
            if (w == 0) ((GradientDrawable) c.getBackground()).setStroke(dp(2), LINK);
            String route = "";
            boolean expected = true;
            Turnos.Shift[] s = new Turnos.Shift[7];
            for (int i = 0; i < 7; i++) {
                s[i] = t.on(mon.plusDays(i));
                if (s[i] != null) { route = s[i].route; expected &= s[i].expected; }
            }
            c.addView(weekHead(range(mon), route, expected && !route.isEmpty()));
            LinearLayout r = new LinearLayout(this);
            for (int i = 0; i < 7; i++) {
                LocalDate d = mon.plusDays(i);
                TextView v = text(LETTER[i] + "\n" + d.getDayOfMonth(), 15, WHITE, true);
                boolean free = s[i] != null && s[i].free, sure = s[i] != null && !s[i].expected;
                v.setGravity(Gravity.CENTER);
                v.setTextColor(free && sure ? DARK : s[i] == null ? DIM : WHITE);
                GradientDrawable g = box(free ? sure ? GREEN : GREEN & 0xFFFFFF | 0x55000000 : sure ? 0xFF2F3740 : ITEM, 10);
                if (d.equals(today)) g.setStroke(dp(2), LINK);
                v.setBackground(g);
                v.setContentDescription(LONG.format(d) + ": " + (s[i] == null ? "sin datos" : s[i].title()));
                Turnos.Shift now = s[i];
                v.setOnClickListener(x -> edit(d, now));
                LinearLayout.LayoutParams p = lp(0, dp(48), 1);
                if (i > 0) p.setMarginStart(dp(5));
                r.addView(v, p);
            }
            c.addView(r, gap(9));
            page.addView(c, gap(9));
        }
        LinearLayout l = row();
        for (int i = 0; i < 2; i++) {
            View k = new View(this);
            k.setBackground(box(i == 0 ? GREEN : 0xFF2F3740, 5));
            l.addView(k, lp(dp(16), dp(16), 0));
            TextView v = text(i == 0 ? "Libre" : "Trabajo", 14, DIM, false);
            v.setPadding(dp(7), 0, dp(16), 0);
            l.addView(v);
        }
        l.addView(text("Toca un día para verlo", 14, DIM, false));
        page.addView(l, gap(12));
        page.addView(button("Leer otra foto", true, this::pick), gap(16));
        page.addView(link("Hora de salida de cada servicio", () -> go(HOURS)), gap(6));
        android.appwidget.AppWidgetManager wm = android.appwidget.AppWidgetManager.getInstance(this);
        android.content.ComponentName wc = new android.content.ComponentName(this, Widget.class);
        if (wm != null && wm.isRequestPinAppWidgetSupported() && wm.getAppWidgetIds(wc).length == 0)
            page.addView(link("Poner el widget en la pantalla de inicio", () -> wm.requestPinAppWidget(wc, null, null)));
        nameRow();
        page.addView(link("Quitar el cuadrante", () -> new AlertDialog.Builder(this).setTitle("¿Quitar el cuadrante?")
                .setMessage("Se borran los días guardados. Las horas de cada servicio se quedan.")
                .setPositiveButton("Quitar", (d, w) -> { t.days.clear(); Agenda.save(this, t); show(); }).setNegativeButton("Cancelar", null).show()));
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
        LinearLayout l = new LinearLayout(this);
        l.setPadding(dp(22), dp(8), dp(22), 0);
        l.addView(e, lp(-1, -2, 0));
        new AlertDialog.Builder(this).setTitle(title).setView(l).setPositiveButton("Guardar", (d, w) -> {
            String s = e.getText().toString().replaceAll("[|\\n]", " ").trim();
            if (!s.isEmpty()) done.accept(s);
        }).setNegativeButton("Cancelar", null).show();
    }

    private String hm(int m) { return String.format(Locale.ROOT, "%02d:%02d", m / 60, m % 60); }

    private void time(int now, java.util.function.IntConsumer done) {
        int m = now < 0 ? 6 * 60 : now;
        new TimePickerDialog(this, (v, h, x) -> done.accept(h * 60 + x), m / 60, m % 60, true).show();
    }

    /** Un dia suelto: cambiar el servicio, librar o salir a otra hora. */
    private void edit(LocalDate d, Turnos.Shift now) {
        Turnos.Shift s = new Turnos.Shift(d);
        if (now != null) { s.route = now.route; s.free = now.free; s.service = now.service; s.minute = now.minute; s.van = now.van; }
        int m = t.minute(s);
        List<String> n = new ArrayList<>();
        List<Runnable> r = new ArrayList<>();
        n.add(now == null || s.service.isEmpty() && !s.free ? "Poner el servicio" : "Cambiar el servicio");
        r.add(() -> service(s, () -> keep(s)));
        if (!s.free) { n.add("Marcar libre"); r.add(() -> { s.free = true; s.service = ""; s.minute = -1; s.van = -1; keep(s); }); }
        if (!s.free && !s.service.isEmpty()) { n.add("Salir a otra hora solo este día"); r.add(() -> time(m, x -> { s.minute = x; keep(s); })); }
        if (!s.free && !s.service.isEmpty()) { boolean v = t.van(s); n.add(v ? "Ese día voy con camión" : "Ese día voy con furgón"); r.add(() -> { s.van = v ? 0 : 1; keep(s); }); }
        if (s.minute >= 0) { n.add("Volver a la hora de siempre"); r.add(() -> { s.minute = -1; keep(s); }); }
        String day = LONG.format(d), what = now == null ? "Sin datos" : s.title() + (s.free ? "" : m < 0 ? " · sin hora" : " · " + hm(m) + (t.before(s) ? " de la noche anterior" : "")) + (t.van(s) ? " · furgón" : "") + (now.expected ? " · previsto" : "");
        new AlertDialog.Builder(this).setTitle(day.substring(0, 1).toUpperCase(ES) + day.substring(1) + "\n" + what)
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
        List<String> n = new ArrayList<>();
        n.add("Libre");
        for (String x : t.services.keySet()) if (!n.contains(x)) n.add(x);
        if (draft != null) for (Turnos.Shift x : draft) if (!x.free && !x.service.isEmpty() && !n.contains(x.service)) n.add(x.service);
        n.add("Otro…");
        new AlertDialog.Builder(this).setTitle("¿Qué te toca?").setItems(n.toArray(new String[0]), (d, i) -> {
            if (i == n.size() - 1) { other(s, done); return; }
            s.free = i == 0; s.service = i == 0 ? "" : n.get(i); s.minute = -1;
            done.run();
        }).show();
    }

    /** Al corregir un nombre mal leido, se corrige de una vez en todos los dias que lo llevan. */
    private void other(Turnos.Shift s, Runnable done) {
        String old = s.service;
        ask("Otro servicio", "Nombre del servicio", old, x -> {
            s.free = false; s.service = x; s.minute = -1;
            List<Turnos.Shift> l = new ArrayList<>();
            if (draft != null && !old.isEmpty()) for (Turnos.Shift q : draft) if (!q.free && q.service.equals(old)) l.add(q);
            if (l.isEmpty()) { done.run(); return; }
            new AlertDialog.Builder(this).setTitle("¿Cambiarlo también en los demás?").setMessage("«" + old + "» sale en otros " + l.size() + (l.size() == 1 ? " día." : " días."))
                    .setPositiveButton("En todos", (d, w) -> { for (Turnos.Shift q : l) q.service = x; done.run(); }).setNegativeButton("Solo este", (d, w) -> done.run()).setOnCancelListener(d -> done.run()).show();
        });
    }

    // ---- La foto

    private void pick() {
        withName(() -> {
            try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), 1); }
            catch (RuntimeException e) { toast("No se pueden abrir las fotos en este móvil"); }
        });
    }

    @Override protected void onActivityResult(int q, int r, Intent i) {
        super.onActivityResult(q, r, i);
        if (q == 1 && r == RESULT_OK && i != null && i.getData() != null) read(i.getData());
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
            if (p == null) { fail("No se ha podido abrir la foto."); return; }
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
                draft.add(s);
            }
            fixing = false;
            go(REVIEW);
        });
    }

    private void fail(String s) {
        go(WEEKS);
        new AlertDialog.Builder(this).setTitle("No he podido leerlo").setMessage(s).setPositiveButton("Otra foto", (d, w) -> pick()).setNegativeButton("Cerrar", null).setNeutralButton("Cambiar nombre", (d, w) -> askName(this::show)).show();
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
                while (!fixing && !changed && !unread(s) && j < 7 && s.same(draft.get(w + j)) && (t.days.get(draft.get(w + j).date) == null || draft.get(w + j).same(t.days.get(draft.get(w + j).date)))) j++;
                View line = new View(this);
                line.setBackgroundColor(0xFF2A313A);
                LinearLayout.LayoutParams lh = lp(-1, dp(1), 0);
                lh.topMargin = i == 0 ? dp(8) : 0;
                c.addView(line, lh);
                LinearLayout r = row();
                r.setMinimumHeight(dp(44));
                r.addView(text(j - i == 1 ? SHORT[i] : LETTER[i] + (j - i == 2 ? " y " : " a ") + LETTER[j - 1], 14, DIM, false), lp(dp(54), -2, 0));
                LinearLayout q = new LinearLayout(this);
                q.setOrientation(LinearLayout.VERTICAL);
                q.addView(text(unread(s) ? "Sin leer: tócalo" : s.title(), 16, unread(s) ? RingView.ALERT : s.free ? GREEN : WHITE, true));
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
        note("Una vez por servicio. Valen también para los próximos cuadrantes.");
        List<String> l = t.used(LocalDate.now());
        for (String s : l) {
            Turnos.Hours h = t.services.computeIfAbsent(s, k -> new Turnos.Hours());
            LinearLayout c = card();
            c.setPadding(dp(14), dp(4), dp(14), dp(6));
            LinearLayout r = row();
            r.setMinimumHeight(dp(56));
            LinearLayout q = new LinearLayout(this);
            q.setOrientation(LinearLayout.VERTICAL);
            q.addView(text(s, 16, WHITE, true));
            if (h.saturday >= 0) q.addView(text("Sábados a las " + hm(h.saturday), 14, DIM, false));
            r.addView(q, lp(0, -2, 1));
            r.addView(text(h.normal < 0 ? "Poner" : hm(h.normal), 18, h.normal < 0 ? LINK : WHITE, true));
            r.setOnClickListener(v -> {
                if (h.normal < 0) time(-1, x -> { h.normal = x; saveHours(); });
                else hoursOf(s, h);
            });
            c.addView(r);
            c.addView(toggle("Sale la noche anterior", "El lunes del cuadrante empieza el domingo", h.before, on -> h.before = on));
            c.addView(toggle("Con furgón", "Sin tacógrafo", h.van, on -> h.van = on));
            page.addView(c, gap(10));
        }
        if (l.isEmpty()) note("Primero lee la foto del cuadrante.");
        TextView v = text("Si los sábados sale a otra hora, toca el servicio otra vez y ponla.", 14, DIM, false);
        page.addView(v, gap(12));
        page.addView(button("Listo", true, () -> { if (getIntent().getBooleanExtra("horas", false)) finish(); else go(WEEKS); }), gap(16));
    }

    private View toggle(String title, String sub, boolean on, Consumer<Boolean> set) {
        LinearLayout o = new LinearLayout(this);
        o.setOrientation(LinearLayout.VERTICAL);
        View line = new View(this);
        line.setBackgroundColor(0xFF2A313A);
        o.addView(line, lp(-1, dp(1), 0));
        LinearLayout l = row();
        l.setMinimumHeight(dp(56));
        LinearLayout q = new LinearLayout(this);
        q.setOrientation(LinearLayout.VERTICAL);
        q.addView(text(title, 15, WHITE, true));
        q.addView(text(sub, 13.5f, DIM, false));
        l.addView(q, lp(0, -2, 1));
        android.widget.Switch s = new android.widget.Switch(this);
        s.setChecked(on);
        s.setClickable(false);
        s.setFocusable(false);
        int[][] st = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new android.content.res.ColorStateList(st, new int[]{WHITE, DIM}));
        s.setTrackTintList(new android.content.res.ColorStateList(st, new int[]{LINK, 0xFF3A424C}));
        l.addView(s);
        l.setContentDescription(title + (on ? ", activado" : ", desactivado"));
        l.setOnClickListener(v -> { set.accept(!on); saveHours(); });
        o.addView(l);
        return o;
    }

    private void saveHours() { Agenda.save(this, t); show(); }

    private void hoursOf(String s, Turnos.Hours h) {
        List<String> n = new ArrayList<>();
        n.add("Todos los días: " + hm(h.normal));
        n.add("Sábados: " + (h.saturday < 0 ? "igual" : hm(h.saturday)));
        if (h.saturday >= 0) n.add("Sábados, igual que los demás");
        new AlertDialog.Builder(this).setTitle(s).setItems(n.toArray(new String[0]), (d, i) -> {
            if (i == 0) time(h.normal, x -> { h.normal = x; saveHours(); });
            else if (i == 1) time(h.saturday < 0 ? h.normal : h.saturday, x -> { h.saturday = x; saveHours(); });
            else { h.saturday = -1; saveHours(); }
        }).setNegativeButton("Cerrar", null).show();
    }
}
