package es.tacografo.descansos;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.graphics.Typeface;
import android.hardware.usb.UsbDevice;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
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

public class MainActivity extends Activity {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", new Locale("es"));
    private final Handler h = new Handler(Looper.getMainLooper());
    private RingView ring;
    private LinearLayout info, history;
    private final TextView[] buttons = new TextView[4];
    private long shown = -1;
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
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private GradientDrawable box(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(16));
        return g;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout page = column();
        page.setPadding(dp(16), dp(16), dp(16), dp(32));
        ring = new RingView(this);
        page.addView(ring, lp(-1, dp(290), 0));
        int[] order = {Engine.DRIVE, Engine.REST, Engine.WORK, Engine.AVAIL};
        for (int row = 0; row < 2; row++) {
            LinearLayout line = new LinearLayout(this);
            for (int k = 0; k < 2; k++) {
                int type = order[row * 2 + k];
                TextView t = text(Engine.NAMES[type], 17, 0xFFFFFFFF, true);
                t.setGravity(Gravity.CENTER);
                t.setOnClickListener(v -> { Store.switchTo(this, type); refresh(); });
                buttons[type] = t;
                LinearLayout.LayoutParams p = lp(0, dp(68), 1);
                p.setMargins(dp(4), dp(4), dp(4), dp(4));
                line.addView(t, p);
            }
            page.addView(line);
        }
        page.addView(header("Límites"));
        info = column();
        page.addView(info);
        page.addView(header("Actividades"));
        page.addView(text("Toca una para corregir la hora o borrarla.", 14, RingView.DIM, false));
        TextView card = text("Leer tarjeta de conductor", 17, 0xFF101418, true);
        card.setGravity(Gravity.CENTER);
        card.setBackground(box(RingView.COLORS[Engine.AVAIL]));
        card.setOnClickListener(v -> readCard());
        LinearLayout.LayoutParams cp = lp(-1, dp(56), 0);
        cp.setMargins(0, dp(12), 0, dp(4));
        page.addView(card, cp);
        TextView add = text("+ Añadir actividad pasada", 16, RingView.COLORS[Engine.AVAIL], true);
        add.setGravity(Gravity.CENTER_VERTICAL);
        add.setMinHeight(dp(52));
        add.setOnClickListener(v -> addPast());
        page.addView(add);
        history = column();
        page.addView(history);
        TextView note = text("Ayuda orientativa para conductor en solitario (Reglamento CE 561/2006). La tarjeta solo se lee, no se escribe: no sustituye a la descarga legal. No "
                + "calcula compensaciones de descansos semanales. Lo que vale es lo que registra el tacógrafo. "
                + "Cambia de actividad con el vehículo parado.", 13, RingView.DIM, false);
        note.setPadding(0, dp(20), 0, 0);
        page.addView(note);
        TextView ver = text("Versión 1." + Update.current(this) + "  ·  Buscar actualización", 15, RingView.COLORS[Engine.AVAIL], true);
        ver.setGravity(Gravity.CENTER_VERTICAL);
        ver.setMinHeight(dp(52));
        ver.setOnClickListener(v -> { toast("Buscando…"); Update.run(this, false, r -> updated(r, true)); });
        page.addView(ver);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF0F1317);
        sv.addView(page);
        setContentView(sv);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    private TextView header(String s) {
        TextView t = text(s, 20, 0xFFFFFFFF, true);
        t.setPadding(0, dp(24), 0, dp(6));
        return t;
    }

    private void row(String a, String b, boolean bad) {
        LinearLayout l = new LinearLayout(this);
        l.setPadding(0, dp(9), 0, dp(9));
        l.addView(text(a, 16, RingView.DIM, false), lp(0, -2, 1));
        TextView v = text(b, 16, bad ? RingView.ALERT : 0xFFFFFFFF, true);
        v.setGravity(Gravity.END);
        l.addView(v);
        info.addView(l);
    }

    private static String day(long t) { return DAY.format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault())); }

    private void refresh() {
        long now = System.currentTimeMillis();
        List<Engine.Ev> evs = Store.load(this);
        Engine.Status s = Engine.compute(evs, now, ZoneId.systemDefault());
        ring.set(s, now);
        for (int i = 0; i < 4; i++) {
            boolean on = !s.empty && s.act == i;
            buttons[i].setBackground(box(on ? RingView.COLORS[i] : RingView.TRACK));
            buttons[i].setTextColor(on ? 0xFF101418 : RingView.COLORS[i]);
        }
        info.removeAllViews();
        if (s.empty) row("Elige tu actividad para empezar", "", false);
        else {
            row("Conducción seguida", Engine.hm(s.cont, true) + " / 4:30", s.cont > Engine.CONT);
            row("Próxima pausa", s.cont == 0 ? "Hecha" : s.first15 ? "30 min (15 ya hechos)" : "45 min o 15 + 30", false);
            row("Conducción de hoy", Engine.hm(s.dayDrive, true) + " / " + s.dayLimit / Engine.H + ":00", s.dayDrive > s.dayLimit);
            row("Días de 10 h esta semana", s.extendedUsed + " / 2", s.extendedUsed > 2);
            if (s.restReducedBy >= 0) {
                if (s.restNormalBy < s.restReducedBy)
                    row("Empezar descanso de 11 h", "antes de " + Engine.clock(s.restNormalBy), now > s.restNormalBy);
                row("Empezar descanso de " + (s.split || s.reducedUsed < 3 ? "9 h" : "11 h"),
                        "antes de " + Engine.clock(s.restReducedBy), now > s.restReducedBy);
            } else row("Descanso diario", "Hecho", false);
            row("Descansos reducidos", s.reducedUsed + " / 3", false);
            row("Descanso semanal", s.weeklyBy < 0 ? "Añade el último" : "antes de " + day(s.weeklyBy),
                    s.weeklyBy >= 0 && now > s.weeklyBy && s.act != Engine.REST);
            row("Conducción esta semana", Engine.hm(s.weekDrive, true) + " / 56:00", s.weekDrive > 56 * Engine.H);
            row("Conducción en dos semanas", Engine.hm(s.fortDrive, true) + " / 90:00", s.fortDrive > 90 * Engine.H);
        }
        if (shown != Store.version(this)) { shown = Store.version(this); showHistory(evs); }
    }

    private void showHistory(List<Engine.Ev> evs) {
        history.removeAllViews();
        for (int i = evs.size() - 1; i >= Math.max(0, evs.size() - 80); i--) {
            Engine.Ev e = evs.get(i);
            LinearLayout l = new LinearLayout(this);
            l.setGravity(Gravity.CENTER_VERTICAL);
            l.setMinimumHeight(dp(52));
            l.addView(text(Engine.NAMES[e.type], 16, RingView.COLORS[e.type], true), lp(0, -2, 1));
            String dur = i + 1 < evs.size() ? "  ·  " + Engine.hm(evs.get(i + 1).start - e.start, false) : "  ·  ahora";
            l.addView(text(day(e.start) + dur, 15, 0xFFFFFFFF, false));
            l.setOnClickListener(v -> edit(e));
            history.addView(l);
        }
    }

    private void edit(Engine.Ev e) {
        new AlertDialog.Builder(this).setTitle(Engine.NAMES[e.type] + ", " + day(e.start))
                .setItems(new String[]{"Cambiar hora de inicio", "Cambiar actividad", "Borrar"}, (d, w) -> {
                    if (w == 0) pick(e.start, t -> replace(e, new Engine.Ev(e.type, t)));
                    else if (w == 1) chooseType(t -> replace(e, new Engine.Ev(t, e.start)));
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
        new AlertDialog.Builder(this).setTitle("¿Qué actividad?")
                .setItems(Arrays.copyOf(Engine.NAMES, 4), (d, t) -> done.accept(t)).show();
    }

    private void addPast() {
        chooseType(type ->
                pick(System.currentTimeMillis(), t -> {
                    List<Engine.Ev> l = Store.load(this);
                    l.add(new Engine.Ev(type, t));
                    Store.save(this, l);
                    refresh();
                }));
    }

    private void pick(long initial, LongConsumer done) {
        ZonedDateTime z = Instant.ofEpochMilli(initial).atZone(ZoneId.systemDefault());
        new DatePickerDialog(this, (v, y, m, d) -> new TimePickerDialog(this, (tv, hh, mm) -> {
            long t = ZonedDateTime.of(y, m + 1, d, hh, mm, 0, 0, ZoneId.systemDefault()).toInstant().toEpochMilli();
            if (t > System.currentTimeMillis()) toast("Esa hora aún no ha llegado");
            else if (t < System.currentTimeMillis() - Store.KEEP) toast("Solo se guardan los últimos 35 días");
            else done.accept(t);
        }, z.getHour(), z.getMinute(), true).show(), z.getYear(), z.getMonthValue() - 1, z.getDayOfMonth()).show();
    }

    private void message(String title, String body) {
        if (!isFinishing() && !isDestroyed())
            new AlertDialog.Builder(this).setTitle(title).setMessage(body).setPositiveButton("Vale", null).show();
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
        AlertDialog wait = new AlertDialog.Builder(this).setTitle("Leyendo la tarjeta")
                .setMessage("No la saques. Puede tardar un minuto.").setCancelable(false).show();
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(() -> {
            Card.Result r = null; String error = null;
            try {
                r = Reader.read(this, d, n -> h.post(() -> wait.setMessage("No la saques. Días leídos: " + n)));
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
        if (r.crew) b.append("\n\nHay conducción en equipo. La app calcula como conductor solo.");
        int gaps = 0;
        StringBuilder g = new StringBuilder();
        for (int i = l.size() - 1; i >= 0; i--) {
            if (l.get(i).type != Engine.UNKNOWN) continue;
            long end = i + 1 < l.size() ? l.get(i + 1).start : System.currentTimeMillis();
            if (++gaps <= 8) g.append("\n• ").append(day(l.get(i).start)).append("  (")
                    .append(Engine.hm(end - l.get(i).start, false)).append(" h)");
        }
        AlertDialog.Builder a = new AlertDialog.Builder(this).setTitle("Tarjeta leída").setNegativeButton("Cancelar", null);
        if (gaps == 0) a.setPositiveButton("Importar", (d, w) -> store(l));
        else {
            b.append("\n\nHuecos sin registrar: ").append(gaps).append(g);
            if (gaps > 8) b.append("\n• y ").append(gaps - 8).append(" más antiguos");
            b.append("\n\n¿Estabas descansando en todos? Si no, impórtalos sin registrar y corrige cada uno en la lista.");
            a.setPositiveButton("Sí, descanso", (d, w) -> store(Card.gapsAsRest(l)));
            a.setNeutralButton("Sin registrar", (d, w) -> store(l));
        }
        a.setMessage(b).show();
    }

    private void store(List<Engine.Ev> l) { Store.save(this, l); refresh(); toast("Tarjeta importada"); }

    private void autoUpdate() { Update.plan(this); Update.run(this, false, r -> updated(r, false)); }

    private void updated(int r, boolean asked) {
        if (isFinishing() || isDestroyed()) return;
        if (r == Update.AVAILABLE) {
            if (!asked && offered) return;
            offered = true;
            new AlertDialog.Builder(this).setTitle("Hay una versión nueva")
                    .setMessage("Se descarga de GitHub y Android te pedirá confirmación.")
                    .setPositiveButton("Actualizar", (d, w) -> {
                        toast("Descargando…");
                        Update.run(this, true, x -> updated(x, true));
                    }).setNegativeButton("Ahora no", null).show();
        } else if (r == Update.NEEDS_PERMISSION) {
            new AlertDialog.Builder(this).setTitle("Falta un permiso")
                    .setMessage("Permite a Descansos instalar sus actualizaciones y vuelve a pulsar Actualizar. Solo hace falta una vez.")
                    .setPositiveButton("Permitir", (d, w) -> { if (!Update.askPermission(this)) toast("No se puede abrir ese ajuste"); })
                    .setNegativeButton("Ahora no", null).show();
        } else if (r == Update.STARTED) offered = false;
        else if (asked) toast(r == Update.NONE ? "Ya tienes la última versión"
                : r == Update.WAIT_DRIVING ? "Hay versión nueva. Actualiza cuando no estés conduciendo" : "No se ha podido comprobar");
    }

    private boolean offered;

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { Alerts.schedule(this); }
    @Override protected void onResume() { super.onResume(); Sync.pull(this); autoUpdate(); Alerts.schedule(this); h.post(tick); }
    @Override protected void onPause() { h.removeCallbacks(tick); super.onPause(); }
}
