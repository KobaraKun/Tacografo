package es.tacografo.descansos;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.PathInterpolator;

/**
 * El paso de una pestana a otra. Hoy, Semana y Mas estan en la misma pantalla y se mueven las dos; Turnos es otra,
 * asi que la que se va deja una foto suya y la que llega la retira mientras entra. La barra de abajo no se mueve.
 */
final class Paso {
    private static final int SOFT = 0, SLIDE = 1, NONE = 3;
    private static final int[] TIME = {260, 300, 220};
    static final int LONG = 260;
    static final TimeInterpolator EASE = new PathInterpolator(.22f, .6f, .25f, 1);
    /** La foto de la que se va, de que pestana era y a que altura estaba. */
    private static Bitmap photo;
    private static int from, top;
    private static long when;
    private static Paso now;

    private final View in, out;
    private final BitmapDrawable old;
    private final ViewGroup box;
    private final int mode, side, y;
    private final ViewTreeObserver.OnPreDrawListener ready = this::start;
    private ValueAnimator a;

    /** Sin animaciones si se quitan en Personalizar o en los ajustes del movil. */
    private static int mode(Context c) {
        int n = Estilo.prefs(c).getInt("estiloPaso", SOFT);
        return !ValueAnimator.areAnimatorsEnabled() || n < 0 || n >= NONE ? NONE : n;
    }

    static boolean moves(Context c) { return mode(c) != NONE; }

    /** Antes de abrir otra pantalla. Recien abierta la app todavia no hay nada que mover. */
    static void leave(View v, int tab) {
        finish();
        photo = null;
        if (v == null || mode(v.getContext()) == NONE || v.getWidth() == 0 || v.getHeight() == 0 || !v.isShown()) return;
        try {
            Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas g = new Canvas(b);
            g.drawColor(Estilo.c(0xFF0F1317));
            g.translate(-v.getScrollX(), -v.getScrollY());
            v.draw(g);
            int[] at = new int[2];
            v.getLocationInWindow(at);
            photo = b; from = tab; top = at[1]; when = SystemClock.uptimeMillis();
            new Handler(Looper.getMainLooper()).postDelayed(() -> { if (photo == b) photo = null; }, 3000);
        } catch (RuntimeException | OutOfMemoryError e) { photo = null; }
    }

    static boolean left() { return photo != null; }

    /** La pantalla que se abre: entra retirando la foto de la otra. Falso si no viene de otra pestana. */
    static boolean enter(View v, int tab) {
        Bitmap b = photo;
        photo = null;
        if (b == null || v == null || SystemClock.uptimeMillis() - when > 3000) return false;
        int m = mode(v.getContext());
        if (m == NONE) return false;
        finish();
        now = new Paso(v, null, new BitmapDrawable(v.getResources(), b), m, tab > from ? 1 : -1);
        return true;
    }

    /** Dos pestanas de la misma pantalla. */
    static void cross(View out, View in, boolean right) {
        finish();
        int m = mode(in.getContext());
        if (m == NONE || out == null || out.getWidth() == 0 || !in.isShown()) return;
        out.setVisibility(View.VISIBLE);
        now = new Paso(in, out, null, m, right ? 1 : -1);
    }

    /** Lo que este a medias se deja ya en su sitio. */
    static void finish() { if (now != null) now.end(); }

    private Paso(View in, View out, BitmapDrawable old, int mode, int side) {
        this.in = in; this.out = out; this.old = old; this.mode = mode; this.side = side; y = top;
        box = (ViewGroup) in.getParent();
        // Empieza con la pantalla ya colocada: si tarda en montarse, no se come el principio.
        in.getViewTreeObserver().addOnPreDrawListener(ready);
        in.invalidate();
    }

    private boolean start() {
        in.getViewTreeObserver().removeOnPreDrawListener(ready);
        if (now != this || a != null) return true;
        in.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        if (out != null) out.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        if (old != null) box.getOverlay().add(old);
        at(0);
        a = ValueAnimator.ofFloat(0, 1).setDuration(TIME[mode]);
        a.setInterpolator(EASE);
        a.addUpdateListener(x -> at((float) x.getAnimatedValue()));
        a.addListener(new AnimatorListenerAdapter() { @Override public void onAnimationEnd(Animator x) { end(); } });
        a.start();
        return true;
    }

    private static float part(float f, float a, float b) { return Math.max(0, Math.min(1, (f - a) / (b - a))); }

    private void at(float f) {
        float d = in.getResources().getDisplayMetrics().density, w = box.getWidth(), go, come, off = 1, on = 1;
        if (mode == SLIDE) { go = -w * f; come = w * (1 - f); }
        else {
            off = 1 - part(f, 0, .45f);
            on = part(f, mode == SOFT ? .25f : .35f, 1);
            go = mode == SOFT ? -28 * d * f : 0;
            come = mode == SOFT ? 34 * d * (1 - f) : 0;
        }
        in.setAlpha(on);
        in.setTranslationX(side * come);
        if (out != null) { out.setAlpha(off); out.setTranslationX(side * go); }
        if (old != null) {
            int[] p = new int[2];
            box.getLocationInWindow(p);
            int x = Math.round(side * go), t = y - p[1];
            old.setAlpha(Math.round(255 * off));
            old.setBounds(x, t, x + old.getBitmap().getWidth(), t + old.getBitmap().getHeight());
        }
    }

    private void end() {
        if (now == this) now = null;
        if (in.getViewTreeObserver().isAlive()) in.getViewTreeObserver().removeOnPreDrawListener(ready);
        if (a != null) { a.removeAllListeners(); a.removeAllUpdateListeners(); a.cancel(); }
        still(in);
        if (out != null) { still(out); out.setVisibility(View.GONE); }
        if (old != null) box.getOverlay().remove(old);
    }

    private static void still(View v) { v.setAlpha(1); v.setTranslationX(0); v.setLayerType(View.LAYER_TYPE_NONE, null); }

    /**
     * Cierra una pantalla al ir a otra pestana, sin el deslizamiento del movil: se lleva la barra de abajo con lo demas.
     * Desde Android 14 hay que decirlo antes de cerrar; en los de antes, despues.
     */
    @SuppressWarnings("deprecation") static void close(Activity a, Runnable how) {
        if (Store.prefs(a).getBoolean("viejo", false)) { how.run(); return; }
        if (Build.VERSION.SDK_INT >= 34) {
            a.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0);
            a.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0);
        }
        how.run();
        a.overridePendingTransition(0, 0);
    }
}
