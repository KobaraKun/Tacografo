package es.tacografo.descansos;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.text.Html;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Al acabar, lo que ha sido la jornada: un aviso sin sonido con una hora de descanso y, al tocarlo, el dia entero. */
public class Resumen extends BroadcastReceiver {
    private static final int ID = 14;
    private static final long WAIT = Engine.H;

    @Override public void onReceive(Context c, Intent i) { check(c); }

    /** Con cada cambio de actividad; si aun no lleva la hora, se despierta entonces. */
    static void check(Context c) {
        SharedPreferences p = Store.prefs(c);
        PendingIntent wake = PendingIntent.getBroadcast(c, 57, new Intent(c, Resumen.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        long now = System.currentTimeMillis();
        List<Engine.Ev> l = Store.real(c);
        Engine.Status s = Store.status(c, l, now, false);
        if (s.empty || s.act != Engine.REST || p.getBoolean("familia", false) || ("," + p.getString("estiloOculto", "") + ",").contains(",jornada,")) {
            am.cancel(wake);
            Alerts.manager(c).cancel(ID);
            return;
        }
        if (s.elapsed < WAIT) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, s.actStart + WAIT + 1000, wake); return; }
        if (s.elapsed > 9 * Engine.H || p.getLong("resumenVisto", 0) == s.actStart) return;
        Dia d = Dia.of(l, s, now, s.actStart);
        if (d == null || d.drive + d.work < Engine.H) return;
        p.edit().putLong("resumenVisto", s.actStart).commit();
        String x = (d.drive > 0 ? "Conducción " + Engine.hm(d.drive, false) + " · " : "") + "Trabajo " + Engine.hm(d.work, false) + (d.rest > 0 ? " · Pausas " + Engine.hm(d.rest, false) : "");
        Notification.Builder b = Alerts.base(c, Alerts.CH_NOW).setContentTitle("Jornada de hoy: " + hours(d.to - d.from)).setContentText(x)
                .setStyle(new Notification.BigTextStyle().bigText(x + "\n" + Html.fromHtml(next(c, s, now), 0)))
                .setContentIntent(PendingIntent.getActivity(c, 58, new Intent(c, HoyActivity.class).putExtra("jornada", s.actStart).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true).setTimeoutAfter(10 * Engine.H);
        Alerts.manager(c).notify(ID, b.build());
    }

    private static String hours(long ms) { long m = ms / Engine.MIN; return m / 60 + " h" + (m % 60 > 0 ? " " + m % 60 : ""); }

    /** Desde cuando puede salir y que le toca. */
    private static String next(Context c, Engine.Status s, long now) {
        long nine = s.actStart + 9 * Engine.H, eleven = s.actStart + 11 * Engine.H;
        String r = s.weeklyBy >= 0 && eleven > s.weeklyBy ? "Este descanso ya tiene que ser el semanal."
                : s.split ? "Puedes salir <b>desde las " + Engine.clock(nine) + "</b>, con 9 h."
                : s.reducedUsed < 3 ? "Puedes salir <b>desde las " + Engine.clock(nine) + "</b> con 9 h o <b>desde las " + Engine.clock(eleven) + "</b> con 11 h."
                : "Puedes salir <b>desde las " + Engine.clock(eleven) + "</b>, con 11 h.";
        LocalDate today = Agenda.local(now).toLocalDate();
        Turnos.Shift x = Agenda.load(c).on(today.plusDays(1));
        Store.Exit e = Store.next(c, s, now, false);
        if (x != null && x.free) r += "<br>Mañana libras" + (x.mark() > 0 ? ": " + x.service.toLowerCase() : "") + ".";
        if (e != null && !e.untimed && e.at > now) {
            LocalDate d = Agenda.local(e.at).toLocalDate();
            r += (x != null && x.free ? " " : "<br>") + "Sales " + (d.equals(today) ? "hoy" : d.equals(today.plusDays(1)) ? "mañana" : "el " + java.time.format.DateTimeFormatter.ofPattern("EEEE d", CuadranteActivity.ES).format(d)) + " a las " + Engine.clock(e.at) + ".";
        }
        return r;
    }

    /** Las cuentas de una jornada, sin el descanso con el que acaba. */
    static final class Dia {
        long from, to, drive, work, rest;
        final List<long[]> parts = new ArrayList<>();

        /** rest: cuando empezo el descanso que la cierra. */
        static Dia of(List<Engine.Ev> l, Engine.Status s, long now, long rest) {
            for (Engine.Block b : Engine.blocks(l, s, now)) {
                if (b.gap != null || b.from >= rest || b.to < rest) continue;
                Dia d = new Dia();
                d.from = b.from; d.to = rest;
                for (int i = 0; i < b.evs.size(); i++) {
                    long a = b.evs.get(i).start, z = Math.min(rest, b.end(i));
                    int t = b.evs.get(i).type;
                    if (z <= a) continue;
                    d.parts.add(new long[]{a, z, t});
                    if (t == Engine.DRIVE) d.drive += z - a; else if (t == Engine.REST) d.rest += z - a; else d.work += z - a;
                }
                return d;
            }
            return null;
        }
    }

    /** El dia en una barra de colores. */
    private static final class Barra extends View {
        private final Dia d;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Barra(Context c, Dia d) { super(c); this.d = d; }
        @Override protected void onDraw(Canvas g) {
            float w = getWidth(), h = getHeight(), all = Math.max(1, d.to - d.from);
            Path clip = new Path();
            clip.addRoundRect(new RectF(0, 0, w, h), h / 2, h / 2, Path.Direction.CW);
            g.clipPath(clip);
            for (long[] x : d.parts) { p.setColor(RingView.COLORS[(int) x[2]]); g.drawRect((x[0] - d.from) / all * w, 0, (x[1] - d.from) / all * w, h, p); }
        }
    }

    private static TextView text(Context c, CharSequence s, float size, int color, boolean bold) {
        TextView v = new TextView(c);
        v.setText(s); v.setTextSize(Estilo.s(size)); v.setTextColor(Estilo.c(color));
        if (bold) Estilo.bold(v);
        return v;
    }

    static void show(Activity a, long rest) {
        Alerts.manager(a).cancel(ID);
        long now = System.currentTimeMillis();
        List<Engine.Ev> l = Store.real(a);
        Engine.Status s = Store.status(a, l, now, false);
        Dia d = Dia.of(l, s, now, rest);
        if (d == null) return;
        float dp = a.getResources().getDisplayMetrics().density;
        Turnos t = Agenda.load(a);
        LocalDate day = t.day(Agenda.local(d.from));
        Dias dias = Agenda.dias(a, t);
        Turnos.Shift x = t.on(day);
        List<String> sub = new ArrayList<>(dias.marks(day));
        if (x != null && !x.free && !x.service.isEmpty()) sub.add(0, x.service);
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Math.round(12 * dp));
        c.addView(new Barra(a, d), p);
        LinearLayout r = new LinearLayout(a);
        r.addView(text(a, Engine.clock(d.from), 14, RingView.DIM, false), new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(text(a, Engine.clock(d.to), 14, RingView.DIM, false));
        r.setPadding(0, Math.round(4 * dp), 0, Math.round(6 * dp));
        c.addView(r);
        if (d.drive > 0) c.addView(row(a, Engine.DRIVE, "Conducción", Engine.hm(d.drive, false), 0xFFFFFFFF));
        c.addView(row(a, Engine.WORK, "Otros trabajos", Engine.hm(d.work, false), 0xFFFFFFFF));
        if (d.rest > 0) c.addView(row(a, Engine.REST, "Pausas", Engine.hm(d.rest, false), 0xFFFFFFFF));
        int extra = dias.days.containsKey(day) ? dias.days.get(day).extra : 0;
        View e = row(a, -1, "Horas extra", (extra > 0 ? CuadranteActivity.extra(extra) : "Apuntar") + "  ›", Estilo.LINK);
        c.addView(e);
        if (s.act == Engine.REST && s.actStart == rest && s.elapsed < 24 * Engine.H) {
            TextView v = text(a, Html.fromHtml(next(a, s, now), 0), 16, 0xFFE4F6EC, false);
            v.setLineSpacing(0, 1.15f);
            int q = Math.round(13 * dp);
            v.setPadding(q, q, q, q);
            GradientDrawable g = new GradientDrawable();
            g.setColor(0xFF143524); g.setCornerRadius(Estilo.r(14) * dp);
            v.setBackground(g);
            LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
            vp.topMargin = Math.round(12 * dp);
            c.addView(v, vp);
        }
        boolean same = day.equals(t.day(Agenda.local(now))) || Instant.ofEpochMilli(rest).atZone(ZoneId.systemDefault()).toLocalDate().equals(LocalDate.now());
        android.app.AlertDialog w = new Ventana(a).setTitle((same ? "Jornada de hoy" : "Jornada del " + CuadranteActivity.LONG.format(day)) + ": " + hours(d.to - d.from) + (sub.isEmpty() ? "" : "\n" + String.join(" · ", sub)))
                .setView(c).setPositiveButton("Vale", null).show();
        e.setOnClickListener(v -> { w.dismiss(); a.startActivity(new Intent(a, CuadranteActivity.class).putExtra("dia", day.toString()).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)); });
    }

    private static View row(Activity a, int type, String name, String value, int color) {
        float dp = a.getResources().getDisplayMetrics().density;
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(Math.round(46 * dp));
        if (type >= 0) {
            View o = new View(a);
            GradientDrawable g = new GradientDrawable();
            g.setColor(RingView.COLORS[type]); g.setCornerRadius(4 * dp);
            o.setBackground(g);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Math.round(12 * dp), Math.round(12 * dp));
            p.setMarginEnd(Math.round(12 * dp));
            r.addView(o, p);
        }
        r.addView(text(a, name, 17, 0xFFDDE2E7, false), new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(text(a, value, 17, color, true));
        return r;
    }
}
