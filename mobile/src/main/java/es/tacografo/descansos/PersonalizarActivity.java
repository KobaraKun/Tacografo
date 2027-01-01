package es.tacografo.descansos;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;

/** Mas › Personalizar: el color de la app y de los turnos, el fondo, las esquinas y que sale en Hoy. Todo se ve al tocarlo. */
public class PersonalizarActivity extends Activity {
    private static final int WHITE = 0xFFFFFFFF, DIM = RingView.DIM, DARK = 0xFF101418, CARD = 0xFF171C22;
    private static final String[] KEYS = {"estiloColor", "estiloFondo", "estiloEsquinas", "estiloHora", "estiloLetra", "estiloTarjetas", "estiloWidget", "estiloFilas", "estiloAbrir", "estiloPaso", "estiloBarra", "estiloBarraColor", "estiloOculto", "estiloTurnos", "estiloCortos", "estiloCamion", "estiloFurgon", "estiloNoche", "estiloNocheDe", "estiloNocheA", "estiloReloj"};
    private static final String[][] PARTS = {{"salida", "Próxima salida", "A qué hora sales y cuánto habrás descansado"}, {"cuentas", "Conducción y descanso", "Las dos tarjetas con lo que llevas"},
            {"largo", "Descanso largo", "El interruptor de los avisos sin sonido"}, {"equipo", "En equipo", "Con otro conductor a bordo"}, {"vacaciones", "Vacaciones", "Los días que faltan, cuando las tengas marcadas"}},
            CAB = {{"cabina", "Modo cabina", "Al marcar Conducción, el velocímetro y los botones en grande"}},
            MORE = {{"compensa", "Compensación", "En Semana: lo que debes y hasta cuándo"}, {"extras", "Horas extra", "En el mes: por turno, por semanas y el total"}, {"mes", "Resumen del mes", "En Turnos, al ver el mes entero"}, {"posible", "Turno posible", "En las semanas previstas, lo que suele tocarte"},
                {"festivos", "Festivos en rojo", "Solo el número: no cambia tu turno"}},
            TELL = {{"jornada", "Resumen de la jornada", "Un aviso sin sonido con una hora de descanso"}, {"cuadrante", "Cuadrante nuevo", "Un aviso cuando el tuyo se acaba"}, {"compara", "Lo que se te escapa", "Al leer la tarjeta, dónde no coincide con lo que marcaste"}};
    private LinearLayout page;
    private ScrollView scroll;

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private static LinearLayout.LayoutParams lp(int w, int h, float weight) { return new LinearLayout.LayoutParams(w, h, weight); }
    private LinearLayout.LayoutParams gap(int top) { LinearLayout.LayoutParams p = lp(-1, -2, 0); p.topMargin = dp(top); return p; }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(s); v.setTextSize(Estilo.s(size)); v.setTextColor(Estilo.c(color));
        if (bold) Estilo.bold(v);
        return v;
    }

    private GradientDrawable box(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Estilo.c(color)); g.setCornerRadius(dp(Estilo.r(radius)));
        return g;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Estilo.load(this);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(14), dp(16), dp(32));
        scroll = new ScrollView(this);
        scroll.addView(page);
        show();
    }

    /** Se vuelve a dibujar entera, sin moverse del sitio. */
    private void show() {
        int at = scroll.getScrollY();
        LinearLayout root = new LinearLayout(this), bar = Nav.bar(this, this::tab);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Estilo.c(0xFF0F1317));
        Nav.place(this, root, scroll, bar);
        Nav.select(bar, Nav.MORE);
        setContentView(root);
        page.removeAllViews();
        fill();
        scroll.post(() -> scroll.scrollTo(0, at));
    }

    private void tab(int n) {
        Paso.leave(scroll, Nav.MORE);
        if (n == Nav.SHIFTS) startActivity(new Intent(this, CuadranteActivity.class).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
        else startActivity(new Intent(this, HoyActivity.class).putExtra("tab", n).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        finish();
    }

    private void changed() {
        Estilo.load(this);
        Estilo.turn++;
        Widget.update(this);
        Sync.settings(this);
        Noche.paint(this);
        show();
    }

    private void put(String key, int n) { Estilo.prefs(this).edit().putInt(key, n).commit(); changed(); }

    private LinearLayout card(String title) {
        TextView t = text(title, 14, DIM, true);
        t.setPadding(dp(4), dp(18), 0, dp(7));
        page.addView(t);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16), dp(14), dp(16), dp(14));
        l.setBackground(box(CARD, 16));
        page.addView(l, lp(-1, -2, 0));
        return l;
    }

    private View line() {
        View v = new View(this);
        v.setBackgroundColor(Estilo.c(0xFF2A313A));
        return v;
    }

    private void fill() {
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView go = text("‹", 30, WHITE, true);
        go.setGravity(Gravity.CENTER);
        go.setPadding(0, 0, dp(2), dp(4));
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(Estilo.c(0xFF262C34));
        go.setBackground(g);
        go.setContentDescription("Volver");
        go.setOnClickListener(x -> finish());
        head.addView(go, lp(dp(44), dp(44), 0));
        TextView t = text("Personalizar", 24, WHITE, true);
        t.setPadding(dp(14), 0, 0, 0);
        head.addView(t);
        page.addView(head);

        LinearLayout l = card("De una vez"), r = new LinearLayout(this);
        boolean mine = false;
        for (String k : KEYS) mine |= Estilo.prefs(this).contains(k);
        r.addView(choice("Como siempre", !mine, () -> { SharedPreferences.Editor e = Estilo.prefs(this).edit(); for (String k : KEYS) e.remove(k); e.commit(); changed(); }), lp(0, dp(48), 1));
        LinearLayout.LayoutParams p = lp(0, dp(48), 1);
        p.setMarginStart(dp(9));
        r.addView(choice("Como Samsung", Estilo.accent == 1 && Estilo.back == 1 && Estilo.corners == 2 && Estilo.rows == 1, () -> {
            Estilo.prefs(this).edit().putInt("estiloColor", 1).putInt("estiloFondo", 1).putInt("estiloEsquinas", 2).putInt("estiloHora", 0).putInt("estiloFilas", 1).commit();
            changed();
        }), p);
        l.addView(r);

        l = card("Color de la app");
        r = new LinearLayout(this);
        r.addView(text("Botones, enlaces y marcas", 15, DIM, false), lp(0, -2, 1));
        r.addView(text(Estilo.NAMES[Estilo.accent], 15, WHITE, true));
        l.addView(r);
        l.addView(dots(Estilo.APP, Estilo.NAMES, Estilo.accent, 9, n -> put("estiloColor", n)), gap(12));

        segments(card("Fondo"), Estilo.BACK, Estilo.back, "estiloFondo");
        segments(card("Esquinas"), Estilo.CORNERS, Estilo.corners, "estiloEsquinas");
        l = card("Letra");
        segments(l, Estilo.LETTER, Estilo.letter, "estiloLetra");
        l.addView(new View(this), lp(-1, dp(9), 0));
        segments(l, Estilo.ROWS, Estilo.rows, "estiloFilas");
        l = card("Poner la hora");
        segments(l, Estilo.HOURS, Estilo.hours, "estiloHora");
        TextView v = text("Probar", 16, Estilo.LINK, true);
        v.setGravity(Gravity.CENTER);
        v.setPadding(0, dp(14), 0, 0);
        v.setOnClickListener(x -> Hora.pick(this, "Prueba", 8 * 60, false, m -> { }));
        l.addView(v);

        l = card("Al abrir la app");
        segments(l, Estilo.OPEN, Estilo.prefs(this).getInt("estiloAbrir", 0), "estiloAbrir");
        v = text("Según el día: Hoy si trabajas y Turnos si libras.", 14, DIM, false);
        v.setPadding(0, dp(10), 0, 0);
        l.addView(v);

        l = card("Barra de abajo");
        segments(l, Estilo.BAR, Nav.look(this), "estiloBarra");
        int tone = Nav.chosen(this);
        l.addView(choice("Automático", tone == Nav.AUTO, () -> put("estiloBarraColor", Nav.AUTO)), new LinearLayout.LayoutParams(-1, dp(46)) {{ topMargin = dp(12); }});
        String[] tones = new String[Estilo.APP.length];
        for (int i = 0; i < tones.length; i++) tones[i] = "Barra " + Estilo.NAMES[i].toLowerCase();
        l.addView(dots(Estilo.APP, tones, tone, 9, n -> put("estiloBarraColor", n)), gap(12));
        v = text("En Automático va con lo que estés haciendo: naranja al conducir, verde al descansar… y rojo si te pasas.", 14, DIM, false);
        v.setPadding(0, dp(10), 0, 0);
        l.addView(v);

        l = card("Al cambiar de pestaña");
        segments(l, Estilo.MOVE, Estilo.prefs(this).getInt("estiloPaso", 0), "estiloPaso");
        v = text("Si en el móvil tienes quitadas las animaciones, aquí tampoco salen.", 14, DIM, false);
        v.setPadding(0, dp(10), 0, 0);
        l.addView(v);

        l = card("Pantalla Hoy");
        segments(l, Estilo.CARDS, Estilo.cards, "estiloTarjetas");
        for (String[] s : PARTS) toggle(l, s);
        l = card("Conduciendo");
        l.setPadding(dp(16), dp(4), dp(16), dp(14));
        for (String[] s : CAB) toggle(l, s);
        l.addView(line(), lp(-1, Math.max(1, dp(1)), 0));
        v = text("Modo noche", 16, WHITE, false);
        Estilo.row(v);
        l.addView(v, gap(13));
        int night = Noche.mode(this);
        l.addView(text(night == Noche.NEVER ? "La app en rojo tenue, para que no deslumbre" : night == Noche.ALWAYS ? "En rojo tenue a todas horas" : "En rojo tenue si estás trabajando a esas horas", 14, DIM, false), gap(2));
        l.addView(new View(this), lp(-1, dp(10), 0));
        segments(l, Estilo.NIGHT, night, "estiloNoche");
        if (night == Noche.WORKING) {
            r = new LinearLayout(this);
            r.addView(time("Desde", Noche.from(this), "estiloNocheDe"), lp(0, dp(52), 1));
            r.addView(time("Hasta", Noche.to(this), "estiloNocheA"), lp(0, dp(52), 1));
            l.addView(r, gap(4));
        }
        l = card("Camión y furgón");
        cars(l, "Camión", false);
        l.addView(new View(this), lp(-1, dp(14), 0));
        cars(l, "Furgón", true);
        l = card("Reloj");
        segments(l, Estilo.WATCH, Estilo.prefs(this).getInt("estiloReloj", 0), "estiloReloj");
        v = text("El aspecto de Descansos en el reloj. Los datos son los mismos.", 14, DIM, false);
        v.setPadding(0, dp(10), 0, 0);
        l.addView(v);

        l = card("Semana y Turnos");
        l.setPadding(dp(16), dp(4), dp(16), dp(4));
        for (String[] s : MORE) toggle(l, s);
        String town = Estilo.prefs(this).getString("ayuntamiento", "");
        r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(58));
        v = text("Festivos locales de", 16, WHITE, false);
        Estilo.row(v);
        r.addView(v, lp(0, -2, 1));
        r.addView(text((town.isEmpty() ? "Elegir" : town) + "  ›", 16, Estilo.LINK, true));
        r.setContentDescription("Festivos locales de " + (town.isEmpty() ? "ninguno" : town));
        r.setOnClickListener(x -> Calendario.town(this, this::changed));
        l.addView(line(), lp(-1, Math.max(1, dp(1)), 0));
        l.addView(r);
        l = card("Avisos y ayudas");
        l.setPadding(dp(16), dp(4), dp(16), dp(4));
        for (String[] s : TELL) toggle(l, s);
        l = card("Widgets de la pantalla de inicio");
        l.addView(text("El fondo", 15, DIM, false));
        l.addView(new View(this), lp(-1, dp(8), 0));
        segments(l, Estilo.WIDGET, Estilo.widget, "estiloWidget");
        widgets(l);
        icons();
        shifts();
    }

    private View time(String name, int at, String key) {
        TextView v = text(name + "  " + Hora.text(at) + "  ›", 16, Estilo.LINK, true);
        v.setGravity(Gravity.CENTER);
        v.setOnClickListener(x -> Hora.pick(this, name.equals("Desde") ? "¿Desde qué hora?" : "¿Hasta qué hora?", at, false, m -> put(key, m)));
        return v;
    }

    /** Se guarda el color y no su numero: asi tambien lo entiende el reloj. */
    private void cars(LinearLayout l, String name, boolean van) {
        String key = van ? "estiloFurgon" : "estiloCamion";
        int own = Estilo.prefs(this).getInt(key, 0), on = own != 0 ? Estilo.index(Estilo.CARS, own) : van ? 4 : Estilo.accent;
        LinearLayout r = new LinearLayout(this);
        r.addView(text(name, 15, DIM, false), lp(0, -2, 1));
        r.addView(text(on < 0 ? "" : Estilo.NAMES[on], 15, Estilo.car(van), true));
        l.addView(r);
        String[] names = new String[Estilo.CARS.length];
        for (int i = 0; i < names.length; i++) names[i] = name + " " + Estilo.NAMES[i].toLowerCase();
        l.addView(dots(Estilo.CARS, names, on, 9, n -> put(key, Estilo.CARS[n])), gap(10));
    }

    private TextView choice(String s, boolean on, Runnable r) {
        TextView v = text(s, 16, on ? DARK : WHITE, true);
        v.setGravity(Gravity.CENTER);
        v.setMaxLines(1);
        v.setBackground(box(on ? Estilo.LINK : 0xFF262C34, 14));
        v.setSelected(on);
        v.setOnClickListener(x -> r.run());
        return v;
    }

    private void segments(LinearLayout to, String[] names, int on, String key) {
        LinearLayout l = new LinearLayout(this);
        l.setPadding(dp(3), dp(3), dp(3), dp(3));
        l.setBackground(box(0xFF20262D, 14));
        for (int i = 0; i < names.length; i++) {
            int n = i;
            TextView v = text(names[i], names.length > 3 ? 14 : 15.5f, i == on ? DARK : 0xFFC3CAD2, true);
            v.setGravity(Gravity.CENTER);
            v.setMaxLines(1);
            if (i == on) v.setBackground(box(Estilo.LINK, 11));
            v.setSelected(i == on);
            v.setOnClickListener(x -> put(key, n));
            l.addView(v, lp(0, dp(42), 1));
        }
        to.addView(l);
    }

    private LinearLayout dots(int[] colors, String[] names, int on, int each, IntConsumer done) {
        LinearLayout all = new LinearLayout(this), r = null;
        all.setOrientation(LinearLayout.VERTICAL);
        int size = (getResources().getDisplayMetrics().widthPixels - dp(76)) / each - dp(6);
        size = Math.min(size, dp(46));
        for (int i = 0; i < colors.length; i++) {
            int n = i;
            if (i % each == 0) all.addView(r = new LinearLayout(this), gap(i == 0 ? 0 : 10));
            TextView v = text(i == on ? "✓" : "", 15, DARK, true);
            v.setGravity(Gravity.CENTER);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(colors[i]);
            if (i == on) g.setStroke(dp(3), WHITE);
            v.setBackground(g);
            v.setSelected(i == on);
            v.setContentDescription(names[i]);
            v.setOnClickListener(x -> done.accept(n));
            LinearLayout cell = new LinearLayout(this);
            cell.setGravity(Gravity.CENTER);
            cell.addView(v, new LinearLayout.LayoutParams(size, size));
            r.addView(cell, lp(0, -2, 1));
        }
        return all;
    }

    private void toggle(LinearLayout to, String[] s) {
        LinearLayout r = new LinearLayout(this), q = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(64));
        q.setOrientation(LinearLayout.VERTICAL);
        q.setPadding(0, dp(8), dp(10), dp(8));
        TextView name = text(s[1], 16, WHITE, false);
        Estilo.row(name);
        q.addView(name);
        q.addView(text(s[2], 14, DIM, false));
        r.addView(q, lp(0, -2, 1));
        Estilo.Palanca w = new Estilo.Palanca(this, Estilo.LINK);
        w.setChecked(Estilo.shows(s[0]));
        r.addView(w);
        r.setOnClickListener(v -> {
            List<String> l = new ArrayList<>(Arrays.asList(Estilo.hidden.split(",")));
            l.remove("");
            if (Estilo.shows(s[0])) l.add(s[0]); else l.remove(s[0]);
            Estilo.prefs(this).edit().putString("estiloOculto", String.join(",", l)).commit();
            Estilo.load(this);
            Estilo.turn++;
            Widget.update(this);
            w.setChecked(Estilo.shows(s[0]));
        });
        LinearLayout.LayoutParams p = lp(-1, Math.max(1, dp(1)), 0);
        if (s == PARTS[0]) to.addView(new View(this), lp(-1, dp(6), 0)); else if (s != MORE[0] && s != TELL[0] && s != CAB[0]) to.addView(line(), p);
        to.addView(r);
    }

    /** Un toque para ponerlos; tambien salen en la lista de widgets del movil. */
    private void widgets(LinearLayout to) {
        android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(this);
        if (m == null || !m.isRequestPinAppWidgetSupported()) return;
        Class<?>[] w = {Widget.class, Widget.Salida.class, Widget.Cuenta.class};
        String[] n = {"Mis turnos", "Próxima salida", "Cuenta atrás"};
        to.addView(new View(this), lp(-1, dp(6), 0));
        for (int i = 0; i < w.length; i++) {
            Class<?> x = w[i];
            if (i > 0) to.addView(line(), lp(-1, Math.max(1, dp(1)), 0));
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setMinimumHeight(dp(52));
            TextView v = text(n[i], 16, WHITE, false);
            Estilo.row(v);
            r.addView(v, lp(0, -2, 1));
            r.addView(text("Poner", 16, Estilo.LINK, true));
            r.setContentDescription("Poner el widget " + n[i]);
            r.setOnClickListener(y -> m.requestPinAppWidget(new android.content.ComponentName(this, x), null, null));
            to.addView(r);
        }
    }

    private void icons() {
        LinearLayout c = card("Icono de la app"), r = new LinearLayout(this);
        int on = Estilo.icon(this), size = Math.min(dp(56), (getResources().getDisplayMetrics().widthPixels - dp(64)) / Estilo.ICON.length - dp(12));
        for (int i = 0; i < Estilo.ICON.length; i++) {
            int n = i;
            LinearLayout q = new LinearLayout(this);
            q.setOrientation(LinearLayout.VERTICAL);
            q.setGravity(Gravity.CENTER_HORIZONTAL);
            q.setPadding(0, dp(8), 0, dp(8));
            if (i == on) q.setBackground(box(0xFF262C34, 14));
            android.widget.ImageView v = new android.widget.ImageView(this);
            v.setImageResource(Estilo.ICON[i]);
            q.addView(v, lp(size, size, 0));
            TextView t = text(Estilo.ICONS[i], 12, i == on ? WHITE : DIM, i == on);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(5), 0, 0);
            q.addView(t);
            q.setSelected(i == on);
            q.setContentDescription("Icono " + Estilo.ICONS[i]);
            q.setOnClickListener(x -> {
                if (n == Estilo.icon(this)) return;
                new Ventana(this).setTitle("¿Cambiar el icono?").setMessage("El móvil quita el de ahora de la pantalla de inicio. El nuevo sale en la lista de aplicaciones: mantenlo pulsado para volver a ponerlo donde lo tenías.")
                        .setPositiveButton("Cambiar", (d, w) -> { Estilo.icon(this, n); show(); }).setNegativeButton("Cancelar", null).show();
            });
            r.addView(q, lp(0, -2, 1));
        }
        c.setPadding(dp(8), dp(8), dp(8), dp(8));
        c.addView(r);
    }

    private void shifts() {
        Turnos t = Agenda.load(this);
        List<String> l = t.used(LocalDate.now());
        if (l.isEmpty()) return;
        LinearLayout c = card("Cada turno: color y nombre corto");
        c.setPadding(dp(16), dp(2), dp(16), dp(2));
        for (String s : l) {
            if (c.getChildCount() > 0) c.addView(line(), lp(-1, Math.max(1, dp(1)), 0));
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setMinimumHeight(dp(56));
            View d = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setColor(CuadranteActivity.tint(t, s)); g.setCornerRadius(dp(7));
            d.setBackground(g);
            r.addView(d, lp(dp(22), dp(22), 0));
            TextView v = text(s, 16.5f, WHITE, false);
            v.setPadding(dp(13), 0, dp(8), 0);
            r.addView(v, lp(0, -2, 1));
            r.addView(text("›", 22, Estilo.LINK, true));
            r.setContentDescription("Color de " + s);
            r.setOnClickListener(x -> color(t, s));
            c.addView(r);
        }
    }

    private void color(Turnos t, String s) {
        AlertDialog[] d = new AlertDialog[1];
        LinearLayout l = dots(Estilo.SHIFTS, Estilo.SHIFT_NAMES, Estilo.index(Estilo.SHIFTS, CuadranteActivity.tint(t, s)), 6, n -> { d[0].dismiss(); Estilo.tint(this, s, n); changed(); });
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(14), 0, dp(14), 0);
        r.setMinimumHeight(dp(56));
        r.setBackground(box(0xFF20262D, 14));
        r.addView(text("Nombre corto", 16, WHITE, false), lp(0, -2, 1));
        r.addView(text(Dias.brief(s) + "  ›", 16, Estilo.LINK, true));
        r.setContentDescription("Nombre corto de " + s);
        r.setOnClickListener(x -> { d[0].dismiss(); rename(s); });
        l.addView(r, gap(16));
        d[0] = new Ventana(this).setTitle(s + "\nCambia en Turnos, en el widget y en la hoja").setView(l)
                .setPositiveButton("El de siempre", (x, w) -> { Estilo.tint(this, s, -1); changed(); }).setNegativeButton("Cerrar", null).show();
    }

    /** Hasta 9 letras: es lo que cabe en una casilla sin encogerse. */
    private void rename(String s) {
        android.widget.EditText e = new android.widget.EditText(this);
        e.setSingleLine(true);
        e.setHint("Por ejemplo, " + Dias.brief(s));
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(9)});
        e.setText(Dias.brief(s));
        e.setSelection(e.length());
        new Ventana(this).setTitle("Nombre corto\n" + s).setView(e).setPositiveButton("Guardar", (x, w) -> { Estilo.brief(this, s, e.getText().toString()); changed(); })
                .setNeutralButton("El de siempre", (x, w) -> { Estilo.brief(this, s, ""); changed(); }).setNegativeButton("Cancelar", null).show();
    }
}
