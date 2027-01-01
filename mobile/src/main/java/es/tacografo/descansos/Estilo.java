package es.tacografo.descansos;

import android.animation.ValueAnimator;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.TextView;
import java.util.HashMap;
import java.util.Map;

/** El aspecto de la app, a gusto de cada uno. Las pantallas siguen escritas con los colores de siempre y aqui se cambian por los elegidos. */
final class Estilo {
    /** El azul de la app. No es el de Disponibilidad (acaba en FF), para poder cambiar uno sin tocar el otro. */
    static final int LINK = 0xFF6FB1FE;
    static final String[] NAMES = {"Azul", "Azul Samsung", "Turquesa", "Verde", "Amarillo", "Naranja", "Rosa", "Morado", "Gris"};
    static final int[] APP = {0xFF6FB1FF, 0xFF5B8CFF, 0xFF5CD6C0, 0xFF4CD08A, 0xFFF7CF5C, 0xFFFF9E6B, 0xFFFF8FB3, 0xFFB79CFF, 0xFFD5DBE2};
    /** Para los turnos: los de siempre y cuatro mas. Sin verde, que es el de «Libre». */
    static final int[] SHIFTS = {0xFFC58AF9, 0xFF6FD3F2, 0xFFF2A65A, 0xFF5CC9B0, 0xFFF29CA3, 0xFF7FA8FF, 0xFFD6C46A, 0xFFB5D67A, 0xFFFF7A7A, 0xFFFF9ED8, 0xFFC9A27A, 0xFFD5DBE2};
    static final String[] SHIFT_NAMES = {"Morado", "Celeste", "Naranja", "Turquesa", "Salmón", "Azul", "Mostaza", "Lima", "Rojo", "Rosa", "Marrón", "Gris"};
    static final String[] BACK = {"Gris", "Negro", "Del color"}, CORNERS = {"Rectas", "Suaves", "Samsung"}, HOURS = {"Ruedas", "Botones"}, LETTER = {"Normal", "Grande"}, CARDS = {"Degradadas", "Lisas"},
            ROWS = {"Negrita", "Fina"}, WIDGET = {"Del turno", "De la app", "Gris", "Negro"};

    static final int[] CARS = {0xFF6FB1FF, 0xFF5B8CFF, 0xFF5CD6C0, 0xFF4CD08A, 0xFFF2C14E, 0xFFFF9E6B, 0xFFFF8FB3, 0xFFB79CFF, 0xFFD5DBE2};
    static final String[] WATCH = {"De color", "Cuadro", "Clásico"}, NIGHT = {"Nunca", "De noche", "Siempre"};
    /** 0: el de siempre. */
    private static int truck, van;
    /** El color de un vehiculo. */
    static int car(boolean isVan) { return isVan ? van != 0 ? van : 0xFFF2C14E : truck != 0 ? truck : LINK; }
    /** Las letras en una casilla: las del camion van en gris si no se le ha puesto color. */
    static int plate(boolean isVan) { return isVan || truck != 0 ? car(isVan) : 0xFFC9D1DA; }

    /** Cambia con cada ajuste: las pantallas ya abiertas se dibujan de nuevo al volver. */
    static int turn;
    static int accent, back, corners, hours, letter, cards, widget, rows;
    /** Lo que no sale en Hoy. */
    static String hidden = "";
    /** De entrada, el resumen del mes no sale. */
    private static final String HIDDEN = "mes";
    static final String[] OPEN = {"Según el día", "Hoy", "Turnos"}, MOVE = {"Suave", "Deslizar", "Fundido", "Nada"}, BAR = {"Flotante", "Con marca", "Iconos", "De antes"};
    static final String[] ICONS = {"Verde", "Azul", "Morado", "Verde lleno", "Azul lleno"}, ALIAS = {"MainActivity", "IconoAzul", "IconoMorado", "IconoVerde", "IconoLleno"};
    static final int[] ICON = {R.mipmap.ic_launcher, R.mipmap.ic_azul, R.mipmap.ic_morado, R.mipmap.ic_verde, R.mipmap.ic_lleno};
    private static final Map<String, Integer> tints = new HashMap<>();
    private static int bg, card, high, item, gray, line, nav, cell, soft;

    static { apply(0, 0); }

    /** Cuando se dejo de ver la app. Al volver al cabo de un rato es como abrirla. */
    private static long left;
    static void leave() { left = android.os.SystemClock.elapsedRealtime(); }
    static boolean stale() { return left > 0 && android.os.SystemClock.elapsedRealtime() - left > 30 * Engine.MIN; }

    /** La pantalla que toca al abrir. Segun el dia: Turnos si hoy libra y no ha empezado la jornada; si trabaja, Hoy. */
    static int opens(Context c) {
        int n = in(prefs(c).getInt("estiloAbrir", 0), OPEN.length);
        if (n > 0) return n == 1 ? Nav.TODAY : Nav.SHIFTS;
        long now = Store.now(c);
        Engine.Status s = Engine.compute(Store.load(c), now, java.time.ZoneId.systemDefault());
        if (Store.testing(c) || !s.empty && s.dayStart >= 0) return Nav.TODAY;
        Turnos.Shift x = Agenda.load(c).on(java.time.LocalDate.now());
        return x != null && x.free ? Nav.SHIFTS : Nav.TODAY;
    }

    static SharedPreferences prefs(Context c) { return Store.prefs(c); }

    /** Antes de dibujar cualquier pantalla. */
    static void load(Context c) {
        SharedPreferences p = prefs(c);
        accent = in(p.getInt("estiloColor", 0), APP.length); back = in(p.getInt("estiloFondo", 0), BACK.length);
        corners = in(p.getInt("estiloEsquinas", 1), CORNERS.length); hours = in(p.getInt("estiloHora", 0), HOURS.length);
        letter = in(p.getInt("estiloLetra", 0), LETTER.length); cards = in(p.getInt("estiloTarjetas", 0), CARDS.length); widget = in(p.getInt("estiloWidget", 0), WIDGET.length); rows = in(p.getInt("estiloFilas", 0), ROWS.length);
        hidden = p.getString("estiloOculto", HIDDEN);
        truck = p.getInt("estiloCamion", 0); van = p.getInt("estiloFurgon", 0);
        Turnos.guesses = shows("posible");
        tints.clear();
        for (String x : p.getString("estiloTurnos", "").split("\n")) {
            int i = x.lastIndexOf('|');
            if (i > 0) try { tints.put(x.substring(0, i), SHIFTS[in(Integer.parseInt(x.substring(i + 1)), SHIFTS.length)]); } catch (NumberFormatException ignored) { }
        }
        Map<String, String> own = new HashMap<>();
        for (String x : p.getString("estiloCortos", "").split("\n")) { int i = x.lastIndexOf('|'); if (i > 0 && i < x.length() - 1) own.put(x.substring(0, i), x.substring(i + 1)); }
        Dias.SHORT.keySet().retainAll(own.keySet());
        Dias.SHORT.putAll(own);
        apply(accent, back);
        // La letra de Samsung, tambien en negrita; en otros moviles, la de siempre.
        TextView v = new TextView(c);
        Typeface t = v.getTypeface();
        Gauge.plain = t == null ? Typeface.DEFAULT : t;
        Gauge.bold = Typeface.create(Gauge.plain, Typeface.BOLD);
    }

    private static int in(int n, int max) { return n >= 0 && n < max ? n : 0; }

    /** Los de siempre, los de Samsung sobre negro o los de siempre con un poco del color elegido. */
    private static void apply(int a, int b) {
        int[] g = b == 1 ? new int[]{0xFF000000, 0xFF171619, 0xFF1F1F23, 0xFF242428, 0xFF2C2C31, 0xFF303035, 0xFF0C0C0E, 0xFF27272C, 0xFF1B1B1F}
                : new int[]{0xFF0F1317, 0xFF171C22, 0xFF1E242B, 0xFF20262D, 0xFF262C34, 0xFF2A313A, 0xFF151A1F, 0xFF262D35, 0xFF1C2228};
        if (b == 2) for (int i = 0; i < g.length; i++) g[i] = mix(g[i], APP[a], i == 0 ? .07f : .12f);
        bg = g[0]; card = g[1]; high = g[2]; item = g[3]; gray = g[4]; line = g[5]; nav = g[6]; cell = g[7]; soft = g[8];
    }

    static int mix(int a, int b, float k) {
        return 0xFF000000 | Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * k) << 16 | Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * k) << 8
                | Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k);
    }

    /** El color que toca en vez del que esta escrito. */
    static int c(int color) {
        if ((color & 0xFFFFFF) == (LINK & 0xFFFFFF)) return color & 0xFF000000 | APP[accent] & 0xFFFFFF;
        switch (color) {
            case 0xFF0F1317: return bg;
            case 0xFF171C22: return card;
            case 0xFF1E242B: return high;
            case 0xFF20262D: return item;
            case 0xFF262C34: return gray;
            case 0xFF2A313A: case 0xFF323A43: return line;
            case 0xFF151A1F: return nav;
            case 0xFF262D35: return cell;
            case 0xFF1C2228: return soft;
            default: return color;
        }
    }

    static float r(float radius) { return corners == 0 ? radius * .35f : corners == 2 ? radius >= 15 ? 26 : radius * 1.3f : radius; }
    /** Lo pequeño no crece: va en huecos justos. */
    static float s(float size) { return letter == 1 && size >= 13.5f ? size * 1.12f : size; }
    /** Los nombres de las filas: en los Ajustes de Samsung van sin negrita y un poco mas grandes. */
    static void row(TextView v) { if (rows == 1) { v.setTypeface(v.getTypeface(), Typeface.NORMAL); v.setTextSize(s(17)); } else bold(v); }
    static void bold(TextView v) { v.setTypeface(v.getTypeface(), Typeface.BOLD); }
    static boolean shows(String part) { return !("," + hidden + ",").contains("," + part + ","); }

    private static ComponentName alias(Context c, int i) { return new ComponentName(c, "es.tacografo.descansos." + ALIAS[i]); }

    /** El icono encendido. */
    static int icon(Context c) {
        for (int i = 1; i < ALIAS.length; i++) if (c.getPackageManager().getComponentEnabledSetting(alias(c, i)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return i;
        return 0;
    }

    /** Primero se enciende el nuevo, para no quedarse nunca sin icono. */
    static void icon(Context c, int n) {
        PackageManager m = c.getPackageManager();
        m.setComponentEnabledSetting(alias(c, n), n == 0 ? PackageManager.COMPONENT_ENABLED_STATE_DEFAULT : PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
        for (int i = 0; i < ALIAS.length; i++) if (i != n) m.setComponentEnabledSetting(alias(c, i), i == 0 ? PackageManager.COMPONENT_ENABLED_STATE_DISABLED : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP);
    }

    /** El color elegido para un servicio; 0 si es el de siempre. */
    static int tint(String service) { return tints.getOrDefault(service, 0); }
    static int index(int[] of, int color) { for (int i = 0; i < of.length; i++) if (of[i] == color) return i; return -1; }

    /** El nombre corto de un servicio en las casillas; vacio, el que pone la app. */
    static void brief(Context c, String service, String name) {
        Map<String, String> m = new HashMap<>(Dias.SHORT);
        name = Dias.clean(name);
        if (name.isEmpty()) m.remove(service); else m.put(service, name);
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : m.entrySet()) b.append(e.getKey()).append('|').append(e.getValue()).append('\n');
        prefs(c).edit().putString("estiloCortos", b.toString()).commit();
        load(c);
    }

    static void tint(Context c, String service, int n) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Integer> e : tints.entrySet()) if (!e.getKey().equals(service)) b.append(e.getKey()).append('|').append(index(SHIFTS, e.getValue())).append('\n');
        if (n >= 0) b.append(service).append('|').append(n).append('\n');
        prefs(c).edit().putString("estiloTurnos", b.toString()).commit();
        load(c);
    }

    /** El interruptor de One UI: una pildora con el circulo blanco dentro. */
    static final class Palanca extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int on;
        private boolean checked;
        private float at;
        private ValueAnimator move;

        Palanca(Context c, int color) { super(c); on = color; }

        boolean isChecked() { return checked; }

        void setChecked(boolean b) {
            if (b == checked) return;
            checked = b;
            if (move != null) move.cancel();
            if (!isAttachedToWindow()) { at = b ? 1 : 0; invalidate(); return; }
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            move = ValueAnimator.ofFloat(at, b ? 1 : 0).setDuration(260);
            move.setInterpolator(new PathInterpolator(.22f, .25f, 0, 1));
            move.addUpdateListener(a -> { at = (float) a.getAnimatedValue(); invalidate(); });
            move.start();
        }

        @Override protected void onMeasure(int w, int h) {
            float d = getResources().getDisplayMetrics().density;
            setMeasuredDimension(Math.round(40 * d), Math.round(24 * d));
        }

        @Override protected void onDraw(Canvas g) {
            float w = getWidth(), h = getHeight(), pad = h * .13f, r = h / 2 - pad;
            p.setColor(mix(0xFF55555B, c(on), at));
            g.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
            p.setColor(0xFFFFFFFF);
            g.drawCircle(pad + r + (w - 2 * pad - 2 * r) * at, h / 2, r, p);
        }
    }

    private Estilo() { }
}
