package es.tacografo.descansos;

import android.app.Notification;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.List;

/** La cuenta atras en la Now Bar de Samsung y en la barra de arriba: las «Live Updates» de Android 16.
 *  Se llega por reflexion porque la app se compila con Android 15; si algo no esta, se queda la notificacion de siempre. */
final class Live {
    private static final int[] ZONE = {RingView.COLORS[Engine.WORK], RingView.ALERT, RingView.COLORS[Engine.REST]};
    private static final String STYLE = "android.app.Notification$ProgressStyle";

    /** Lo que Android exige: fija, con titulo, sin vista propia ni fondo de color. true si ha quedado lista. */
    static boolean dress(Context c, Notification.Builder b, Engine.Status s, long now) {
        if (Build.VERSION.SDK_INT < 36 || Ring.watch(c)) return false;
        try {
            Class<?> style = Class.forName(STYLE), segment = Class.forName(STYLE + "$Segment");
            Object p = style.getConstructor().newInstance();
            List<Object> l = new ArrayList<>();
            for (int[] x : parts(Scale.of(s, now), RingView.COLORS[s.act]))
                l.add(segment.getMethod("setColor", int.class).invoke(segment.getConstructor(int.class).newInstance(x[0]), x[1]));
            Scale q = Scale.of(s, now);
            style.getMethod("setProgressSegments", List.class).invoke(p, l);
            style.getMethod("setStyledByProgress", boolean.class).invoke(p, true);
            style.getMethod("setProgress", int.class).invoke(p, (int) Math.max(0, Math.min(q.max, q.value) / Engine.MIN));
            style.getMethod("setProgressTrackerIcon", Icon.class).invoke(p, Icon.createWithBitmap(dot(c, s.act)));
            b.setStyle((Notification.Style) p);
        } catch (ReflectiveOperationException | RuntimeException e) { android.util.Log.w("Descansos", "Now Bar", e); return false; }
        Bundle x = new Bundle();
        x.putBoolean("android.requestPromotedOngoing", true);
        // Con esta marca, One UI 8.5 y posteriores la dejan pasar aunque la app no este en la lista de Samsung, pero la firman
        // como «Gemini Intelligence». Si el movil deja pasar a todas, no hace falta y sale con el nombre de la app.
        if (!own(c)) x.putBoolean("android.ongoingActivityNoti.automation", true);
        b.addExtras(x);
        return true;
    }

    /** Si esta encendida la opcion de desarrollador de Samsung de notificaciones en directo para todas las apps.
     *  Si Android no deja leerla, vale con que las opciones de desarrollador esten encendidas. */
    static boolean own(Context c) {
        android.content.ContentResolver r = c.getContentResolver();
        try { return android.provider.Settings.Secure.getInt(r, "enable_notification_nowbar_test", 0) == 1; }
        catch (RuntimeException e) { return android.provider.Settings.Global.getInt(r, android.provider.Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1; }
    }

    /** La escala del velocimetro en tramos seguidos: {minutos, color}. */
    static List<int[]> parts(Scale q, int color) {
        List<int[]> r = new ArrayList<>();
        long at = 0;
        for (long[] z : q.zones) {
            add(r, z[0] - at, color);
            add(r, z[1] - z[0], ZONE[(int) z[2]]);
            at = z[1];
        }
        add(r, q.max - at, color);
        return r;
    }

    private static void add(List<int[]> r, long ms, int color) { if (ms >= Engine.MIN) r.add(new int[]{(int) (ms / Engine.MIN), color}); }

    /** El simbolo que va por la barra. */
    private static Bitmap dot(Context c, int act) {
        Bitmap m = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Canvas g = new Canvas(m);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        g.drawCircle(48, 48, 48, p);
        Drawable d = c.getDrawable(Alerts.ICONS[act]).mutate();
        d.setTint(0xFF101418);
        d.setBounds(18, 18, 78, 78);
        d.draw(g);
        return m;
    }

    private Live() { }
}
