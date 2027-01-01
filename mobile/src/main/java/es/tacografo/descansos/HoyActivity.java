package es.tacografo.descansos;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.hardware.usb.UsbDevice;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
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
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.LongConsumer;

public class HoyActivity extends Activity {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", new Locale("es"));
    private final Handler h = new Handler(Looper.getMainLooper());
    private RingView ring;
    private ScrollView scroll;
    private final java.util.Set<Long> flipped = new java.util.HashSet<>();
    private int blocksShown = 14;
    private TextView trialClock;
    private View stopRing, trialLink, muted, noVolume;
    private LinearLayout crew, quiet;
    private TextView crewText;
    private Estilo.Palanca crewSwitch, quietSwitch;
    private LinearLayout trialBox, debt, weekly, welcome, main, cards, info, history, exit, week, more, bar;
    private final ScrollView[] tabs = new ScrollView[4];
    private int tab = Nav.TODAY;
    private TextView noWeek;
    private final LinearLayout[] buttons = new LinearLayout[4], two = new LinearLayout[4];
    private View four, pair;
    private LinearLayout van;
    private TextView vanTitle, vanText, vanSub, vanGo;
    private LinearLayout vanOld;
    private ImageView vanIcon;
    private Cabina cabina;
    /** La conduccion en la que se cerro el modo cabina: no vuelve a salir hasta la siguiente. */
    private static long cabinOff = -1;
    private Dias dias;
    private java.time.LocalDate work;
    private long asked = -1;
    private List<Card.Vehicle> trucks;
    private Turnos rota;
    private String shown = "";
    private final Runnable tick = new Runnable() {
        @Override public void run() { refresh(); h.postDelayed(this, 1000); }
    };

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private static LinearLayout.LayoutParams lp(int w, int height, float weight) {
        return new LinearLayout.LayoutParams(w, height, weight);
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(Estilo.s(size)); t.setTextColor(Estilo.c(color));
        if (bold) Estilo.bold(t);
        return t;
    }

    private GradientDrawable box(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Estilo.c(color)); g.setCornerRadius(dp(Estilo.r(16)));
        return g;
    }

    /** Una tarjeta con el color de lo que se esta haciendo, que se apaga hacia la esquina de abajo. */
    private GradientDrawable shade(int color) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Estilo.cards == 1 ? Estilo.c(0xFF171C22) : color, Estilo.c(0xFF171C22)});
        if (Build.VERSION.SDK_INT >= 29) g.setColors(new int[]{Estilo.cards == 1 ? Estilo.c(0xFF171C22) : color, Estilo.c(0xFF171C22), Estilo.c(0xFF171C22)}, new float[]{0, .8f, 1});
        g.setCornerRadius(dp(Estilo.r(16)));
        return g;
    }

    private int tone = 0xFF171C22;

    private static final int CARD = 0xFF1E242B, LINK = Estilo.LINK, DARK = 0xFF101418;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Estilo.load(this);
        if (FamiliaActivity.instead(this)) return;
        if (b == null && Alerts.token(this).equals(getIntent().getStringExtra("parar"))) Alerts.stop(this);
        LinearLayout page = column();
        page.setPadding(dp(16), dp(10), dp(16), dp(32));

        LinearLayout.LayoutParams tb = gap(0);
        tb.bottomMargin = dp(16);
        page.addView(banner(), tb);
        muted = option("Los avisos están apagados", "Sin ellos no te enterarás de las pausas. Toca para activarlos.", false, () -> {
            try {
                startActivity(new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName()));
            } catch (RuntimeException e) { toast("Actívalos en los ajustes de Android"); }
        });
        muted.setBackground(box(0xFF5A2323));
        LinearLayout.LayoutParams mb = gap(0);
        mb.bottomMargin = dp(16);
        page.addView(muted, mb);
        stopRing = option("Parar la alarma", "Está sonando", false, () -> { Alerts.stop(this); refresh(); });
        stopRing.setBackground(box(0xFFB3261E));
        LinearLayout.LayoutParams sb = gap(0);
        sb.bottomMargin = dp(16);
        page.addView(stopRing, 0, sb);
        noVolume = option("El volumen de alarma está a cero", "Los avisos solo vibrarán. Toca para subirlo.", false, () ->
                getSystemService(android.media.AudioManager.class).adjustStreamVolume(android.media.AudioManager.STREAM_ALARM,
                        android.media.AudioManager.ADJUST_RAISE, android.media.AudioManager.FLAG_SHOW_UI));
        noVolume.setBackground(box(0xFF5A2323));
        LinearLayout.LayoutParams vb = gap(0);
        vb.bottomMargin = dp(16);
        page.addView(noVolume, vb);
        welcome = column();
        TextView hi = text("Empecemos", 28, 0xFFFFFFFF, true);
        hi.setPadding(0, dp(14), 0, dp(8));
        welcome.addView(hi);
        welcome.addView(text("Para que los límites cuadren, la app necesita saber qué has hecho hasta ahora.", 16, RingView.DIM, false));
        welcome.addView(option("Leer mi tarjeta", "Con el lector USB. Lo carga todo.", true, this::readCard), gap(18));
        welcome.addView(option("Añadir mi último descanso", "Pon cuándo empezó y cuándo terminó.", false, this::lastRest), gap(10));
        TextView or = text("O empieza desde ahora", 16, 0xFFFFFFFF, true);
        or.setPadding(0, dp(24), 0, dp(8));
        welcome.addView(or);
        welcome.addView(grid(new LinearLayout[4]));
        TextView warn = text("Si empiezas desde ahora, los límites del día y de la semana no contarán lo anterior.", 14, RingView.DIM, false);
        warn.setPadding(0, dp(14), 0, dp(20));
        welcome.addView(warn);
        welcome.addView(link("Recuperar una copia de seguridad", LINK, () -> Copias.pick(this)));
        welcome.addView(link("Solo quiero ver los turnos de otra persona", LINK, () -> { FamiliaActivity.turnOn(this); Alerts.schedule(this); FamiliaActivity.instead(this); }));
        page.addView(welcome);

        main = column();
        ring = new RingView(this);
        LinearLayout.LayoutParams rp = lp(-1, dp(316), 0);
        rp.setMargins(0, dp(2), 0, dp(9));
        ring.setPadding(dp(10), dp(15), dp(10), dp(9));
        main.addView(ring, rp);
        main.addView(four = grid(buttons));
        main.addView(pair = pair());
        main.addView(van = vanNote(), gap(8));
        cards = new LinearLayout(this);
        main.addView(cards, gap(8));
        exit = column();
        exit.setPadding(dp(14), dp(12), dp(14), dp(12));
        exit.setBackground(box(0xFF171C22));
        exit.setOnClickListener(v -> chooseExit());
        main.addView(exit, gap(8));
        crewText = text("", 14, RingView.DIM, false);
        crewSwitch = new Estilo.Palanca(this, RingView.COLORS[Engine.REST]);
        crew = toggle("En equipo", crewText, crewSwitch, this::askCrew);
        quietSwitch = new Estilo.Palanca(this, RingView.COLORS[Engine.REST]);
        quiet = toggle("Descanso largo", text("Sin sonido hasta que cambies de actividad", 14, RingView.DIM, false), quietSwitch, () -> {
            Engine.Status s = Engine.compute(Store.load(this), Store.now(this), ZoneId.systemDefault());
            Store.setQuiet(this, quietSwitch.isChecked() ? -1 : s.actStart);
            refresh();
        });
        main.addView(quiet, gap(8));
        main.addView(crew, gap(8));
        page.addView(main);

        week = page("Semana");
        noWeek = text("Aún no hay datos. Empieza una actividad o lee tu tarjeta.", 16, RingView.DIM, false);
        week.addView(noWeek);
        debt = panel();
        week.addView(debt, gap(2));
        weekly = panel();
        week.addView(weekly, gap(9));
        info = panel();
        week.addView(info, gap(9));
        week.addView(header("Jornadas"));
        week.addView(text("Toca una jornada para abrirla y una actividad para corregirla.", 14, RingView.DIM, false));
        history = column();
        week.addView(history);
        week.addView(link("+ Añadir actividad pasada", LINK, this::addPast));

        more = page("Más");
        LinearLayout g = group("Tacógrafo");
        item(g, "Leer la tarjeta", "Con el lector USB", LINK, this::readCard);
        item(g, "Conectar por Bluetooth", "En pruebas", LINK, () -> startActivity(new android.content.Intent(this, TacoActivity.class)));
        g = group("Avisos");
        item(g, "Alarma", "Cuánto suena, cada cuánto se repite y probarla", LINK, this::alarmSettings);
        item(g, "Comprobar que los avisos funcionan", "Con el móvil bloqueado, como de verdad", LINK, () -> startActivity(new android.content.Intent(this, CheckActivity.class)));
        item(g, "Cambiar de esfera sola", "Una al librar y otra al trabajar, con las rutinas de Samsung", LINK, this::faces);
        g = group("Mis datos");
        item(g, "Mis vehículos", "Añadir, cambiar o quitar camiones y furgones", LINK, () -> startActivity(new android.content.Intent(this, VehiculosActivity.class)));
        item(g, "Servicios y horas de salida", "La hora, el furgón y el vehículo de siempre", LINK, () -> rota(true));
        item(g, "Copia de seguridad", "Guardarla o recuperarla", LINK, () -> Copias.show(this));
        g = group("App");
        item(g, "Personalizar", "Colores, fondo, turnos y qué sale en Hoy", LINK, () -> startActivity(new android.content.Intent(this, PersonalizarActivity.class)));
        item(g, "Buscar actualización", "Tienes la versión 1." + Update.current(this), LINK, () -> {
            toast("Buscando…");
            Update.run(this, false, true, r -> updated(r, true));
        });
        item(g, "Novedades", "Qué ha cambiado en cada versión", LINK, () -> Novedades.showAll(this));
        trialLink = item(g, "Modo prueba", "Para ver las cuentas sin tocar tus datos", LINK, () -> new Ventana(this).setTitle("Modo prueba")
                .setMessage("Empieza vacío y puedes adelantar el reloj para ver las cuentas y los avisos. "
                        + "Tus datos reales no cambian y sus avisos siguen funcionando.\n\n"
                        + "Lo que marques en pruebas no cuenta: sal antes de trabajar.")
                .setPositiveButton("Entrar", (d, w) -> { mode(true); go(Nav.TODAY); }).setNegativeButton("Cancelar", null).show());
        item(g, "Información y avisos legales", "", LINK, () -> message("Información",
                "Ayuda orientativa para conductor solo o en equipo (Reglamento CE 561/2006).\n\n"
                + "Lo que vale es lo que registra el tacógrafo.\n\n"
                + "La tarjeta solo se lee, no se escribe: no sustituye a la descarga legal.\n\n"
                + "Las infracciones y compensaciones son un cálculo de la app, no un dato oficial. No tiene en cuenta ferry, tren "
                + "ni las excepciones del transporte internacional o de viajeros.\n\n"
                + "Cambia de actividad con el vehículo parado."));
        item(g, "Borrar todo y empezar de cero", "", RingView.ALERT, () -> new Ventana(this)
                .setTitle(Store.testing(this) ? "¿Borrar la prueba?" : "¿Borrar todas tus actividades?")
                .setMessage(Store.testing(this) ? "Solo se borra lo que has marcado en pruebas."
                        : "Se borran del móvil, y del reloj si está conectado. No se puede deshacer.")
                .setPositiveButton("Borrar", (d, w) -> { if (!Store.testing(this)) Store.prefs(this).edit().remove("camiones").commit(); Store.save(this, new java.util.ArrayList<>()); refresh(); go(Nav.TODAY); })
                .setNegativeButton("Cancelar", null).show());
        tabs[Nav.WEEK] = scroller(week);
        tabs[Nav.MORE] = scroller(more);
        scroll = tabs[Nav.TODAY] = scroller(page);
        // Tira fija: el modo prueba se ve aunque se deslice.
        trialClock = text("", 15, DARK, true);
        trialClock.setGravity(Gravity.CENTER);
        trialClock.setPadding(dp(16), dp(7), dp(16), dp(7));
        trialClock.setBackgroundColor(0xFFF2C14E);
        trialClock.setOnClickListener(v -> { go(Nav.TODAY); scroll.smoothScrollTo(0, 0); });
        LinearLayout root = column();
        root.setBackgroundColor(Estilo.c(0xFF0F1317));
        root.addView(trialClock, lp(-1, -2, 0));
        android.widget.FrameLayout body = new android.widget.FrameLayout(this);
        for (ScrollView v : tabs) if (v != null) body.addView(v, new android.widget.FrameLayout.LayoutParams(-1, -1));
        Nav.place(this, root, body, bar = Nav.bar(this, this::go));
        android.widget.FrameLayout all = new android.widget.FrameLayout(this);
        all.addView(root);
        all.addView(cabina = new Cabina(this, type -> { Store.switchTo(this, type); refresh(); }, () -> { cabinOff = driving; refresh(); }));
        cabina.setVisibility(View.GONE);
        cabina.setOnApplyWindowInsetsListener((v, i) -> { v.setPadding(v.getPaddingLeft(), dp(10) + i.getSystemWindowInsetTop(), v.getPaddingRight(), dp(16) + i.getSystemWindowInsetBottom()); return i; });
        setContentView(all);
        go(b == null ? getIntent().getIntExtra("tab", Nav.TODAY) : b.getInt("tab"));
        fresh = true;
        if (b == null && android.content.Intent.ACTION_MAIN.equals(getIntent().getAction()) && getIntent().getExtras() == null && Estilo.opens(this) == Nav.SHIFTS) go(Nav.SHIFTS);
        if (b == null && getIntent().getBooleanExtra("copia", false)) { go(Nav.MORE); Copias.show(this); }
        if (b == null) summary(getIntent());
        if (b == null && getIntent().getBooleanExtra("copiaFuera", false)) { go(Nav.MORE); Copias.saved(this, true); }
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    /** Desde el aviso del resumen. */
    private void summary(android.content.Intent i) { if (i.getLongExtra("jornada", 0) > 0) { go(Nav.TODAY); Resumen.show(this, i.getLongExtra("jornada", 0)); } }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("tab", tab); }

    @SuppressWarnings("deprecation") @Override public void onBackPressed() { if (cabina != null && cabina.getVisibility() == View.VISIBLE) { cabinOff = driving; refresh(); } else if (tab != Nav.TODAY) go(Nav.TODAY); else super.onBackPressed(); }

    private void go(int n) {
        if (n == Nav.SHIFTS) { Paso.leave(tabs[tab], tab); shifts(); return; }
        int before = tab;
        Paso.finish();
        tab = n;
        for (int i = 0; i < tabs.length; i++) if (tabs[i] != null) tabs[i].setVisibility(i == n ? View.VISIBLE : View.GONE);
        Nav.select(bar, n);
        if (!Paso.enter(tabs[n], n) && before != n) Paso.cross(tabs[before], tabs[n], n > before);
    }

    private void shifts() { startActivity(new android.content.Intent(this, CuadranteActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NO_ANIMATION)); }

    private ScrollView scroller(View v) {
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(Estilo.c(0xFF0F1317));
        s.addView(v);
        return s;
    }

    private LinearLayout page(String title) {
        LinearLayout l = column();
        l.setPadding(dp(16), dp(14), dp(16), dp(28));
        TextView t = text(title, 26, 0xFFFFFFFF, true);
        t.setPadding(0, 0, 0, dp(8));
        l.addView(t);
        return l;
    }

    private LinearLayout panel() {
        LinearLayout l = column();
        l.setPadding(dp(14), dp(13), dp(14), dp(14));
        l.setBackground(box(0xFF171C22));
        return l;
    }

    /** Un grupo de «Más»: su nombre y las filas en una tarjeta. */
    private LinearLayout group(String name) {
        TextView t = text(name, 14, RingView.DIM, true);
        t.setPadding(dp(4), dp(16), 0, dp(6));
        more.addView(t);
        LinearLayout l = panel();
        l.setPadding(dp(14), dp(2), dp(14), dp(2));
        more.addView(l);
        return l;
    }

    private View item(LinearLayout to, String title, String sub, int color, Runnable r) {
        LinearLayout o = column(), l = new LinearLayout(this), t = column();
        if (to.getChildCount() > 0) {
            View line = new View(this);
            line.setBackgroundColor(Estilo.c(0xFF2A313A));
            o.addView(line, lp(-1, Math.max(1, dp(1)), 0));
        }
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setMinimumHeight(dp(60));
        l.setPadding(0, dp(8), 0, dp(8));
        TextView n = text(title, 16, color == LINK ? 0xFFFFFFFF : color, false);
        Estilo.row(n);
        t.addView(n);
        if (!sub.isEmpty()) t.addView(text(sub, 14, RingView.DIM, false));
        l.addView(t, lp(0, -2, 1));
        l.addView(text("›", 22, color, true));
        o.addView(l);
        o.setOnClickListener(v -> r.run());
        to.addView(o);
        return o;
    }

    /** El reloj no deja que una app cambie la esfera: lo hacen dos rutinas del movil al ver estos avisos. */
    private void faces() {
        new Ventana(this).setTitle("Cambiar de esfera sola")
                .setSwitch("Avisar según el cuadrante", "«" + Modo.FREE + "» o «" + Modo.WORK + "», sin sonido", Modo.on(this), on -> Modo.set(this, on))
                .setSteps("Las dos rutinas de Samsung, solo una vez", "*Ajustes → Modos y rutinas → Rutinas*, toca\u00a0+",
                        "En «Si»: *Notificación recibida*, la app Descansos y la palabra clave *" + Modo.FREE + "*, escrita tal cual, con su tilde",
                        "En «Entonces»: la esfera del Galaxy Watch para librar. Guarda", "Haz otra con *" + Modo.WORK + "*, también tal cual, y tu esfera de trabajo", "Vuelve aquí y toca *Probar*")
                .setPositiveButton("Listo", null)
                .setNeutralButton("Probar", (d, w) -> new Ventana(this).setTitle("¿Qué aviso mando?").setItems(new String[]{Modo.FREE, Modo.WORK}, (e, i) -> {
                    Modo.tell(this, i == 1);
                    toast("Enviado. Mira el reloj en unos segundos");
                }).setNegativeButton("Cancelar", null).show()).show();
    }

    private void alarmSettings() {
        String[][] rows = {{"Duración", Ring.Settings.seconds(Ring.Settings.seconds(this))}, {"Se repite", Ring.Settings.every(this) == 0 ? "No" : Ring.Settings.every(Ring.Settings.every(this))},
                {"Veces", Ring.Settings.every(this) == 0 ? "—" : Ring.Settings.times(Math.max(0, Ring.Settings.repeats(this)))}};
        new Ventana(this).setTitle("Alarma de pausas y límites").setRows(rows, (d, i) -> {
            if (i == 0) choose("¿Cuánto suena?", "segundos", Ring.Settings.SECONDS, Ring.Settings.seconds(this), Ring.Settings::seconds);
            else if (i == 1) choose("Si no la paras", "cada", Ring.Settings.MINUTES, Ring.Settings.every(this), Ring.Settings::every);
            else if (Ring.Settings.every(this) == 0) { toast("Elige antes cada cuánto se repite"); alarmSettings(); }
            else choose("¿Cuántas veces se repite?", "veces", Ring.Settings.TIMES, Math.max(0, Ring.Settings.repeats(this)), Ring.Settings::times);
        }).setPositiveButton("Listo", null).setNeutralButton("Probar", (d, w) -> Alerts.preview(this)).show();
    }

    private void choose(String title, String key, int[] values, int now, java.util.function.IntFunction<String> name) {
        String[] n = new String[values.length];
        int at = -1;
        for (int i = 0; i < n.length; i++) { n[i] = name.apply(values[i]); if (values[i] == now) at = i; }
        new Ventana(this).setTitle(title).setSingleChoiceItems(n, at, (d, i) -> {
            Ring.Settings.set(this, key, values[i]);
            d.dismiss();
            alarmSettings();
        }).setNegativeButton("Cancelar", (d, w) -> alarmSettings()).show();
    }

    @Override protected void onNewIntent(android.content.Intent i) {
        super.onNewIntent(i);
        fresh = true;
        if (Alerts.token(this).equals(i.getStringExtra("parar"))) Alerts.stop(this);
        go(i.getIntExtra("tab", Nav.TODAY));
        if (i.getBooleanExtra("copia", false)) { go(Nav.MORE); Copias.show(this); }
        if (i.getBooleanExtra("copiaFuera", false)) { go(Nav.MORE); Copias.saved(this, true); }
        summary(i);
    }

    @Override protected void onActivityResult(int q, int r, android.content.Intent i) {
        super.onActivityResult(q, r, i);
        if (q == Copias.PICK && r == RESULT_OK && i != null && i.getData() != null) Copias.picked(this, i.getData());
    }

    /** Franja del modo prueba, siempre arriba para no confundirlo con el real. */
    private View banner() {
        trialBox = column();
        trialBox.setPadding(dp(16), dp(12), dp(16), dp(12));
        trialBox.setBackground(box(0xFFF2C14E));
        trialBox.addView(text("Nada de esto cuenta como real.", 15, DARK, true));
        LinearLayout a = new LinearLayout(this), b = new LinearLayout(this);
        a.addView(chip("+15 min", () -> jump(15 * Engine.MIN)), chipSize());
        a.addView(chip("+1 h", () -> jump(Engine.H)), chipSize());
        a.addView(chip("+4 h", () -> jump(4 * Engine.H)), chipSize());
        b.addView(chip("Probar aviso", () -> {
            Alerts.test(this, "Pausa completa", "Así te avisará la app", true);
            if (Alerts.alarmMuted(this)) toast("El volumen de alarma está a cero: súbelo para que suene");
        }), chipSize());
        b.addView(chip("Salir", () -> mode(false)), chipSize());
        trialBox.addView(a);
        trialBox.addView(b);
        return trialBox;
    }

    private LinearLayout.LayoutParams chipSize() {
        LinearLayout.LayoutParams p = lp(0, dp(48), 1);
        p.setMargins(dp(3), dp(8), dp(3), 0);
        return p;
    }

    private View chip(String s, Runnable r) {
        TextView t = text(s, 15, 0xFFFFFFFF, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(box(DARK));
        t.setOnClickListener(v -> r.run());
        return t;
    }

    private void mode(boolean on) { Store.setTesting(this, on); shown = ""; refresh(); scroll.scrollTo(0, 0); }

    /** Adelanta el reloj de prueba y lanza el ultimo aviso que habria sonado por el camino. */
    private void jump(long ms) {
        long from = Store.now(this), to = from + ms;
        Engine.Status s = Engine.compute(Store.load(this), from, ZoneId.systemDefault());
        Store.advance(this, ms);
        Engine.Mark last = null;
        if (!s.empty) Engine.planMarks(s, Store.plan(this, Store.load(this), s, from, Store.testing(this)), Store.exitName(this, Store.testing(this)));
        if (!s.empty) for (Engine.Mark m = Engine.nextAlert(s, from); m != null && m.at <= to; m = Engine.nextAlert(s, m.at)) last = m;
        if (last != null) Alerts.test(this, last.title, last.text,
                last.loud && !(s.act == Engine.REST && Store.quiet(this, s.actStart, true)));
        if (last != null && last.buzz && !last.loud) Alerts.buzz(this);
        refresh();
    }

    private LinearLayout toggle(String title, TextView sub, Estilo.Palanca sw, Runnable r) {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(dp(14), dp(8), dp(14), dp(8));
        l.setMinimumHeight(dp(56));
        l.setBackground(box(0xFF171C22));
        LinearLayout t = column();
        TextView n = text(title, 16, 0xFFFFFFFF, false);
        Estilo.row(n);
        t.addView(n);
        t.addView(sub);
        l.addView(t, lp(0, -2, 1));
        sw.setClickable(false);
        l.addView(sw);
        l.setOnClickListener(v -> r.run());
        return l;
    }

    private LinearLayout.LayoutParams gap(int top) {
        LinearLayout.LayoutParams p = lp(-1, -2, 0);
        p.setMargins(0, dp(top), 0, 0);
        return p;
    }

    private TextView header(String s) {
        TextView t = text(s, 19, 0xFFFFFFFF, true);
        t.setPadding(0, dp(22), 0, dp(4));
        return t;
    }

    private View link(String s, int color, Runnable r) {
        TextView t = text(s, 16, color, true);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight(dp(50));
        t.setOnClickListener(v -> r.run());
        return t;
    }

    private View option(String title, String sub, boolean strong, Runnable r) {
        LinearLayout l = column();
        l.setPadding(dp(18), dp(16), dp(18), dp(16));
        l.setBackground(box(strong ? LINK : CARD));
        l.addView(text(title, 18, strong ? DARK : 0xFFFFFFFF, true));
        l.addView(text(sub, 14.5f, strong ? DARK : RingView.DIM, false));
        l.setOnClickListener(v -> r.run());
        return l;
    }

    private ImageView icon(int type, int color) {
        ImageView v = new ImageView(this);
        v.setImageResource(Alerts.ICONS[type]);
        v.setColorFilter(color);
        return v;
    }

    private LinearLayout tile(int type, String name) {
        LinearLayout c = new LinearLayout(this);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(dp(14), 0, dp(10), 0);
        c.addView(icon(type, RingView.COLORS[type]), lp(dp(26), dp(26), 0));
        TextView t = text(name, 16, 0xFFFFFFFF, true);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMaxLines(1);
        t.setAutoSizeTextTypeUniformWithConfiguration(11, 16, 1, TypedValue.COMPLEX_UNIT_SP);
        LinearLayout.LayoutParams tp = lp(0, dp(30), 1);
        tp.setMargins(dp(10), 0, 0, 0);
        c.addView(t, tp);
        c.setBackground(box(CARD));
        c.setOnClickListener(v -> { Store.switchTo(this, type); refresh(); });
        return c;
    }

    private void paint(LinearLayout b, int type, boolean on) {
        GradientDrawable g = box(CARD);
        if (on) { g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{RingView.LIGHT[type], RingView.DEEP[type]}); g.setCornerRadius(dp(Estilo.r(16))); }
        b.setBackground(g);
        b.setSelected(on);
        ((ImageView) b.getChildAt(0)).setColorFilter(on ? DARK : RingView.COLORS[type]);
        ((TextView) b.getChildAt(1)).setTextColor(on ? DARK : 0xFFFFFFFF);
    }

    private static final String[] SHORTER = {"Conducir", "Trabajo", "Dispon.", "Descanso"};

    /** Las cuatro actividades con los simbolos del tacografo, en una fila. La marcada enseña lo que lleva. */
    private View grid(LinearLayout[] keep) {
        LinearLayout line = new LinearLayout(this);
        int[] order = {Engine.DRIVE, Engine.REST, Engine.WORK, Engine.AVAIL};
        for (int k = 0; k < 4; k++) {
            int type = order[k];
            LinearLayout c = keep[type] = column();
            c.setGravity(Gravity.CENTER);
            c.addView(icon(type, RingView.COLORS[type]), lp(dp(29), dp(29), 0));
            TextView t = text(SHORTER[type], 14, 0xFFFFFFFF, true), e = text("", 13, DARK, false);
            t.setGravity(Gravity.CENTER);
            t.setMaxLines(1);
            t.setAutoSizeTextTypeUniformWithConfiguration(10, 14, 1, TypedValue.COMPLEX_UNIT_SP);
            LinearLayout.LayoutParams tp = lp(-1, dp(21), 0);
            tp.topMargin = dp(4);
            c.addView(t, tp);
            e.setGravity(Gravity.CENTER);
            e.setVisibility(View.INVISIBLE); // guarda su sitio: que los nombres no salten al cambiar
            c.addView(e);
            c.setBackground(box(CARD));
            c.setContentDescription(Engine.NAMES[type]);
            c.setOnClickListener(v -> { Store.switchTo(this, type); refresh(); });
            LinearLayout.LayoutParams p = lp(0, dp(82), 1);
            if (k > 0) p.setMarginStart(dp(7));
            line.addView(c, p);
        }
        return line;
    }

    /** Los dias de furgon: sin Conduccion ni Disponibilidad, para no marcar lo que no es. */
    private View pair() {
        LinearLayout line = new LinearLayout(this);
        for (int type : new int[]{Engine.WORK, Engine.REST}) {
            LinearLayout c = tile(type, type == Engine.WORK ? "Trabajo y furgón" : Engine.NAMES[type]);
            two[type] = c;
            LinearLayout.LayoutParams p = lp(0, dp(72), type == Engine.WORK ? 1.25f : 1);
            p.setMargins(type == Engine.WORK ? 0 : dp(4), 0, type == Engine.WORK ? dp(4) : 0, 0);
            line.addView(c, p);
        }
        return line;
    }

    private LinearLayout vanNote() {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(dp(14), dp(11), dp(14), dp(11));
        l.setBackground(box(0xFF1B2733));
        l.addView(vanIcon = truck(LINK), lp(dp(26), dp(26), 0));
        LinearLayout t = column();
        t.setPadding(dp(12), 0, dp(10), 0);
        t.addView(vanText = text("", 14, RingView.DIM, false));
        t.addView(vanTitle = text("", 17, 0xFFFFFFFF, true));
        t.addView(vanSub = text("Lo que conduzcas cuenta como otros trabajos.", 14, RingView.DIM, false));
        t.addView(vanOld = column());
        l.addView(t, lp(0, -2, 1));
        l.addView(vanGo = text("", 15, LINK, true));
        l.setOnClickListener(v -> { if (work != null) vehicle(work); });
        return l;
    }

    private void vehicle(java.time.LocalDate day) {
        Turnos t = Agenda.load(this);
        Turnos.Shift s = t.on(day);
        Turnos.Hours q = s == null || s.free ? null : t.services.get(s.service);
        Picker.show(this, "¿Qué llevas hoy?", Agenda.dias(this, t).of(day, t), q == null ? "" : q.plate, s == null ? "" : s.service, false,
                (plate, van) -> {
                    Runnable done = () -> { shown = ""; refresh(); };
                    String was = Agenda.dias(this, Agenda.load(this)).known(day);
                    long now = System.currentTimeMillis();
                    if (Dias.letters(was).isEmpty() || Dias.letters(plate).isEmpty() || Dias.same(was, plate) || !Coche.open(Engine.compute(Store.real(this), now, ZoneId.systemDefault()))) { Agenda.choose(this, day, plate, van); done.run(); return; }
                    new Ventana(this).setTitle("¿Has cambiado de vehículo?\nTenías apuntado " + Dias.letters(was) + ". Si has cambiado, se quedan los dos con sus horas.")
                            .setPositiveButton("Sí, ahora llevo " + Dias.letters(plate), (d, w) -> { Agenda.change(this, day, plate, van, now); done.run(); })
                            .setNegativeButton("No, corregirlo", (d, w) -> { Agenda.choose(this, day, plate, van); done.run(); }).show();
                });
    }

    private boolean asking;
    /** Lo que pregunto el aviso del Bluetooth, si sigue sin contestar. Conduciendo no sale nada. */
    private void changed(Engine.Status s) {
        if (asking || Store.testing(this) || !hasWindowFocus() || Ring.on || s.act == Engine.DRIVE) return;
        String p = Coche.pending(this);
        if (p.isEmpty()) return;
        asking = true;
        AlertDialog q = new Ventana(this).setTitle("¿Has cambiado a " + Dias.letters(p) + "?\nEl móvil está conectado a ese vehículo.")
                .setPositiveButton("Sí, he cambiado", (d, w) -> { Coche.reply(this, true); shown = ""; refresh(); })
                .setNegativeButton("No", (d, w) -> Coche.reply(this, false)).show();
        q.setOnDismissListener(d -> asking = false);
    }

    /** Al empezar la jornada, una sola vez. Si ya va conduciendo, espera a que pare. */
    private void ask(Engine.Status s, long now) {
        if (asked == s.dayStart || s.dayStart < 0 || Store.testing(this) || !hasWindowFocus() || Ring.on || s.act == Engine.DRIVE && s.elapsed > 2 * Engine.MIN) return;
        asked = s.dayStart;
        java.time.LocalDate d = Ask.asked(this, s.dayStart) ? null : Ask.day(this, s);
        if (d == null) return;
        Ask.asking(this, s.dayStart);
        vehicle(d);
    }

    /** Lo que lleva hoy: lo elegido, lo que dice la tarjeta o lo de siempre en ese servicio. */
    private void showVehicle(Engine.Status s, long now, int how, boolean trial) {
        rota = Agenda.load(this);
        dias = Agenda.dias(this, rota);
        Store.Exit e = trial ? null : Store.current(this, s, now);
        work = trial ? null : s.dayStart >= 0 ? rota.day(Agenda.local(s.dayStart)) : e == null ? null : rota.day(Agenda.local(e.at));
        van.setVisibility(work == null ? View.GONE : View.VISIBLE);
        if (work == null) return;
        String plate = dias.of(work, rota), known = dias.known(work);
        boolean named = !Dias.letters(plate).isEmpty(), furgon = named ? dias.van(plate) : how == 1, sure = !known.isEmpty() || how != 0;
        android.text.SpannableStringBuilder b = new android.text.SpannableStringBuilder();
        if (named) b.append(Picker.name(plate)).append(" · ");
        int from = b.length();
        b.append(furgon ? "Furgón" : "Camión");
        b.setSpan(new android.text.style.ForegroundColorSpan(Estilo.c(Estilo.car(furgon))), from, b.length(), 0);
        vanIcon.setColorFilter(Estilo.c(Estilo.car(furgon)));
        vanText.setText(named || sure ? named && known.isEmpty() ? "Hoy, como siempre" : "Hoy llevas" : "Toca para elegir la matrícula");
        vanTitle.setText(named || sure ? b : "¿Qué llevas hoy?");
        vanGo.setText(named || sure ? "Cambiar" : "Elegir");
        vanSub.setVisibility(how == 1 ? View.VISIBLE : View.GONE);
        vanOld.removeAllViews();
        if (dias.uses(work).size() < 2) return;
        int[] at = Agenda.shift(this, rota, work);
        java.util.List<Dias.Use> all = dias.spans(work, at[0], at[1]);
        String since = all.get(all.size() - 1).hours();
        if (!since.isEmpty()) vanText.setText("Hoy llevas, " + since);
        for (int i = all.size() - 2; i >= 0; i--) {
            Dias.Use u = all.get(i);
            View line = new View(this);
            line.setBackgroundColor(0x22FFFFFF);
            LinearLayout.LayoutParams p = lp(-1, dp(1), 0);
            p.setMargins(0, dp(9), 0, dp(8));
            vanOld.addView(line, p);
            vanOld.addView(text("Antes" + (u.hours().isEmpty() ? "" : ", " + u.hours()), 14, RingView.DIM, false));
            vanOld.addView(text(Picker.name(u.plate) + " · " + (dias.van(u.plate) ? "Furgón" : "Camión"), 16, 0xFFC9D1DA, true));
        }
    }

    private void card(boolean left, String title, String value, String sub, float f, int color, boolean bad) {
        LinearLayout c = column();
        c.setPadding(dp(14), dp(13), dp(14), dp(14));
        c.setBackground(shade(tone));
        c.addView(text(title, 14, RingView.DIM, false));
        c.addView(text(value, 24, bad ? RingView.ALERT : 0xFFFFFFFF, true));
        TextView s = text(sub, 14, RingView.DIM, false);
        s.setMinLines(2);
        c.addView(s);
        LinearLayout bar = strip(f, bad ? RingView.ALERT : color);
        LinearLayout.LayoutParams bp = lp(-1, dp(5), 0);
        bp.setMargins(0, dp(9), 0, 0);
        c.addView(bar, bp);
        LinearLayout.LayoutParams p = lp(0, -1, 1);
        p.setMargins(left ? 0 : dp(4), 0, left ? dp(4) : 0, 0);
        cards.addView(c, p);
    }

    private void row(String a, String b, boolean bad) { row(a, b, bad, null); }

    private void row(String a, String b, boolean bad, Runnable open) {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setMinimumHeight(dp(42));
        l.addView(text(a, 16, RingView.DIM, false), lp(0, -2, 1));
        TextView v = text(b, 16, bad ? RingView.ALERT : 0xFFFFFFFF, true);
        v.setGravity(Gravity.END);
        l.addView(v);
        if (open != null) {
            if (!bad) v.setTextColor(Estilo.c(LINK));
            v.append("  ›");
            l.setMinimumHeight(dp(48));
            l.setOnClickListener(x -> open.run());
        }
        info.addView(l);
    }

    private static String day(long t) { return DAY.format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault())); }

    private void refresh() {
        long now = Store.now(this);
        List<Engine.Ev> evs = Store.load(this);
        Engine.Status s = Store.status(this, evs, now, Store.testing(this));
        Nav.tint(bar, s);
        muted.setVisibility(Alerts.enabled(this) ? View.GONE : View.VISIBLE);
        stopRing.setVisibility(Ring.on ? View.VISIBLE : View.GONE);
        noVolume.setVisibility(Alerts.alarmMuted(this) ? View.VISIBLE : View.GONE);
        boolean trial = Store.testing(this);
        trialBox.setVisibility(trial ? View.VISIBLE : View.GONE);
        trialClock.setVisibility(trial ? View.VISIBLE : View.GONE);
        trialLink.setVisibility(trial ? View.GONE : View.VISIBLE);
        trialClock.setText("MODO PRUEBA · " + day(now));
        welcome.setVisibility(s.empty ? View.VISIBLE : View.GONE);
        main.setVisibility(s.empty ? View.GONE : View.VISIBLE);
        noWeek.setVisibility(s.empty ? View.VISIBLE : View.GONE);
        weekly.setVisibility(s.empty ? View.GONE : View.VISIBLE);
        info.setVisibility(s.empty ? View.GONE : View.VISIBLE);
        if (s.empty) history.removeAllViews();
        if (s.empty) { shown = ""; cabina.setVisibility(View.GONE); ((View) bar.getParent()).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO); return; }
        int how = Store.van(this, s, now, trial);
        s.van = how == 1;
        ring.set(s, now);
        driving = s.actStart;
        cabin(s, now);
        // Lo demas solo cambia con el minuto o al tocar algo.
        ask(s, now);
        changed(s);
        android.content.SharedPreferences q = Store.prefs(this);
        String key = now / Engine.MIN + "/" + s.elapsed / Engine.MIN + "/" + Store.stamp(this);
        for (String x : new String[]{"dias", "vehiculos", "turnos", "servicios", "camiones"}) key += "/" + q.getString(x, "").hashCode();
        if (key.equals(shown)) return;
        shown = key;
        Noche.paint(this);
        tone = s.over ? 0xFF551616 : RingView.SHADE[s.act];
        ring.setBackground(shade(tone));
        exit.setVisibility(Estilo.shows("salida") ? View.VISIBLE : View.GONE);
        cards.setVisibility(Estilo.shows("cuentas") ? View.VISIBLE : View.GONE);
        exit.setBackground(shade(tone));
        van.setBackground(shade(tone));
        for (int i = 0; i < 4; i++) {
            paint(buttons[i], i, s.act == i);
            TextView e = (TextView) buttons[i].getChildAt(2);
            e.setVisibility(s.act == i ? View.VISIBLE : View.INVISIBLE);
            e.setText(Engine.hm(s.elapsed, false));
            if (two[i] != null) paint(two[i], i, s.act == i);
        }
        // En el descanso largo importa la salida: va primero, y el vehiculo de la jornada ya acabada sobra.
        boolean off = s.act == Engine.REST && (s.elapsed >= 3 * Engine.H || Store.quiet(this, s.actStart, trial));
        showVehicle(s, now, how, trial);
        if (off) van.setVisibility(View.GONE);
        if (main.indexOfChild(exit) < main.indexOfChild(cards) != off) {
            LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) exit.getLayoutParams();
            main.removeView(exit);
            main.addView(exit, main.indexOfChild(cards) + (off ? 0 : 1), p);
        }
        four.setVisibility(s.van ? View.GONE : View.VISIBLE);
        pair.setVisibility(s.van ? View.VISIBLE : View.GONE);
        showCards(evs, s, now);
        showExit(evs, s, now);
        crew.setVisibility(s.dayStart >= 0 && Estilo.shows("equipo") ? View.VISIBLE : View.GONE);
        crewSwitch.setChecked(s.crewNow);
        quiet.setVisibility(s.act == Engine.REST && Estilo.shows("largo") ? View.VISIBLE : View.GONE);
        quietSwitch.setChecked(Store.quiet(this, s.actStart, Store.testing(this)));
        crewText.setText(s.crewDay ? "Descanso dentro de 30 h" : s.crewNow ? "Esta jornada no cumple como equipo"
                : "Con otro conductor a bordo");
        showDebt(s, now);
        showWeekly(s, now);
        info.removeAllViews();
        long hour = Engine.H;
        meter("Conducción esta semana", Engine.hm(s.weekDrive, false) + " de 56:00", s.weekDrive / (56f * hour), Engine.DRIVE, s.weekDrive > 56 * hour);
        meter("Conducción en 2 semanas", Engine.hm(s.fortDrive, false) + " de 90:00", s.fortDrive / (90f * hour), Engine.DRIVE, s.fortDrive > 90 * hour);
        meter("Días de 10 h", s.extendedUsed + " de 2", s.extendedUsed / 2f, Engine.WORK, s.extendedUsed > 2);
        meter("Descansos reducidos", s.reducedUsed + " de 3", s.reducedUsed / 3f, Engine.WORK, false);
        row("Posibles infracciones", s.faults.isEmpty() ? "Ninguna" : "" + s.faults.size(), !s.faults.isEmpty(),
                s.faults.isEmpty() ? null : () -> showFaults(s));
        showHistory(evs, s, now);
    }

    private long driving = -1;

    /** Conduciendo, el velocimetro y los botones en grande; con el movil enchufado, sin que se apague la pantalla. */
    private void cabin(Engine.Status s, long now) {
        boolean on = !Store.testing(this) && s.act == Engine.DRIVE && tab == Nav.TODAY && Estilo.shows("cabina") && cabinOff != s.actStart;
        if (on) cabina.set(s, now);
        if (on == (cabina.getVisibility() == View.VISIBLE) && (!on || now / Engine.MIN == lit)) return;
        lit = now / Engine.MIN;
        cabina.setVisibility(on ? View.VISIBLE : View.GONE);
        // Lo tapado no se lee en voz alta.
        ((View) bar.getParent()).setImportantForAccessibility(on ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        android.content.Intent b = on ? registerReceiver(null, new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)) : null;
        if (b != null && b.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0) != 0) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    private long lit = -1;

    private LinearLayout strip(float f, int color) {
        LinearLayout l = new LinearLayout(this);
        l.setBackground(box(0xFF2A313A));
        float part = Math.max(0, Math.min(1, f));
        View fill = new View(this);
        fill.setBackground(box(color));
        l.addView(fill, lp(0, -1, part));
        l.addView(new View(this), lp(0, -1, 1 - part));
        return l;
    }

    /** Un limite con su barra. */
    private void meter(String a, String b, float f, int type, boolean bad) {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(0, info.getChildCount() == 0 ? 0 : dp(13), 0, dp(7));
        l.addView(text(a, 16, RingView.DIM, false), lp(0, -2, 1));
        l.addView(text(b, 16, bad ? RingView.ALERT : 0xFFFFFFFF, true));
        info.addView(l);
        info.addView(strip(f, bad ? RingView.ALERT : RingView.COLORS[type]), lp(-1, dp(6), 0));
    }

    private void weeklyLine(String t, int color) {
        TextView v = text(t, 15, color, false);
        v.setPadding(0, dp(5), 0, 0);
        weekly.addView(v);
    }

    private void debtRow(String name, String value, int color) {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(0, dp(9), 0, dp(3));
        l.addView(text(name, 15, 0xFFC9D1DA, false), lp(0, -2, 1));
        TextView v = text(value, 15.5f, color, true);
        v.setPadding(dp(8), 0, 0, 0);
        l.addView(v);
        debt.addView(l);
    }

    /** Lo que se debe de los semanales reducidos, hasta cuando, si con la proxima salida queda pagado y si se puede hacer otro. */
    private void showDebt(Engine.Status s, long now) {
        boolean on = !s.empty && Estilo.shows("compensa");
        debt.setVisibility(on ? View.VISIBLE : View.GONE);
        debt.removeAllViews();
        if (!on) return;
        int white = 0xFFFFFFFF, green = RingView.COLORS[Engine.REST], amber = RingView.COLORS[Engine.WORK];
        long owed = s.owed();
        debt.addView(text("Compensación", 14, RingView.DIM, false));
        debt.addView(text(owed > 0 ? "Debes " + Engine.hm(owed, true) + " h" : "No debes nada", 26, owed > 0 ? white : green, true));
        for (Engine.Debt d : s.debts) {
            debtRow("Descanso del " + fmt("EEE d MMM", d.rest).replace(".", ""), Engine.hm(45 * Engine.H - d.owed, true) + " de 45 h", white);
            debt.addView(strip((45 * Engine.H - d.owed) / (45f * Engine.H), amber), lp(-1, dp(6), 0));
            debtRow("Págala antes del", dayOnly(d.by), d.by - now < 7 * 24 * Engine.H ? RingView.ALERT : white);
        }
        if (owed > 0) {
            Store.Exit e = Store.next(this, s, now, Store.testing(this));
            long left = e == null || e.untimed || e.at <= now ? -1 : Engine.owedAfter(Store.load(this), s, e.at, ZoneId.systemDefault());
            if (left >= 0) debtRow("Si sales el " + day(e.at), left == 0 ? "pagada" : left < owed ? "quedan " + Engine.hm(left, true) + " h" : "sigue igual", left == 0 ? green : amber);
        }
        debtRow("¿Puedes hacer un reducido?", s.needFull ? "No, toca de 45 h" : "Sí", s.needFull ? amber : green);
        if (owed > 0) {
            TextView v = text("Se paga de una vez, unida a un descanso de " + (s.debts.get(0).owed < 13 * Engine.H ? "11 h o de 45 h" : "45 h") + ".  ›", 14, LINK, false);
            v.setPadding(0, dp(8), 0, 0);
            debt.addView(v);
        }
        debt.setOnClickListener(owed > 0 ? v -> showDebts(s) : null);
        debt.setClickable(owed > 0);
    }

    /** Cuanto tiene que durar el proximo descanso semanal, con lo que se debe de los reducidos. */
    private void showWeekly(Engine.Status s, long now) {
        weekly.removeAllViews();
        int white = 0xFFFFFFFF, amber = RingView.COLORS[Engine.WORK];
        long owed = s.owed(), total = 45 * Engine.H + owed;
        boolean resting = s.act == Engine.REST, inWeekly = resting && s.elapsed >= 24 * Engine.H;
        weekly.addView(text(inWeekly ? "Descanso semanal en curso" : "Próximo descanso semanal", 14, RingView.DIM, false));
        weekly.addView(text(Engine.hm(inWeekly ? s.elapsed : total, !inWeekly) + " h", 26, white, true));
        if (owed > 0) weeklyLine((inWeekly ? "Para saldar: " : "") + "45 h + " + Engine.hm(owed, true) + " h que debes"
                + (inWeekly ? " = " + Engine.hm(total, true) + " h" : ""), white);
        if (inWeekly && s.elapsed >= 45 * Engine.H)
            weeklyLine(owed > 0 ? "Semanal hecho. Sigue para saldar también lo que debes." : "Hecho: no debes nada. Puedes salir cuando quieras.",
                    RingView.COLORS[Engine.REST]);
        if (s.wouldOwe > 0) {
            weeklyLine("Si sales ahora es reducido: deberás " + Engine.hm(s.wouldOwe, true) + " h antes del " + dayOnly(s.wouldOweBy), amber);
            if (s.needFull) weeklyLine("El anterior ya fue reducido: este debería llegar a 45 h", RingView.ALERT);
        } else if (!inWeekly) {
            if (s.needFull) weeklyLine("Tiene que ser normal. El siguiente ya podrá ser reducido.", amber);
            else if (s.weeklyBy >= 0) weeklyLine("O reducido desde 24 h: deberías lo que falte hasta 45 h.", RingView.DIM);
        }
        if (resting) {
            StringBuilder b = new StringBuilder();
            Store.Exit e = Store.next(this, s, now, Store.testing(this)); // si sale antes de llegar, esa linea sobra
            for (long t : owed > 0 ? new long[]{24 * Engine.H, 45 * Engine.H, total} : new long[]{24 * Engine.H, 45 * Engine.H})
                if (t > s.elapsed && (e == null || e.untimed || s.actStart + t <= e.at)) b.append(b.length() > 0 ? "\n" : "")
                        .append(Engine.hm(t, true)).append(" h: ").append(day(s.actStart + t));
            if (b.length() > 0) weeklyLine(b.toString(), RingView.DIM);
        }
        List<String> daily = new java.util.ArrayList<>();
        for (long t : s.daily) if (t > now - 8 * 24 * Engine.H) daily.add((daily.isEmpty() ? "" : "del ") + fmt("EEEE d", t));
        if (!daily.isEmpty()) weeklyLine(daily.size() == 1 ? "El descanso del " + daily.get(0) + " cuenta como diario: el semanal es otro más largo."
                : "Los descansos del " + Widget.join(daily) + " cuentan como diarios: el semanal es otro más largo.", RingView.DIM);
        if (!resting && s.weeklyBy >= 0) weeklyLine("Empiézalo antes del " + day(s.weeklyBy), now > s.weeklyBy ? RingView.ALERT : RingView.DIM);
        if (owed > 0 && Estilo.shows("compensa")) return;
        if (owed > 0) weeklyLine("Compensa" + (s.debts.size() > 1 ? " la primera" : "") + " antes del " + dayOnly(s.debts.get(0).by) + "  ›", LINK);
        else if (s.weeklyBy < 0 && !inWeekly) weeklyLine("Añade tu último descanso semanal  ›", LINK);
        weekly.setOnClickListener(owed > 0 ? v -> showDebts(s) : s.weeklyBy < 0 ? v -> lastRest() : null);
        weekly.setClickable(owed > 0 || s.weeklyBy < 0);
    }

    /** Los plazos acaban a las 0:00 del lunes: se dice ese lunes, que ya no cuenta. */
    private static String dayOnly(long t) { String d = day(t); return d.substring(0, d.length() - 7); }

    private void showFaults(Engine.Status s) {
        StringBuilder b = new StringBuilder();
        for (Engine.Fault f : s.faults) b.append(day(f.at)).append("\n").append(f.title).append(": ").append(f.detail).append("\n\n");
        message("Posibles infracciones", b + "Calculado con lo que hay en la app de los últimos 56 días. Los días con huecos sin registrar "
                + "no se juzgan. Si una actividad está mal, corrígela y se vuelve a calcular.");
    }

    private void showDebts(Engine.Status s) {
        String[] n = new String[s.debts.size()];
        for (int i = 0; i < n.length; i++) {
            Engine.Debt d = s.debts.get(i);
            n[i] = Engine.hm(d.owed, true) + " h del descanso del " + day(d.rest) + "\nAntes del " + dayOnly(d.by);
        }
        new Ventana(this).setTitle("Compensación pendiente").setItems(n, (d, i) ->
                new Ventana(this).setTitle("¿Ya la has compensado?")
                        .setMessage("Se hace de una vez, unida a otro descanso. La app la quita sola cuando ve un descanso de 11 h o de 45 h "
                                + "más esas horas. Márcala tú si la hiciste de otra forma válida.")
                        .setPositiveButton("Ya está hecha", (x, w) -> { Store.settle(this, s.debts.get(i).rest); refresh(); })
                        .setNegativeButton("Todavía no", null).show())
                .setNegativeButton("Cerrar", null).show();
    }

    private void askCrew() {
        Engine.Status s = Engine.compute(Store.load(this), Store.now(this), ZoneId.systemDefault());
        boolean on = !s.crewNow;
        Ventana b = new Ventana(this).setTitle(on ? "Conducir en equipo" : "Volver a conductor solo")
                .setMessage(on ? "Márcalo si lleváis los dos la tarjeta en el tacógrafo. El otro conductor solo puede faltar "
                        + "en la primera hora de conducción.\n\nMientras conduce él, marca Disponibilidad: 45 min seguidos sin "
                        + "ayudarle valen como pausa.\n\nSe quita solo al acabar el descanso diario."
                        : "Los límites vuelven a ser los de un conductor solo.")
                .setPositiveButton("Toda la jornada", (d, w) -> { Store.setCrew(this, on, true); refresh(); })
                .setNegativeButton("Cancelar", null);
        if (s.act != Engine.REST) b.setNeutralButton("Desde ahora", (d, w) -> { Store.setCrew(this, on, false); refresh(); });
        b.show();
    }

    // ---- Proxima salida y rutas

    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("EEE HH:mm", new Locale("es")),
            CHIP = DateTimeFormatter.ofPattern("EEE d", new Locale("es"));

    /** La hora; con el dia delante si no es hoy. */
    private static String hour(long t, long now) {
        ZonedDateTime a = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()), b = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault());
        return a.toLocalDate().equals(b.toLocalDate()) ? Engine.clock(t) : SHORT.format(a).replace(".", "");
    }

    private ImageView truck(int color) {
        ImageView v = new ImageView(this);
        v.setImageResource(R.drawable.ic_camion);
        v.setColorFilter(Estilo.c(color));
        return v;
    }

    private void exitLine(String a, String b, int color) {
        LinearLayout l = new LinearLayout(this);
        l.setPadding(0, dp(9), 0, 0);
        l.addView(text(a, 16, RingView.DIM, false), lp(0, -2, 1));
        l.addView(text(b, 16, color, true));
        exit.addView(l);
    }

    /** La salida y, debajo, lo que falta para las vacaciones. */
    private void showExit(List<Engine.Ev> evs, Engine.Status s, long now) {
        exitBody(evs, s, now);
        java.time.LocalDate today = java.time.LocalDate.now();
        java.time.LocalDate[] v = Store.testing(this) || !Estilo.shows("vacaciones") ? null : Agenda.load(this).holiday(today);
        if (v == null) return;
        View line = new View(this);
        line.setBackgroundColor(Estilo.c(0xFF2A313A));
        LinearLayout.LayoutParams p = lp(-1, dp(1), 0);
        p.topMargin = dp(12);
        exit.addView(line, p);
        long n = java.time.temporal.ChronoUnit.DAYS.between(today, v[0]);
        String a = LONG.format(v[0]), z = LONG.format(v[1]);
        exitLine(n <= 0 ? "De vacaciones" : n == 1 ? "Vacaciones mañana" : "Vacaciones en " + n + " días", n <= 0 ? "hasta el " + z : "el " + a, 0xFF6FD3F2);
    }

    private static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("d 'de' MMMM", new Locale("es"));

    private void exitBody(List<Engine.Ev> evs, Engine.Status s, long now) {
        exit.removeAllViews();
        boolean trial = Store.testing(this);
        Store.Exit e = Store.next(this, s, now, trial);
        long at = e == null ? 0 : e.at;
        String name = e == null ? "" : e.name;
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(truck(LINK), lp(dp(26), dp(26), 0));
        LinearLayout t = column();
        t.setPadding(dp(12), 0, dp(8), 0);
        t.addView(text("Próxima salida" + (e == null || e.route.isEmpty() ? "" : " · Ruta " + e.route), 14, RingView.DIM, false));
        t.addView(text(at == 0 ? "¿Cuándo sales?" : !name.isEmpty() ? name : e.expected ? "Servicio por saber" : "Otra hora", 17, 0xFFFFFFFF, true));
        top.addView(t, lp(0, -2, 1));
        top.addView(text(at == 0 ? "Elegir  ›" : (e.untimed ? CHIP : SHORT).format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())).replace(".", ""),
                at == 0 ? 16 : 20, at == 0 ? LINK : 0xFFFFFFFF, true));
        exit.addView(top);
        if (at == 0) return;
        View line = new View(this);
        line.setBackgroundColor(Estilo.c(0xFF2A313A));
        LinearLayout.LayoutParams p = lp(-1, dp(1), 0);
        p.topMargin = dp(11);
        exit.addView(line, p);
        int green = RingView.COLORS[Engine.REST], amber = RingView.COLORS[Engine.WORK];
        String free = e.auto ? freeDays(java.time.Instant.ofEpochMilli(s.act == Engine.REST ? s.actStart : now).atZone(ZoneId.systemDefault()).toLocalDate(),
                Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate()) : "";
        if (!free.isEmpty()) exitLine("Libras", free, green);
        if (e.untimed) {
            verdict(e.expected ? "Falta el cuadrante de esa semana. Toca para leer la foto." : "Falta la hora de salida de este servicio. Toca para ponerla.", amber);
            return;
        }
        Engine.Plan x = Store.plan(this, evs, s, now, trial);
        if (x == null) { verdict("Esa hora ya ha pasado. Toca para elegir otra.", RingView.DIM); return; }
        int color = x.level == Engine.Plan.GOOD ? green : x.level == Engine.Plan.REDUCED ? amber : RingView.ALERT;
        String total = Engine.hm(x.total, false), late = x.earliest < 0 ? "Este descanso empieza fuera de plazo."
                : "No salgas antes " + (sameDay(x.earliest, x.exit) ? "de las " + Engine.clock(x.earliest) : "del " + fmt("EEEE", x.earliest) + " a las " + Engine.clock(x.earliest)) + ".";
        if (x.total >= 24 * Engine.H && x.level != Engine.Plan.BAD && !x.daily) {
            boolean full = x.total >= 45 * Engine.H;
            exitLine("Descanso semanal", full ? "completo" : "reducido", full ? green : amber);
            if (x.by45 >= 0) exitLine("Acaba antes de", hour(x.by45, now) + " para 45 h", green);
            verdict((x.resting ? "Al salir llevarás " : s.act == Engine.REST ? "Si ya no sigues: " : "Si acabaras ahora: ") + total + (x.resting ? "" : " de descanso")
                    + (full ? "" : x.owe > 0 ? ". Deberías " + Engine.hm(x.owe, true) + " antes del " + dayOnly(x.oweBy) : ". No debes nada: esa semana ya tiene uno de 45 h"), full ? green : amber);
            return;
        }
        if (x.resting) {
            exitLine("Empezaste el descanso", hour(x.from, now), 0xFFFFFFFF);
            exitLine("Al salir llevarás", total, color);
            verdict(x.level == Engine.Plan.BAD ? (x.total < 9 * Engine.H ? "No llegas a 9 h. " : "No basta: ya no te quedan reducidos. ") + late
                    : x.level == Engine.Plan.REDUCED ? "Descanso reducido: gastas el " + x.number + ".º de 3" : x.name + (x.total >= 11 * Engine.H ? " completo" : ""), color);
            return;
        }
        if (now <= x.by) {
            exitLine("Acaba antes de", hour(x.by, now) + " para " + x.full + " h", green);
            if (x.byReduced > x.by) exitLine("Como muy tarde", hour(x.byReduced, now) + " para 9 h", amber);
        } else if (now <= x.byReduced) exitLine("Acaba antes de", hour(x.byReduced, now) + " para 9 h", amber);
        verdict((s.act == Engine.REST ? "Si ya no sigues: " : "Si acabaras ahora: ") + total + " de descanso"
                + (x.level == Engine.Plan.BAD ? ". " + late : ""), color);
    }

    /** Dias enteros sin trabajar entre el ultimo trabajado y el de salida. */
    private static String freeDays(java.time.LocalDate from, java.time.LocalDate to) {
        List<String> l = new java.util.ArrayList<>();
        DateTimeFormatter f = DateTimeFormatter.ofPattern("EEEE", new Locale("es"));
        for (java.time.LocalDate d = from.plusDays(1); d.isBefore(to) && l.size() < 40; d = d.plusDays(1)) l.add(f.format(d));
        return l.size() > 3 ? l.size() + " días" : Widget.join(l);
    }

    private void verdict(String t, int color) {
        TextView v = text(t, 15, color, true);
        v.setPadding(dp(12), dp(9), dp(12), dp(9));
        GradientDrawable g = box(color & 0xFFFFFF | 0x24000000);
        g.setCornerRadius(dp(12));
        v.setBackground(g);
        LinearLayout.LayoutParams p = gap(12);
        exit.addView(v, p);
    }

    private long at(java.time.LocalDate d, int minute) { return d.atTime(minute / 60, minute % 60).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(); }

    /** De madrugada, lo normal es salir hoy mismo; el resto del dia, mañana. */
    private void chooseExit() {
        Store.Exit e = Store.next(this, Engine.compute(Store.load(this), Store.now(this), ZoneId.systemDefault()), Store.now(this), Store.testing(this));
        if (e != null && e.untimed) { rota(!e.expected); return; }
        java.time.LocalDateTime n = Instant.ofEpochMilli(Store.now(this)).atZone(ZoneId.systemDefault()).toLocalDateTime();
        chooseExit(n.toLocalDate().plusDays(n.getHour() < 4 ? 0 : 1));
    }

    private void rota(boolean hours) { startActivity(new android.content.Intent(this, CuadranteActivity.class).putExtra("horas", hours)); }

    private void chooseExit(java.time.LocalDate day) {
        long now = Store.now(this);
        java.time.LocalDate today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate();
        LinearLayout l = column();
        l.setPadding(dp(18), dp(18), dp(18), dp(12));
        l.setBackground(box(0xFF171C22));
        ScrollView sv = new ScrollView(this);
        sv.addView(l);
        AlertDialog d = new AlertDialog.Builder(this).setView(sv).create();
        l.addView(text("¿Cuándo sales?", 20, 0xFFFFFFFF, true));
        LinearLayout chips = new LinearLayout(this);
        boolean listed = false;
        for (int i = 0; i < 3; i++) {
            java.time.LocalDate x = today.plusDays(i);
            listed |= x.equals(day);
            dayChip(chips, i == 0 ? "Hoy" : i == 1 ? "Mañana" : CHIP.format(x).replace(".", ""), x.equals(day), () -> { d.dismiss(); chooseExit(x); });
        }
        dayChip(chips, listed ? "Otro día" : CHIP.format(day).replace(".", ""), !listed, () -> {
            Fecha.pick(this, "¿Qué día sales?", day, today, null, x -> { d.dismiss(); chooseExit(x); });
        });
        l.addView(chips, gap(12));
        Store.Exit next = Store.next(this, Engine.compute(Store.load(this), now, ZoneId.systemDefault()), now, Store.testing(this));
        boolean rota = !Store.prefs(this).getString("salidas", "").isEmpty();
        long set = next == null || next.auto ? 0 : next.at;
        java.time.LocalDateTime out = next != null && next.auto && !next.untimed && !Store.testing(this) ? Agenda.local(next.at) : null;
        Turnos turns = Agenda.load(this);
        boolean moved = out != null && turns.moved(out);
        if (moved) l.addView(choice(Engine.clock(next.at) + ", solo ese día", true, d::dismiss), gap(12));
        if (rota) l.addView(choice(moved ? "La hora de siempre" : "Según el cuadrante", next != null && next.auto && !moved, () -> {
            if (moved) { turns.unmove(out); Agenda.save(this, turns); }
            Store.setExit(this, 0, ""); Agenda.refresh(this); d.dismiss(); refresh();
        }), gap(moved ? 8 : 12));
        List<Store.Route> routes = Store.routes(this);
        for (Store.Route r : routes) {
            long t = at(day, r.minute);
            boolean on = t == set && r.name.equals(Store.exitName(this, Store.testing(this)));
            LinearLayout c = choice(r.name, on, () -> setExit(d, t, r.name));
            LinearLayout.LayoutParams tp = lp(dp(24), dp(24), 0);
            tp.setMarginEnd(dp(8));
            c.addView(truck(on ? LINK : RingView.DIM), 0, tp);
            c.addView(text(r.time(), 18, 0xFFFFFFFF, true));
            l.addView(c, gap(8));
        }
        if (routes.isEmpty() && !rota) {
            TextView v = text("Guarda tus rutas una vez y aquí las eliges con un toque.", 15, RingView.DIM, false);
            l.addView(v, gap(14));
        }
        l.addView(choice("Otra hora…", false, () -> Hora.pick(this, "¿A qué hora sales?", moved ? out.getHour() * 60 + out.getMinute() : 8 * 60, false, m -> setExit(d, at(day, m), ""))), gap(8));
        if (!rota) l.addView(choice("Aún no lo sé", false, () -> { Store.setExit(this, 0, ""); d.dismiss(); refresh(); }), gap(8));
        TextView e = (TextView) link(routes.isEmpty() ? "+ Añadir una ruta" : "Editar mis rutas", LINK, () -> { d.dismiss(); if (Store.routes(this).isEmpty()) editRoute(-1); else editRoutes(); });
        e.setGravity(Gravity.CENTER);
        l.addView(e, gap(6));
        TextView q = (TextView) link("Mi cuadrante", LINK, () -> { d.dismiss(); rota(false); });
        q.setGravity(Gravity.CENTER);
        l.addView(q);
        d.show(); Noche.paint(this, d);
        d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
    }

    private void dayChip(LinearLayout to, String s, boolean on, Runnable r) {
        TextView t = text(s, 14, on ? DARK : 0xFFFFFFFF, true);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(1);
        t.setBackground(box(on ? LINK : 0xFF262C34));
        t.setSelected(on);
        t.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams p = lp(0, dp(42), 1);
        p.setMarginEnd(dp(6));
        to.addView(t, p);
    }

    private LinearLayout choice(String s, boolean on, Runnable r) {
        LinearLayout c = new LinearLayout(this);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(dp(14), 0, dp(14), 0);
        c.setMinimumHeight(dp(54));
        GradientDrawable g = box(0xFF20262D);
        if (on) g.setStroke(dp(2), Estilo.c(LINK));
        c.setBackground(g);
        TextView t = text(s, 17, 0xFFFFFFFF, true);
        t.setPadding(dp(4), 0, dp(10), 0);
        c.addView(t, lp(0, -2, 1));
        c.setOnClickListener(v -> r.run());
        return c;
    }

    private void setExit(AlertDialog d, long t, String name) {
        if (t <= Store.now(this)) { toast("Esa hora ya ha pasado. Elige otro día."); return; }
        Store.setExit(this, t, name);
        if (!Store.testing(this)) Agenda.refresh(this);
        d.dismiss();
        refresh();
    }

    private void editRoutes() {
        List<Store.Route> l = Store.routes(this);
        String[] n = new String[l.size()];
        for (int i = 0; i < n.length; i++) n[i] = l.get(i).time() + "   " + l.get(i).name;
        new Ventana(this).setTitle("Mis rutas").setItems(n, (d, i) -> editRoute(i))
                .setPositiveButton("Listo", (d, w) -> chooseExit()).setNeutralButton("Añadir", (d, w) -> editRoute(-1)).show();
    }

    /** i < 0: una nueva. */
    private void editRoute(int i) {
        List<Store.Route> l = Store.routes(this);
        Store.Route old = i < 0 ? null : l.get(i);
        int[] minute = {old == null ? 8 * 60 : old.minute};
        LinearLayout c = column();
        android.widget.EditText name = new android.widget.EditText(this);
        name.setHint("Nombre de la ruta");
        name.setSingleLine(true);
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(24)});
        name.setText(old == null ? "" : old.name);
        c.addView(name);
        TextView hour = text("Sale a las " + new Store.Route("", minute[0]).time() + "  ›", 18, LINK, true);
        hour.setGravity(Gravity.CENTER_VERTICAL);
        hour.setMinHeight(dp(56));
        hour.setOnClickListener(v -> Hora.pick(this, "¿A qué hora sale?", minute[0], false, m -> {
            minute[0] = m;
            hour.setText("Sale a las " + new Store.Route("", minute[0]).time() + "  ›");
        }));
        c.addView(hour);
        Ventana b = new Ventana(this);
        b.field(name);
        b.setTitle(old == null ? "Nueva ruta" : "Cambiar ruta").setView(c)
                .setPositiveButton("Guardar", (d, w) -> {
                    String s = name.getText().toString().trim();
                    if (old != null) l.remove(i);
                    l.add(new Store.Route(s.isEmpty() ? "Ruta " + (l.size() + 1) : s, minute[0]));
                    Store.setRoutes(this, l);
                    editRoutes();
                }).setNegativeButton("Cancelar", null);
        if (old != null) b.setNeutralButton("Borrar", (d, w) -> { l.remove(i); Store.setRoutes(this, l); if (l.isEmpty()) chooseExit(); else editRoutes(); });
        b.show();
    }

    private void showCards(List<Engine.Ev> evs, Engine.Status s, long now) {
        cards.removeAllViews();
        long work = 0;
        if (s.van && s.dayStart >= 0) for (Engine.Block b : Engine.blocks(evs, s, now)) if (b.gap == null) { if (b.open) work = b.total[Engine.WORK]; break; }
        boolean more = s.dayLimit > 9 * Engine.H, today = s.dayStart < 0 || sameDay(s.dayStart, now);
        long lim = more && s.dayDrive > 9 * Engine.H ? s.dayLimit : 9 * Engine.H;
        if (s.van && s.dayDrive == 0) card(true, today ? "Trabajo de hoy" : "Trabajo, jornada", Engine.hm(work, false), "sin tacógrafo", work / (13f * Engine.H), RingView.COLORS[Engine.WORK], false);
        else card(true, today ? "Conducción de hoy" : "Última conducción", Engine.hm(s.dayDrive, false),
                lim > 9 * Engine.H ? "de 10:00\n(día ampliado)" : more ? "de 9:00\n(10:00 si amplías)" : "de 9:00\n(sin ampliaciones)",
                s.dayDrive / (float) lim, RingView.COLORS[Engine.DRIVE], s.dayDrive > lim);
        int green = RingView.COLORS[Engine.REST];
        if (s.act == Engine.REST) {
            StringBuilder b = new StringBuilder();
            for (Engine.Mark m : s.marks) {
                long d = m.at - s.actStart;
                if (d == 9 * Engine.H || d == 11 * Engine.H) b.append(b.length() > 0 ? "\n" : "")
                        .append(d / Engine.H).append(" h a las ").append(Engine.clock(m.at));
            }
            card(false, "Descanso actual", Engine.hm(s.elapsed, false),
                    s.elapsed >= 11 * Engine.H ? "Descanso diario\nhecho" : b.toString(), s.elapsed / (11f * Engine.H), green, false);
        } else if (s.restNormalBy >= 0) {
            boolean two = s.restNormalBy < s.restReducedBy, late = now > s.restNormalBy;
            long by = two && late ? s.restReducedBy : s.restNormalBy;
            String sub = s.split ? "para hacer 9 h\n(3 h ya hechas)" : !two ? "para hacer 11 h"
                    : late ? "para hacer 9 h\n(11 h ya no cabe)" : "para hacer 11 h\n(" + Engine.clock(s.restReducedBy) + " si haces 9 h)";
            card(false, "Empezar descanso", Engine.clock(by), sub, (now - s.dayStart) / (float) (by - s.dayStart), green, now > by);
        }
    }

    private static String fmt(String pattern, long t) {
        return DateTimeFormatter.ofPattern(pattern, new Locale("es")).format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()));
    }

    private static boolean sameDay(long a, long b) { return fmt("yyyyMMdd", a).equals(fmt("yyyyMMdd", b)); }

    /** Actividades por jornadas, plegadas salvo la ultima, con los descansos largos entre medias. */
    private void showHistory(List<Engine.Ev> evs, Engine.Status s, long now) {
        history.removeAllViews();
        trucks = Agenda.trucks(this);
        List<Engine.Block> all = Engine.blocks(evs, s, now);
        boolean latest = true;
        for (int i = 0; i < Math.min(all.size(), blocksShown); i++) {
            Engine.Block b = all.get(i);
            LinearLayout.LayoutParams p = gap(8);
            if (b.gap != null) { history.addView(separator(b), p); continue; }
            history.addView(shift(b, latest != flipped.contains(b.from), now), p);
            latest = false;
        }
        if (all.size() > blocksShown) history.addView(link("Ver anteriores", LINK, () -> { blocksShown += 14; shown = ""; refresh(); }));
    }

    private View separator(Engine.Block b) {
        Engine.Ev e = b.evs.get(0);
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setMinimumHeight(dp(58));
        View bar = new View(this);
        bar.setBackgroundColor(RingView.COLORS[e.type]);
        l.addView(bar, lp(dp(4), dp(44), 0));
        LinearLayout.LayoutParams ip = lp(dp(22), dp(22), 0);
        ip.setMargins(dp(12), 0, dp(12), 0);
        l.addView(icon(e.type, RingView.COLORS[e.type]), ip);
        LinearLayout t = column();
        t.addView(text(b.gap, 15, 0xFFFFFFFF, true));
        t.addView(text(fmt("EEE HH:mm", b.from) + " → " + (b.open ? "ahora" : fmt("EEE HH:mm", b.to)), 14, RingView.DIM, false));
        l.addView(t, lp(0, -2, 1));
        TextView d = text(Engine.hm(b.to - b.from, false), 17, 0xFFFFFFFF, true);
        d.setPadding(dp(8), 0, dp(14), 0);
        l.addView(d);
        l.setOnClickListener(v -> edit(e));
        return l;
    }

    /** Las letras de lo que llevo en esa jornada: lo que apunta la tarjeta, lo elegido o, si el cuadrante lo dice, «Furgón». */
    private String tag(Engine.Block b) {
        if (Store.testing(this)) return "";
        java.util.Set<String> l = new java.util.LinkedHashSet<>();
        for (Card.Vehicle v : trucks) if (v.first < b.to && v.last > b.from) l.add(Dias.letters(Dias.plate(v.plate)));
        java.time.LocalDateTime at = Agenda.local(b.from);
        // El furgon no sale en la tarjeta.
        boolean card = !l.isEmpty();
        for (Dias.Use u : dias.uses(rota.day(at))) if (!card || dias.van(u.plate)) l.add(Dias.letters(u.plate));
        l.remove("");
        if (!l.isEmpty()) return String.join("\n", l);
        Turnos.Shift s = b.total[Engine.DRIVE] > 0 ? null : rota.at(at);
        return s != null && rota.van(s) ? "Furgón" : "";
    }

    private View shift(Engine.Block b, boolean unfolded, long now) {
        LinearLayout c = column();
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        c.setBackground(box(0xFF171C22));
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout t = column();
        t.addView(text(b.open || sameDay(b.from, now) ? "Jornada de hoy"
                : "Jornada del " + fmt(fmt("MM", b.from).equals(fmt("MM", now)) ? "EEEE d" : "EEEE d 'de' MMMM", b.from), 17, 0xFFFFFFFF, true));
        t.addView(text(b.open ? fmt("EEE d", b.from) + ", desde las " + Engine.clock(b.from)
                : Engine.clock(b.from) + " → " + (sameDay(b.from, b.to) ? "" : fmt("EEE", b.to) + " ") + Engine.clock(b.to), 14, RingView.DIM, false));
        head.addView(t, lp(0, -2, 1));
        ImageView arrow = new ImageView(this);
        arrow.setImageResource(R.drawable.ic_flecha);
        arrow.setRotation(unfolded ? 180 : 0);
        arrow.setContentDescription(unfolded ? "Plegar" : "Desplegar");
        String tag = tag(b);
        if (!tag.isEmpty()) {
            boolean furgon = tag.equals("Furgón") || dias.van(tag);
            TextView g = text(tag, 14, Estilo.car(furgon), true);
            if (tag.contains("\n")) {
                android.text.SpannableString two = new android.text.SpannableString(tag);
                int from = 0;
                for (String one : tag.split("\n")) { two.setSpan(new android.text.style.ForegroundColorSpan(Estilo.c(Estilo.car(dias.van(one)))), from, from + one.length(), 0); from += one.length() + 1; }
                g.setText(two);
            }
            g.setPadding(dp(9), dp(4), dp(9), dp(4));
            g.setGravity(Gravity.END);
            GradientDrawable o = box(0);
            o.setCornerRadius(dp(8));
            o.setStroke(dp(1), Estilo.c(Estilo.car(furgon)) & 0xFFFFFF | 0x66000000);
            g.setBackground(o);
            LinearLayout.LayoutParams gp = lp(-2, -2, 0);
            gp.setMarginEnd(dp(8));
            head.addView(g, gp);
        }
        head.addView(arrow, lp(dp(24), dp(24), 0));
        c.addView(head);
        java.time.LocalDate on = rota.day(Agenda.local(b.from));
        if (tag.contains("\n")) for (Dias.Use u : dias.spans(on, Dias.minutes(on, Agenda.local(b.from)), b.open ? Dias.NO : Dias.minutes(on, Agenda.local(b.to))))
            if (!u.hours().isEmpty()) c.addView(text(Dias.letters(u.plate) + "  " + u.hours(), 15, Estilo.car(dias.van(u.plate)), true));
        LinearLayout sums = new LinearLayout(this);
        sums.setGravity(Gravity.CENTER_VERTICAL);
        sums.setPadding(0, dp(8), 0, 0);
        for (int type : new int[]{Engine.DRIVE, Engine.WORK, Engine.AVAIL, Engine.REST, Engine.UNKNOWN}) {
            if (b.total[type] == 0) continue;
            sums.addView(icon(type, RingView.COLORS[type]), lp(dp(19), dp(19), 0));
            TextView v = text(Engine.hm(b.total[type], false), 15.5f, 0xFFFFFFFF, true);
            v.setPadding(dp(6), 0, dp(14), 0);
            sums.addView(v);
        }
        c.addView(sums);
        View.OnClickListener fold = v -> {
            if (!flipped.remove(b.from)) flipped.add(b.from);
            shown = "";
            refresh();
        };
        c.setOnClickListener(fold);
        if (!unfolded) return c;
        View rule = new View(this);
        rule.setBackgroundColor(Estilo.c(0xFF2A313A));
        LinearLayout.LayoutParams rp = lp(-1, Math.max(1, dp(1)), 0);
        rp.setMargins(0, dp(12), 0, dp(2));
        c.addView(rule, rp);
        for (int i = b.evs.size() - 1; i >= 0; i--) {
            Engine.Ev e = b.evs.get(i);
            LinearLayout l = new LinearLayout(this);
            l.setGravity(Gravity.CENTER_VERTICAL);
            l.setMinimumHeight(dp(46));
            TextView at = text(Engine.clock(e.start), 15, RingView.DIM, false);
            at.setMinWidth(dp(54));
            l.addView(at);
            l.addView(icon(e.type, RingView.COLORS[e.type]), lp(dp(21), dp(21), 0));
            TextView n = text(Engine.NAMES[e.type] + (e.crew ? " (equipo)" : ""), 16, 0xFFFFFFFF, false);
            n.setPadding(dp(11), 0, dp(8), 0);
            l.addView(n);
            if (b.open && i == b.evs.size() - 1) {
                TextView live = text("ahora", 12, DARK, true);
                live.setPadding(dp(7), dp(2), dp(7), dp(2));
                live.setBackground(box(RingView.COLORS[e.type]));
                l.addView(live);
            }
            TextView d = text(Engine.hm(b.end(i) - e.start, false), 16, 0xFFFFFFFF, true);
            d.setGravity(Gravity.END);
            l.addView(d, lp(0, -2, 1));
            l.setOnClickListener(v -> edit(e));
            c.addView(l);
            // La lista va hacia atras: al pasar de medianoche se dice de que dia es lo que sigue.
            if (i > 0 && !sameDay(b.evs.get(i - 1).start, e.start))
                c.addView(text(fmt("EEEE d", b.evs.get(i - 1).start), 14, RingView.DIM, true));
        }
        return c;
    }

    /** Pone el ultimo descanso con inicio y fin, sin tocar lo que ya haya fuera de ese rato. */
    private void lastRest() {
        toast("Elige cuándo empezó el descanso");
        pick(Store.now(this), from -> new Ventana(this).setTitle("¿Ya terminó ese descanso?")
                .setNegativeButton("Sigo descansando", (d, w) -> {
                    List<Engine.Ev> l = Store.load(this);
                    for (Engine.Ev e : l) if (e.start > from && e.type != Engine.REST) {
                        toast("Tienes actividades marcadas después de esa hora");
                        return;
                    }
                    l.add(new Engine.Ev(Engine.REST, from));
                    Store.save(this, l);
                    refresh();
                })
                .setPositiveButton("Sí, ya terminó", (d, w) -> {
                    toast("Elige cuándo terminó");
                    pick(Store.now(this), to -> {
                        if (to <= from) { toast("El final debe ser posterior al inicio"); return; }
                        List<Engine.Ev> l = Store.load(this);
                        boolean known = false;
                        for (Engine.Ev e : l) known |= e.start <= to;
                        if (known) { Store.save(this, Engine.insertRest(l, from, to, Engine.WORK)); refresh(); return; }
                        new Ventana(this).setTitle("¿Qué hiciste al terminar?")
                                .setItems(Arrays.copyOf(Engine.NAMES, 3), (x, t) -> {
                                    Store.save(this, Engine.insertRest(l, from, to, t));
                                    refresh();
                                }).show();
                    });
                }).show());
    }

    private void edit(Engine.Ev e) {
        new Ventana(this).setTitle(Engine.NAMES[e.type] + ", " + day(e.start))
                .setItems(new String[]{"Cambiar hora de inicio", "Cambiar actividad", "Borrar"}, (d, w) -> {
                    if (w == 0) pick(e.start, t -> replace(e, new Engine.Ev(e.type, t, e.crew)));
                    else if (w == 1) chooseType(t -> replace(e, new Engine.Ev(t, e.start, e.crew)));
                    else replace(e, null);
                }).setNegativeButton("Cancelar", null).show();
    }

    private void replace(Engine.Ev old, Engine.Ev neu) {
        List<Engine.Ev> l = Store.load(this);
        int at = -1;
        for (int i = 0; i < l.size(); i++) if (l.get(i).start == old.start) at = i;
        if (at < 0) return;
        if (neu != null && ((at > 0 && neu.start <= l.get(at - 1).start)
                || (at + 1 < l.size() && neu.start >= l.get(at + 1).start))) {
            toast("La hora debe quedar entre la actividad anterior y la siguiente");
            return;
        }
        l.remove(at);
        if (neu != null) l.add(neu);
        Store.save(this, l);
        refresh();
    }

    private void chooseType(IntConsumer done) {
        new Ventana(this).setTitle("¿Qué actividad?")
                .setItems(Arrays.copyOf(Engine.NAMES, 4), (d, t) -> done.accept(t)).show();
    }

    private void addPast() {
        chooseType(type ->
                pick(Store.now(this), t -> {
                    List<Engine.Ev> l = Store.load(this);
                    l.add(new Engine.Ev(type, t));
                    Store.save(this, l);
                    refresh();
                }));
    }

    private void pick(long initial, LongConsumer done) {
        ZonedDateTime z = Instant.ofEpochMilli(initial).atZone(ZoneId.systemDefault());
        java.time.LocalDate today = Instant.ofEpochMilli(Store.now(this)).atZone(ZoneId.systemDefault()).toLocalDate();
        Fecha.pick(this, "¿Qué día?", z.toLocalDate(), today.minusDays(35), today, day -> Hora.pick(this, "¿A qué hora?", z.getHour() * 60 + z.getMinute(), true, m -> {
            long t = at(day, m);
            if (t > Store.now(this)) toast("Esa hora aún no ha llegado");
            else if (t < Store.now(this) - Store.KEEP) toast("Solo se guardan los últimos 35 días");
            else done.accept(t);
        }));
    }

    private void message(String title, String body) {
        if (!isFinishing() && !isDestroyed())
            new Ventana(this).setTitle(title).setMessage(body).setPositiveButton("Vale", null).show();
    }

    private void readCard() {
        UsbDevice d = Reader.find(this);
        if (d == null) {
            message("No veo ningún lector", "Conecta el lector al móvil, con un adaptador USB-C si hace falta, y mete la "
                    + "tarjeta. Si no aparece, busca OTG en los ajustes del móvil o prueba otro adaptador.");
            return;
        }
        Reader.withPermission(this, d, () -> readFrom(d),
                () -> message("Falta el permiso", "Sin permiso para usar el lector no se puede leer la tarjeta."));
    }

    private void readFrom(UsbDevice d) {
        if (isFinishing() || isDestroyed()) return;
        AlertDialog wait = new Ventana(this).setTitle("Leyendo la tarjeta")
                .setMessage("No la saques. Puede tardar un minuto.").setCancelable(false).show();
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(() -> {
            Card.Result r = null; String error = null;
            try {
                r = Reader.read(this, d, n -> h.post(() -> Ventana.say(wait, "No la saques. Días leídos: " + n)));
            } catch (Exception e) { error = e.getMessage() == null ? e.toString() : e.getMessage(); }
            final Card.Result res = r; final String err = error;
            h.post(() -> {
                getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                if (isFinishing() || isDestroyed()) return;
                wait.dismiss();
                if (res == null) message("No se ha podido leer", err); else confirm(res);
            });
        }).start();
    }

    /** Enseña lo leido y los huecos antes de cambiar nada. */
    private void confirm(Card.Result r) {
        List<Engine.Ev> l = Card.merge(r, Store.load(this));
        StringBuilder b = new StringBuilder("Días con registro: " + r.days + "\nÚltimo dato de la tarjeta: " + day(r.end));
        if (r.crew) b.append("\n\nHay jornadas en equipo. Quedan marcadas así.");
        int gaps = 0;
        StringBuilder g = new StringBuilder();
        for (int i = l.size() - 1; i >= 0; i--) {
            if (l.get(i).type != Engine.UNKNOWN) continue;
            long end = i + 1 < l.size() ? l.get(i + 1).start : Store.now(this);
            if (++gaps <= 8) g.append("\n• ").append(day(l.get(i).start)).append("  (")
                    .append(Engine.hm(end - l.get(i).start, false)).append(" h)");
        }
        Ventana a = new Ventana(this).setTitle("Tarjeta leída").setNegativeButton("Cancelar", null);
        if (gaps == 0) a.setPositiveButton("Importar", (d, w) -> store(l, r));
        else {
            b.append("\n\nHuecos sin registrar: ").append(gaps).append(g);
            if (gaps > 8) b.append("\n• y ").append(gaps - 8).append(" más antiguos");
            String vans = vansIn(l);
            if (!vans.isEmpty()) b.append("\n\nOjo: según el cuadrante, esos días ibas con furgón y no los has marcado: ").append(vans).append(". No son descanso.");
            b.append("\n\n¿Estabas descansando en todos? Si no, impórtalos sin registrar y corrige cada uno en la lista.");
            a.setPositiveButton("Sí, descanso", (d, w) -> store(Card.gapsAsRest(l), r));
            a.setNeutralButton("Sin registrar", (d, w) -> store(l, r));
        }
        a.setMessage(b).show();
    }

    /** Dias de furgon del cuadrante que caen en huecos sin registrar. */
    private String vansIn(List<Engine.Ev> l) {
        Turnos t = Agenda.load(this);
        List<String> r = new java.util.ArrayList<>();
        for (Turnos.Shift s : t.days.values()) {
            if (!t.van(s)) continue;
            java.time.LocalDateTime at = t.start(s);
            long x = (at == null ? s.date.atTime(9, 0) : at.plusHours(2)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            if (x > Store.now(this)) continue;
            Engine.Ev in = null;
            for (Engine.Ev e : l) if (e.start <= x) in = e;
            if (in != null && in.type == Engine.UNKNOWN) r.add(CHIP.format(s.date).replace(".", ""));
        }
        return Widget.join(r);
    }

    private void store(List<Engine.Ev> l, Card.Result r) {
        List<long[]> m = Estilo.shows("compara") && !Store.testing(this) ? Card.missed(Store.load(this), l, r.end) : java.util.Collections.emptyList();
        if (!Store.testing(this)) Agenda.addTrucks(this, r.vehicles);
        shown = "";
        Store.save(this, l);
        refresh();
        toast("Tarjeta importada");
        if (!m.isEmpty()) missed(m);
    }

    /** Lo que se escapo al marcar, de lo mas reciente a lo mas antiguo. Ya queda corregido con lo de la tarjeta. */
    private void missed(List<long[]> l) {
        StringBuilder b = new StringBuilder("Ya está corregido con lo que dice la tarjeta.");
        long drive = 0;
        for (long[] x : l) if (x[3] == Engine.DRIVE) drive += x[1] - x[0];
        if (drive > 0) b.append(" Conducción sin marcar: ").append(Engine.hm(drive, false)).append(" h.");
        for (int i = l.size() - 1; i >= 0 && i >= l.size() - 12; i--) {
            long[] x = l.get(i);
            b.append("\n\n").append(day(x[0])).append(" – ").append(Engine.clock(x[1])).append("\nMarcaste ").append(Engine.NAMES[(int) x[2]].toLowerCase(CuadranteActivity.ES))
                    .append(" y era ").append(Engine.NAMES[(int) x[3]].toLowerCase(CuadranteActivity.ES)).append(".");
        }
        if (l.size() > 12) b.append("\n\nY ").append(l.size() - 12).append(" más antiguos.");
        message("Donde se te escapó algo", b.toString());
    }

    private void autoUpdate() { Update.plan(this); Update.run(this, false, false, r -> updated(r, false)); }

    private void updated(int r, boolean asked) {
        if (isFinishing() || isDestroyed()) return;
        if (r == Update.AVAILABLE) {
            if (!asked && offered) return;
            offered = true;
            new Ventana(this).setTitle("Hay una versión nueva")
                    .setMessage("Se descarga de GitHub y Android te pedirá confirmación. La app se cierra un momento, pero no pierdes nada y la cuenta sigue.")
                    .setPositiveButton("Actualizar", (d, w) -> {
                        toast("Descargando…");
                        Update.run(this, true, true, x -> updated(x, true));
                    }).setNegativeButton("Ahora no", null).show();
        } else if (r == Update.NEEDS_PERMISSION) {
            new Ventana(this).setTitle("Falta un permiso")
                    .setMessage("Permite a Descansos instalar sus actualizaciones y vuelve a pulsar Actualizar. Solo hace falta una vez.")
                    .setPositiveButton("Permitir", (d, w) -> { if (!Update.askPermission(this)) toast("No se puede abrir ese ajuste"); })
                    .setNegativeButton("Ahora no", null).show();
        } else if (r == Update.STARTED) offered = false;
        else if (asked && r == Update.FAILED) new Ventana(this).setTitle("No se ha podido actualizar").setMessage(Update.why)
                .setPositiveButton("Reintentar", (d, w) -> { toast("Descargando…"); Update.run(this, true, true, x -> updated(x, true)); }).setNegativeButton("Cerrar", null).show();
        else if (asked) toast("Ya tienes la última versión");
    }

    private boolean offered;

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { Alerts.schedule(this); }
    private final int look = Estilo.turn;
    /** Recien abierta, o abierta a proposito en esta pantalla. */
    private boolean fresh;
    @Override protected void onResume() { super.onResume(); if (look != Estilo.turn) { recreate(); return; } if (!fresh && Estilo.stale() && Estilo.opens(this) == Nav.SHIFTS) shifts(); else if (Paso.left()) { Nav.select(bar, tab); Paso.enter(tabs[tab], tab); } fresh = false; if (Copias.pending != null) { String s = Copias.pending; Copias.pending = null; Copias.offer(this, s); } Ask.open = true; Sync.pull(this); autoUpdate(); Novedades.check(this); Alerts.back(this); Alerts.schedule(this); h.post(tick); }
    @Override protected void onPause() { Estilo.leave(); Paso.finish(); Ask.open = false; h.removeCallbacks(tick); super.onPause(); }
}
