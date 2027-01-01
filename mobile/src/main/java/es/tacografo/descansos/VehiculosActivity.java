package es.tacografo.descansos;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/** Mis vehiculos: la lista y, al tocar uno, su ficha para cambiarlo o quitarlo. */
public class VehiculosActivity extends Activity {
    private static final int WHITE = 0xFFFFFFFF, DIM = RingView.DIM, LINK = Estilo.LINK, AMBER = RingView.COLORS[Engine.WORK], RED = 0xFFFF7A7A,
            CARD = 0xFF171C22, ITEM = 0xFF20262D, DARK = 0xFF101418;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", new Locale("es"));
    private LinearLayout page;
    private ScrollView scroll;
    private Turnos t;
    private Dias dias;
    // La ficha abierta. edit: null, la lista; "", uno nuevo.
    private String edit, typed;
    private boolean van;
    private final Set<String> usual = new TreeSet<>();
    private EditText plate;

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

    private TextView button(String s, int color, int back, Runnable r) {
        TextView v = text(s, 17, color, true);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(54));
        v.setBackground(box(back, 14));
        v.setOnClickListener(x -> r.run());
        return v;
    }

    private void title(String s) {
        TextView v = text(s, 26, WHITE, true);
        v.setPadding(0, dp(6), 0, dp(6));
        page.addView(v);
    }

    private void label(String s) { page.addView(text(s, 14, DIM, false), gap(18)); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Estilo.load(this);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(14), dp(16), dp(32));
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(Estilo.c(0xFF0F1317));
        scroll.addView(page);
        LinearLayout root = new LinearLayout(this), bar = Nav.bar(this, this::tab);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Estilo.c(0xFF0F1317));
        root.addView(scroll, lp(-1, 0, 1));
        root.addView(bar, lp(-1, -2, 0));
        Nav.select(bar, Nav.MORE);
        setContentView(root);
        list();
    }

    private void tab(int n) {
        Paso.leave(scroll, Nav.MORE);
        if (n == Nav.SHIFTS) startActivity(new Intent(this, CuadranteActivity.class).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
        else startActivity(new Intent(this, HoyActivity.class).putExtra("tab", n).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        finish();
    }

    @SuppressWarnings("deprecation") @Override public void onBackPressed() { if (edit == null) super.onBackPressed(); else list(); }

    private void start() {
        t = Agenda.load(this);
        dias = Agenda.dias(this, t);
        page.removeAllViews();
        scroll.scrollTo(0, 0);
    }

    private void list() {
        edit = null;
        start();
        title("Mis vehículos");
        LocalDate today = LocalDate.now();
        List<Dias.Vehicle> l = dias.list(today);
        page.addView(text(l.isEmpty() ? "Añade tus camiones y furgones una vez y luego los eliges con un toque. Al leer la tarjeta, los camiones salen solos."
                : "Toca uno para cambiarlo o quitarlo.", 15, DIM, false));
        for (Dias.Vehicle v : l) {
            LinearLayout r = new LinearLayout(this), q = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(16), dp(12), dp(16), dp(12));
            r.setMinimumHeight(dp(76));
            r.setBackground(box(CARD, 16));
            q.setOrientation(LinearLayout.VERTICAL);
            q.addView(text(Picker.name(v.plate), 23, WHITE, true));
            List<String> s = usualOf(v.plate);
            String sub = !s.isEmpty() ? "El de siempre en " + String.join(" y ", s) : Dias.same(v.plate, dias.known(today)) ? "El último día, hoy" : v.last == null ? "" : "El último día, " + DAY.format(v.last).replace(".", "");
            if (!sub.isEmpty()) q.addView(text(sub, 14, DIM, false));
            r.addView(q, lp(0, -2, 1));
            TextView k = text(v.van ? "Furgón" : "Camión", 14, Estilo.car(v.van), true);
            k.setPadding(dp(10), dp(5), dp(10), dp(5));
            k.setBackground(box(Estilo.c(Estilo.car(v.van)) & 0xFFFFFF | 0x24000000, 10));
            r.addView(k);
            TextView go = text("›", 22, LINK, true);
            go.setPadding(dp(10), 0, 0, 0);
            r.addView(go);
            r.setContentDescription("Editar " + v.plate);
            r.setOnClickListener(x -> open(v.plate, v.van));
            page.addView(r, gap(10));
        }
        page.addView(button("Añadir vehículo", DARK, LINK, () -> open("", false)), gap(18));
        bluetooth(today);
    }

    // ---- Reconocer el vehiculo por el nombre de su Bluetooth

    private void bluetooth(LocalDate today) {
        boolean on = Coche.on(this);
        LinearLayout c = new LinearLayout(this), r = new LinearLayout(this), q = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(10), dp(16), dp(12));
        c.setBackground(box(CARD, 16));
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(60));
        q.setOrientation(LinearLayout.VERTICAL);
        q.addView(text("Reconocer por Bluetooth", 17, WHITE, true));
        q.addView(text(on ? "Se apunta solo cuando llevas un minuto conectado." : "Lee la matrícula en el nombre que le has puesto.", 14, DIM, false));
        r.addView(q, lp(0, -2, 1));
        Estilo.Palanca s = new Estilo.Palanca(this, LINK);
        s.setChecked(on);
        s.setClickable(false);
        s.setFocusable(false);
        r.addView(s);
        r.setContentDescription("Reconocer por Bluetooth" + (on ? ", activado" : ", desactivado"));
        r.setOnClickListener(v -> {
            if (on) { Coche.set(this, false); list(); }
            else if (Coche.allowed(this)) turnOn();
            else requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT}, 7);
        });
        c.addView(r);
        if (on) {
            String w = Coche.word(this);
            TextView v = text("Palabra de la empresa: " + (w.isEmpty() ? "poner" : w) + "  ›", 16, LINK, true);
            v.setGravity(Gravity.CENTER_VERTICAL);
            v.setMinHeight(dp(48));
            v.setOnClickListener(x -> word());
            c.addView(v);
            v = text("Si cambias de vehículo: " + (Coche.alone(this) ? "cambiar y avisar" : "preguntarme") + "  ›", 16, LINK, true);
            v.setGravity(Gravity.CENTER_VERTICAL);
            v.setMinHeight(dp(48));
            v.setOnClickListener(x -> new Ventana(this).setTitle("Si te conectas a otro con la jornada empezada")
                    .setSingleChoiceItems(new String[]{"Preguntarme", "Cambiar y avisar, con botón para deshacer"}, Coche.alone(this) ? 1 : 0, (d, i) -> { Coche.alone(this, i == 1); d.dismiss(); list(); scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN)); })
                    .setNegativeButton("Cancelar", null).show());
            c.addView(v);
            int n = 0;
            for (String name : Coche.saved(this)) {
                String p = dias.heard(name, w, today);
                if (p == null) continue;
                n++;
                boolean known = dias.has(p);
                c.addView(text(name + "  →  " + (p.isEmpty() ? "sin matrícula, te preguntará" : (known ? dias.van(p) ? "furgón " : "camión " : "") + Dias.letters(p)), 15, p.isEmpty() ? AMBER : 0xFFC9D1DA, false), gap(6));
            }
            if (n == 0) c.addView(text("Aún no hay ningún Bluetooth guardado en el móvil que reconozca.", 14, DIM, false), gap(4));
        }
        page.addView(c, gap(22));
    }

    private void turnOn() {
        Coche.set(this, true);
        list();
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        if (Coche.word(this).isEmpty()) word();
    }

    private void word() {
        EditText e = new EditText(this);
        e.setText(Coche.word(this));
        e.setSingleLine(true);
        e.setHint("Por ejemplo, el nombre de la empresa");
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        new Ventana(this).setTitle("Palabra de la empresa").setMessage("La que pones en el nombre del Bluetooth de sus vehículos. Se queda en tu móvil.").setView(e)
                .setPositiveButton("Guardar", (d, w) -> { Coche.word(this, e.getText().toString()); list(); scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN)); })
                .setNegativeButton("Cancelar", null).show();
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        if (c != 7) return;
        if (Coche.allowed(this)) turnOn(); else toast("Sin ese permiso no se puede leer el nombre del Bluetooth");
    }

    private List<String> usualOf(String p) {
        List<String> l = new ArrayList<>();
        for (String s : t.used(LocalDate.now())) if (Dias.same(t.services.get(s).plate, p)) l.add(s);
        return l;
    }

    private void open(String p, boolean v) {
        edit = typed = p; van = v;
        usual.clear();
        if (!p.isEmpty()) usual.addAll(usualOf(p));
        form();
    }

    private void form() {
        if (plate != null && page.indexOfChild(plate) >= 0) typed = plate.getText().toString();
        start();
        boolean fresh = edit.isEmpty(), fixed = !fresh && dias.fromCard(edit) && !Dias.digits(edit).isEmpty();
        title(fresh ? "Añadir vehículo" : "Editar vehículo");
        label("Matrícula");
        plate = null;
        if (fixed) {
            page.addView(text(Picker.name(edit), 28, WHITE, true), gap(4));
            page.addView(text("La apuntó el tacógrafo en tu tarjeta.", 14, DIM, false), gap(2));
        } else {
            plate = new EditText(this);
            plate.setText(typed);
            plate.setTextSize(22); plate.setTextColor(WHITE); Estilo.bold(plate);
            plate.setHint("Las letras o entera"); plate.setHintTextColor(0xFF7B858F);
            plate.setSingleLine(true);
            plate.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            plate.setFilters(new InputFilter[]{new InputFilter.LengthFilter(14)});
            plate.setPadding(dp(14), dp(12), dp(14), dp(12));
            plate.setBackground(box(ITEM, 14));
            page.addView(plate, gap(6));
        }
        label("Tipo");
        LinearLayout l = new LinearLayout(this);
        l.setPadding(dp(4), dp(4), dp(4), dp(4));
        l.setBackground(box(0xFF1E242B, 14));
        for (int i = 0; i < 2; i++) {
            boolean f = i == 1, on = van == f;
            TextView v = text(f ? "Furgón" : "Camión", 16, on ? DARK : DIM, true);
            v.setGravity(Gravity.CENTER);
            if (on) v.setBackground(box(Estilo.car(f), 11));
            v.setSelected(on);
            v.setOnClickListener(x -> { if (van != f) { van = f; form(); } });
            l.addView(v, lp(0, dp(46), 1));
        }
        page.addView(l, gap(6));
        page.addView(text(van ? "Sin tacógrafo: lo que conduzcas cuenta como otros trabajos." : "Con tacógrafo.", 14, DIM, false), gap(6));
        List<String> all = t.used(LocalDate.now());
        if (!all.isEmpty()) {
            label("El de siempre en");
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setPadding(dp(14), dp(2), dp(14), dp(2));
            c.setBackground(box(CARD, 16));
            for (String s : all) {
                boolean on = usual.contains(s);
                String other = t.services.get(s).plate;
                if (c.getChildCount() > 0) {
                    View line = new View(this);
                    line.setBackgroundColor(Estilo.c(0xFF2A313A));
                    c.addView(line, lp(-1, dp(1), 0));
                }
                LinearLayout r = new LinearLayout(this);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setMinimumHeight(dp(54));
                r.addView(text(s, 16, WHITE, on), lp(0, -2, 1));
                r.addView(on ? text("✓", 20, LINK, true) : text(other.isEmpty() || Dias.same(other, edit) ? "" : Dias.letters(other), 15, DIM, false));
                r.setContentDescription(s + (on ? ", activado" : ", desactivado"));
                r.setOnClickListener(x -> { if (!usual.remove(s)) usual.add(s); int y = scroll.getScrollY(); form(); scroll.post(() -> scroll.scrollTo(0, y)); });
                c.addView(r);
            }
            page.addView(c, gap(6));
        }
        page.addView(button("Guardar", DARK, LINK, this::save), gap(20));
        if (!fresh) page.addView(button("Quitar de la lista", RED, 0xFF262C34, this::ask), gap(10));
    }

    private void save() {
        String p = plate == null ? edit : Dias.plate(plate.getText().toString());
        if (p.isEmpty()) { toast("Escribe al menos las letras"); return; }
        dias.edit(edit, p, van, usual, t, LocalDate.now());
        Agenda.save(this, t);
        Agenda.save(this, dias);
        list();
    }

    private void ask() {
        new Ventana(this).setTitle("¿Quitar " + Dias.letters(edit) + "?").setMessage("Los días que ya lo llevan apuntado se quedan como están.")
                .setPositiveButton("Quitar", (d, w) -> {
                    dias.drop(edit, t);
                    Agenda.save(this, t);
                    Agenda.save(this, dias);
                    list();
                }).setNegativeButton("Cancelar", null).show();
    }
}
