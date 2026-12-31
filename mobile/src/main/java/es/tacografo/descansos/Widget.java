package es.tacografo.descansos;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.SizeF;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** «Mis turnos» en la pantalla de inicio: hoy, lo siguiente y la semana. */
public class Widget extends AppWidgetProvider {
    private static final int[] CELL = {R.id.c0, R.id.c1, R.id.c2, R.id.c3, R.id.c4, R.id.c5, R.id.c6}, NUM = {R.id.n0, R.id.n1, R.id.n2, R.id.n3, R.id.n4, R.id.n5, R.id.n6},
            WHAT = {R.id.s0, R.id.s1, R.id.s2, R.id.s3, R.id.s4, R.id.s5, R.id.s6}, HOUR = {R.id.h0, R.id.h1, R.id.h2, R.id.h3, R.id.h4, R.id.h5, R.id.h6}, PLATE = {R.id.p0, R.id.p1, R.id.p2, R.id.p3, R.id.p4, R.id.p5, R.id.p6};
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("EEEE", new Locale("es")), DATE = DateTimeFormatter.ofPattern("EEEE d", new Locale("es")), DOW = DateTimeFormatter.ofPattern("EEE", new Locale("es")),
            FIRST = DateTimeFormatter.ofPattern("d MMM", new Locale("es"));

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { Agenda.refresh(c); }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { m.updateAppWidget(id, sized(c, o)); }

    static void update(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        ComponentName me = new ComponentName(c, Widget.class);
        if (m == null) return;
        small(c, m);
        if (m.getAppWidgetIds(me).length == 0) return;
        for (int id : m.getAppWidgetIds(me)) m.updateAppWidget(id, sized(c, m.getAppWidgetOptions(id)));
        // Al cambiar el dia, en cuanto el movil este despierto.
        long at = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 1000;
        c.getSystemService(AlarmManager.class).set(AlarmManager.RTC, at, PendingIntent.getBroadcast(c, 50,
                new Intent(c, Widget.class).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, m.getAppWidgetIds(me)),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    private static String hour(Turnos t, Turnos.Shift s) {
        int m = t.minute(s);
        return m < 0 ? "" : (t.before(s) ? DOW.format(s.date.minusDays(1)).replace(".", "") + " " : "") + String.format(Locale.ROOT, "%02d:%02d", m / 60, m % 60);
    }

    /** Un dia por su nombre; con numero si es de la semana que viene en adelante. */
    static String name(LocalDate d, LocalDate today) { return (d.toEpochDay() - today.toEpochDay() < 7 ? NAME : DATE).format(d); }

    static String join(List<String> l) {
        return l.isEmpty() ? "" : l.size() == 1 ? l.get(0) : String.join(", ", l.subList(0, l.size() - 1)) + " y " + l.get(l.size() - 1);
    }

    /** Lo que viene despues de hoy, en una frase. */
    static String after(Turnos t, LocalDate today, boolean freeToday) {
        List<String> free = new ArrayList<>();
        LocalDate d = today.plusDays(1);
        Turnos.Shift s = t.on(d);
        while (s != null && s.free && free.size() < 200) { free.add(name(d, today)); d = d.plusDays(1); s = t.on(d); }
        String what = s == null ? "" : (s.service.isEmpty() ? s.maybe.isEmpty() ? "Ruta " + s.route + ", previsto" : "posiblemente " + s.maybe : s.service) + (hour(t, s).isEmpty() ? "" : ", " + hour(t, s));
        // Empieza la noche antes del dia que pone el cuadrante: se dice cuando sale de verdad.
        if (s != null && t.before(s)) {
            LocalDate out = d.minusDays(1);
            int m = t.minute(s);
            return (out.equals(today) ? "Esta noche" : "Vuelves el " + name(out, today) + " por la noche") + ": " + s.service + String.format(Locale.ROOT, ", %02d:%02d", m / 60, m % 60);
        }
        if (freeToday) return s == null ? "" : "Vuelves " + (free.isEmpty() ? "mañana" : "el " + name(d, today)) + ": " + what;
        if (free.isEmpty()) return s == null ? "" : "Mañana: " + what;
        if (t.on(today.plusDays(1)).mark() > 0) return "Mañana: " + t.on(today.plusDays(1)).title();
        return free.size() == 1 ? "Mañana libras" : free.size() > 3 ? "Libras hasta el " + free.get(free.size() - 1) : "Libras " + join(free);
    }

    /** Uno por cada tamaño que puede tener (de pie y tumbado); Android elige. */
    @SuppressWarnings("deprecation") private static RemoteViews sized(Context c, Bundle o) {
        if (Build.VERSION.SDK_INT >= 31) {
            List<SizeF> l = o.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
            Map<SizeF, RemoteViews> m = new HashMap<>();
            if (l != null) for (SizeF x : l) if (m.size() < 4) m.put(x, views(c, x.getWidth(), x.getHeight()));
            if (!m.isEmpty()) return new RemoteViews(m);
        }
        int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        return views(c, w > 0 ? w : 350, h > 0 ? h : 190);
    }

    /** El mismo color, mas intenso y oscuro, para que las letras se lean encima. */
    private static int deep(int color) {
        float[] v = new float[3];
        android.graphics.Color.colorToHSV(color, v);
        v[1] = Math.min(1, v[1] * 1.5f); v[2] = .52f;
        return android.graphics.Color.HSVToColor(v);
    }

    /** Medidas en dp. Arriba, hoy; debajo, las semanas del cuadrante que quepan y, si sobra sitio, la hora de cada dia. Si no cabe ni una entera, se va quitando lo menos importante. */
    private static RemoteViews views(Context c, float wide, float high) {
        Estilo.load(c);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_turnos);
        int link = Estilo.c(Estilo.LINK);
        v.setInt(R.id.todo, "setBackgroundResource", Estilo.widget == 3 ? R.drawable.widget_negro : R.drawable.widget_fondo);
        v.setInt(R.id.camion, "setColorFilter", link);
        v.setTextColor(R.id.ruta, link);
        Turnos t = Agenda.load(c);
        Dias dias = Agenda.dias(c, t);
        LocalDate today = LocalDate.now(), m = Turnos.monday(today);
        Turnos.Shift s = t.on(today);
        float f = Math.max(1, c.getResources().getConfiguration().fontScale), room = high - 28 - 71 * f - 8 - 15 * f;
        boolean small = wide < 270;
        float row = small ? 26 * f : 18 * f + 39; // el numero y dos lineas
        v.setTextViewText(R.id.ruta, s == null || s.route.isEmpty() ? "" : "Ruta " + s.route);
        v.setTextViewText(R.id.hoy, "Hoy, " + NAME.format(today));
        v.setTextViewText(R.id.servicio, t.days.isEmpty() ? "Sin cuadrante" : s == null ? "Sin datos" : s.title());
        v.setTextColor(R.id.servicio, s != null && s.free ? Marca.ink(s.mark()) : 0xFFFFFFFF);
        // El fondo, del color del turno de hoy: el mismo que tiene en la pantalla Turnos.
        int color = s == null ? 0 : s.free ? Marca.ink(s.mark()) : s.service.isEmpty() ? 0 : CuadranteActivity.tint(t, s.service);
        if (Estilo.widget > 0) color = Estilo.widget == 1 ? link : 0;
        v.setViewVisibility(R.id.brillo, color == 0 ? View.GONE : View.VISIBLE);
        if (color != 0) v.setInt(R.id.brillo, "setColorFilter", deep(color));
        v.setTextViewText(R.id.hora, s == null ? "" : hour(t, s));
        String next = t.days.isEmpty() ? FamiliaActivity.on(c) ? "Abre el archivo que te manden" : "Toca para leer la foto" : after(t, today, s != null && s.free);
        boolean more = !next.isEmpty() && (room >= row + 5 || t.days.isEmpty()), head = true;
        if (!more) room += 22 * f;
        if (room < row + 5) { head = false; room += 20 * f; }
        v.setTextViewText(R.id.luego, next);
        v.setViewVisibility(R.id.luego, more ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.cab, head ? View.VISIBLE : View.GONE);
        boolean what = !small && room >= 18 * f + 21, plate = !small && room >= row;
        // Mas alla del cuadrante solo hay rutas supuestas: como mucho se enseña la semana que viene.
        int known = 1;
        while (known < 10 && t.sure(m.plusDays(7 * known))) known++;
        if (known == 1 && t.on(m.plusDays(7)) != null) known = 2;
        int weeks = Math.max(1, Math.min(known, (int) (room / (row + 5))));
        float each = room / weeks - 5;
        boolean time = plate && each >= row + 15;
        v.removeAllViews(R.id.semanas);
        for (int k = 0; k < weeks; k++) {
            RemoteViews w = new RemoteViews(c.getPackageName(), R.layout.widget_semana);
            for (int i = 0; i < 7; i++) {
                LocalDate d = m.plusDays(7 * k + i);
                day(w, i, t, dias, d, today, what, plate);
                if (!Calendario.on(c, d).isEmpty()) w.setTextColor(NUM[i], Calendario.RED);
                // En una casilla alta, el numero crece; «1 ene» no, que no cabe.
                if (each > 85 && !small && d.getDayOfMonth() > 1) w.setTextViewTextSize(NUM[i], TypedValue.COMPLEX_UNIT_SP, each > 120 ? 24 : 19);
                Turnos.Shift x = t.on(d);
                String at = x == null || !time ? "" : hour(t, x);
                w.setTextViewText(HOUR[i], at);
                w.setViewVisibility(HOUR[i], at.isEmpty() ? View.GONE : View.VISIBLE);
            }
            v.addView(R.id.semanas, w);
        }
        v.setOnClickPendingIntent(R.id.todo, PendingIntent.getActivity(c, 51, new Intent(c, CuadranteActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return v;
    }

    /** Una casilla, como las de la pantalla Turnos. */
    private static void day(RemoteViews w, int i, Turnos t, Dias dias, LocalDate d, LocalDate today, boolean what, boolean plate) {
        Turnos.Shift x = t.on(d);
        boolean free = x != null && x.free, sure = x != null && !x.expected, now = d.equals(today);
        int green = free ? Marca.ink(x.mark()) : 0, amber = RingView.COLORS[Engine.WORK];
        w.setInt(CELL[i], "setBackgroundResource", free ? sure || now ? Marca.cell(x.mark(), now) : R.drawable.dia_prev_libre
                : now ? R.drawable.dia_hoy : sure ? R.drawable.dia : R.drawable.dia_prev);
        w.setTextViewText(NUM[i], d.getDayOfMonth() == 1 ? FIRST.format(d).replace(".", "") : "" + d.getDayOfMonth());
        w.setTextColor(NUM[i], free ? green : sure ? 0xFFFFFFFF : RingView.DIM);
        String s = x == null ? "" : x.brief();
        w.setTextViewText(WHAT[i], s);
        w.setTextColor(WHAT[i], free ? green : x == null ? RingView.DIM : CuadranteActivity.ink(t, x));
        w.setViewVisibility(WHAT[i], what && !s.isEmpty() ? View.VISIBLE : View.GONE);
        String p = dias.of(d, t), l = Dias.letters(p);
        if (l.isEmpty() && x != null && t.van(x)) l = "Furgón";
        w.setTextViewText(PLATE[i], dias.marks(d).size() > 1 ? String.join(" ", dias.marks(d)) : l);
        w.setTextColor(PLATE[i], l.equals("Furgón") || dias.van(p) ? amber : d.isAfter(today) && dias.known(d).isEmpty() ? CuadranteActivity.MAYBE : 0xFFC9D1DA);
        w.setViewVisibility(PLATE[i], plate && !l.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // --- Los pequeños: la proxima salida y la cuenta atras ---

    /** Cuadrado o, si no hay alto, en una tira. */
    public static class Salida extends AppWidgetProvider {
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { Agenda.refresh(c); }
        @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { small(c, m); }
    }

    public static class Cuenta extends AppWidgetProvider {
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { Agenda.refresh(c); }
        @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { small(c, m); }
    }

    private static void small(Context c, AppWidgetManager m) {
        int[] out = m.getAppWidgetIds(new ComponentName(c, Salida.class)), left = m.getAppWidgetIds(new ComponentName(c, Cuenta.class));
        if (out.length == 0 && left.length == 0) return;
        Estilo.load(c);
        long now = System.currentTimeMillis();
        Engine.Status s = Engine.compute(Store.real(c), now, ZoneId.systemDefault());
        for (int id : out) m.updateAppWidget(id, exit(c, strip(m, id), s, now));
        for (int id : left) m.updateAppWidget(id, count(c, strip(m, id), s, now));
    }

    private static boolean strip(AppWidgetManager m, int id) {
        int h = m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        return h > 0 && h < 105;
    }

    private static RemoteViews base(Context c, boolean strip, int color, Class<?> to, int code) {
        RemoteViews v = new RemoteViews(c.getPackageName(), strip ? R.layout.widget_tira : R.layout.widget_pequeno);
        v.setInt(R.id.todo, "setBackgroundResource", Estilo.widget == 3 ? R.drawable.widget_negro : R.drawable.widget_fondo);
        if (Estilo.widget > 0) color = Estilo.widget == 1 ? Estilo.c(Estilo.LINK) : 0;
        v.setViewVisibility(R.id.brillo, color == 0 ? View.GONE : View.VISIBLE);
        if (color != 0) v.setInt(R.id.brillo, "setColorFilter", deep(color));
        v.setOnClickPendingIntent(R.id.todo, PendingIntent.getActivity(c, code, new Intent(c, to), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return v;
    }

    private static void line(RemoteViews v, int id, String s) {
        v.setTextViewText(id, s);
        v.setViewVisibility(id, s.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private static RemoteViews exit(Context c, boolean strip, Engine.Status s, long now) {
        Turnos t = Agenda.load(c);
        Store.Exit e = Store.next(c, s, now, false);
        LocalDate today = LocalDate.now(), d = e == null ? today : Agenda.local(e.at).toLocalDate();
        boolean known = e != null && t.services.containsKey(e.name);
        RemoteViews v = base(c, strip, known ? CuadranteActivity.tint(t, e.name) : 0, CuadranteActivity.class, 54);
        v.setTextViewText(R.id.q_titulo, e == null || !e.untimed ? "Próxima salida" : "Sin hora puesta");
        v.setTextViewText(R.id.q_grande, e == null || e.untimed ? "–" : Engine.clock(e.at));
        line(v, R.id.q_linea, e == null ? t.days.isEmpty() ? "Sin cuadrante" : "Sin salidas" : !e.name.isEmpty() ? strip || e.name.length() <= 14 ? e.name : Dias.brief(e.name) : e.route.isEmpty() ? "" : "Ruta " + e.route);
        line(v, R.id.q_pie, e == null ? "" : d.equals(today) ? "Hoy" : d.equals(today.plusDays(1)) ? "Mañana" : cap(name(d, today)));
        return v;
    }

    private static String cap(String s) { return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1); }

    private static RemoteViews count(Context c, boolean strip, Engine.Status s, long now) {
        RemoteViews v = base(c, strip, s.empty ? 0 : s.over ? RingView.ALERT : RingView.COLORS[s.act], HoyActivity.class, 55);
        if (s.empty) {
            v.setTextViewText(R.id.q_titulo, "Cuenta atrás");
            v.setTextViewText(R.id.q_grande, "–");
            line(v, R.id.q_linea, "Toca para empezar");
            line(v, R.id.q_pie, "");
            return v;
        }
        // Lo mismo que cuenta la Now Bar: con el descanso hecho, lo que falta para salir.
        Engine.Plan p = Store.plan(c, Store.real(c), s, now, false);
        String leaving = Engine.leaving(s, p, now);
        long at = leaving == null ? s.mainAt : p.exit, from = leaving == null ? s.mainFrom : s.actStart, up = android.os.SystemClock.elapsedRealtime();
        boolean down = at > now && !s.over;
        v.setTextViewText(R.id.q_titulo, leaving != null ? leaving : s.name());
        v.setViewVisibility(R.id.q_grande, View.GONE);
        v.setViewVisibility(R.id.q_crono, View.VISIBLE);
        v.setChronometer(R.id.q_crono, down ? up + at - now : up - (now - s.actStart), null, true);
        v.setChronometerCountDown(R.id.q_crono, down);
        if (!strip) {
            v.setViewVisibility(R.id.q_barra, down && at > from ? View.VISIBLE : View.GONE);
            if (down && at > from) v.setProgressBar(R.id.q_barra, 1000, (int) Math.max(0, Math.min(1000, (now - from) * 1000 / (at - from))), false);
        }
        line(v, R.id.q_linea, leaving != null ? "Sales" + Engine.at(at, now) : down ? Engine.brief(s, now) : s.over ? "Pasado de hora" : "Hecho");
        line(v, R.id.q_pie, "");
        return v;
    }
}
