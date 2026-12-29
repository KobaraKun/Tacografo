package es.tacografo.descansos;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** «Mis turnos» en la pantalla de inicio: hoy, lo siguiente y la semana. */
public class Widget extends AppWidgetProvider {
    private static final int[] DAY = {R.id.d0, R.id.d1, R.id.d2, R.id.d3, R.id.d4, R.id.d5, R.id.d6};
    private static final String[] LETTER = {"L", "M", "X", "J", "V", "S", "D"};
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("EEEE", new Locale("es")), DATE = DateTimeFormatter.ofPattern("EEEE d", new Locale("es")), DOW = DateTimeFormatter.ofPattern("EEE", new Locale("es"));

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { Agenda.refresh(c); }

    static void update(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        ComponentName me = new ComponentName(c, Widget.class);
        if (m == null || m.getAppWidgetIds(me).length == 0) return;
        m.updateAppWidget(me, views(c));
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
        while (s != null && s.free && free.size() < 10) { free.add(name(d, today)); d = d.plusDays(1); s = t.on(d); }
        String what = s == null ? "" : (s.service.isEmpty() ? "Ruta " + s.route + ", previsto" : s.service) + (hour(t, s).isEmpty() ? "" : ", " + hour(t, s));
        // Empieza la noche antes del dia que pone el cuadrante: se dice cuando sale de verdad.
        if (s != null && t.before(s)) {
            LocalDate out = d.minusDays(1);
            int m = t.minute(s);
            return (out.equals(today) ? "Esta noche" : "Vuelves el " + name(out, today) + " por la noche") + ": " + s.service + String.format(Locale.ROOT, ", %02d:%02d", m / 60, m % 60);
        }
        if (freeToday) return s == null ? "" : "Vuelves " + (free.isEmpty() ? "mañana" : "el " + name(d, today)) + ": " + what;
        if (free.isEmpty()) return s == null ? "" : "Mañana: " + what;
        return free.size() == 1 ? "Mañana libras" : free.size() > 3 ? "Libras hasta el " + free.get(free.size() - 1) : "Libras " + join(free);
    }

    static RemoteViews views(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_turnos);
        Turnos t = Agenda.load(c);
        LocalDate today = LocalDate.now(), m = Turnos.monday(today);
        Turnos.Shift s = t.on(today);
        v.setTextViewText(R.id.ruta, s == null || s.route.isEmpty() ? "" : "Ruta " + s.route);
        v.setTextViewText(R.id.hoy, "Hoy, " + NAME.format(today));
        v.setTextViewText(R.id.servicio, t.days.isEmpty() ? "Sin cuadrante" : s == null ? "Sin datos" : s.title());
        v.setTextColor(R.id.servicio, s != null && s.free ? RingView.COLORS[Engine.REST] : 0xFFFFFFFF);
        v.setTextViewText(R.id.hora, s == null ? "" : hour(t, s));
        String next = t.days.isEmpty() ? "Toca para leer la foto" : after(t, today, s != null && s.free);
        v.setTextViewText(R.id.luego, next);
        v.setViewVisibility(R.id.luego, next.isEmpty() ? View.GONE : View.VISIBLE);
        for (int i = 0; i < 7; i++) {
            LocalDate d = m.plusDays(i);
            Turnos.Shift x = t.on(d);
            boolean free = x != null && x.free, now = d.equals(today);
            v.setTextViewText(DAY[i], LETTER[i] + "\n" + d.getDayOfMonth());
            v.setTextColor(DAY[i], free ? 0xFF101418 : x == null ? RingView.DIM : 0xFFFFFFFF);
            v.setInt(DAY[i], "setBackgroundResource", free ? now ? R.drawable.dia_libre_hoy : R.drawable.dia_libre : now ? R.drawable.dia_hoy : R.drawable.dia);
        }
        v.setOnClickPendingIntent(R.id.todo, PendingIntent.getActivity(c, 51, new Intent(c, CuadranteActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return v;
    }
}
