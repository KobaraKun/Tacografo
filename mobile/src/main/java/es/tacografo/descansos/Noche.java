package es.tacografo.descansos;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.View;
import java.time.LocalTime;
import java.time.ZoneId;

/** El modo noche: la app entera en rojo tenue sobre negro, para que no deslumbre en la cabina. La alarma no se toca. */
public class Noche extends Application implements Application.ActivityLifecycleCallbacks {
    static final int NEVER = 0, WORKING = 1, ALWAYS = 2;
    private static final Paint RED = new Paint();
    static {
        // Cada color, segun lo que brilla, en un rojo: el blanco queda en C9503C y los fondos casi negros.
        float r = .82f, g = .335f, b = .255f, x = .4f, y = .45f, z = .15f;
        RED.setColorFilter(new ColorMatrixColorFilter(new ColorMatrix(new float[]{
                r * x, r * y, r * z, 0, -8, g * x, g * y, g * z, 0, -6, b * x, b * y, b * z, 0, -5, 0, 0, 0, 1, 0})));
    }

    static int mode(Context c) { int n = Store.prefs(c).getInt("estiloNoche", WORKING); return n < 0 || n > 2 ? WORKING : n; }
    static int from(Context c) { return Store.prefs(c).getInt("estiloNocheDe", 22 * 60); }
    static int to(Context c) { return Store.prefs(c).getInt("estiloNocheA", 7 * 60); }

    /** from y to pueden cruzar la medianoche. */
    static boolean inside(int now, int from, int to) { return from <= to ? now >= from && now < to : now >= from || now < to; }

    /** De noche, solo con la jornada empezada: en casa la app se ve como siempre. Pasado de un limite tampoco, que se tiene que ver. */
    static boolean now(Context c) {
        int m = mode(c);
        if (m == NEVER || Store.prefs(c).getBoolean("familia", false)) return false;
        long now = Store.now(c);
        Engine.Status s = Engine.compute(Store.load(c), now, ZoneId.systemDefault());
        if (!s.empty && s.over) return false;
        if (m == ALWAYS) return true;
        LocalTime t = java.time.Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalTime();
        return inside(t.getHour() * 60 + t.getMinute(), from(c), to(c)) && Coche.open(s);
    }

    private static void paint(View v, boolean on) {
        if (on == (v.getLayerType() == View.LAYER_TYPE_HARDWARE)) return;
        if (on) v.setLayerType(View.LAYER_TYPE_HARDWARE, RED); else v.setLayerType(View.LAYER_TYPE_NONE, null);
    }

    static void paint(Activity a) { paint(a.getWindow().getDecorView(), now(a)); }
    static void paint(Context c, Dialog d) { if (d.getWindow() != null) paint(d.getWindow().getDecorView(), now(c)); }

    @Override public void onCreate() { super.onCreate(); registerActivityLifecycleCallbacks(this); }
    @Override public void onActivityResumed(Activity a) { if (!(a instanceof RingActivity)) paint(a); }
    @Override public void onActivityCreated(Activity a, Bundle b) { }
    @Override public void onActivityStarted(Activity a) { }
    @Override public void onActivityPaused(Activity a) { }
    @Override public void onActivityStopped(Activity a) { }
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
    @Override public void onActivityDestroyed(Activity a) { }
}
