package es.tacografo.descansos;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.usage.UsageStatsManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Revisa lo que depende de cada movil para que los avisos lleguen, y lleva al ajuste que falle. */
public class CheckActivity extends Activity {
    private static final int GOOD = 0, WARN = 1, BAD = 2;
    private static final int[] COLORS = {RingView.COLORS[Engine.REST], RingView.COLORS[Engine.WORK], RingView.ALERT};
    private static final String[] SIGNS = {"✓", "!", "✗"};
    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout list;
    private int worst;
    private String shown = "";
    private final Runnable tick = new Runnable() {
        @Override public void run() { show(); h.postDelayed(this, 1000); }
    };

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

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

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Estilo.load(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(20), dp(16), dp(32));
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(Estilo.c(0xFF0F1317));
        s.addView(list);
        setContentView(s);
    }

    @Override protected void onResume() { super.onResume(); shown = ""; h.post(tick); }
    @Override protected void onPause() { h.removeCallbacks(tick); super.onPause(); }

    private void row(int state, String title, String detail, Intent fix) {
        worst = Math.max(worst, state);
        LinearLayout l = new LinearLayout(this);
        l.setPadding(dp(14), dp(12), dp(14), dp(12));
        l.setBackground(box(0xFF171C22));
        TextView sign = text(SIGNS[state], 20, COLORS[state], true);
        l.addView(sign, new LinearLayout.LayoutParams(dp(30), -2));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.addView(text(title, 16, 0xFFFFFFFF, true));
        t.addView(text(detail + (fix != null && state != GOOD ? "  Toca para arreglarlo ›" : ""), 14, RingView.DIM, false));
        l.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        if (fix != null && state != GOOD) l.setOnClickListener(v -> {
            try { startActivity(fix); } catch (RuntimeException e) {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
            }
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, dp(8), 0, 0);
        list.addView(l, p);
    }

    /** Lo que cambia la pantalla; si no cambia nada, no se redibuja. */
    private String state() {
        SharedPreferences c = Alerts.check(this);
        long start = c.getLong("inicio", 0), left = Alerts.CHECK_SECONDS - (System.currentTimeMillis() - start) / 1000;
        NotificationManager nm = getSystemService(NotificationManager.class);
        return Alerts.enabled(this) + "/" + getSystemService(AudioManager.class).getStreamVolume(AudioManager.STREAM_ALARM) + "/"
                + nm.getCurrentInterruptionFilter() + "/" + c.getAll() + "/"
                + (start > 0 && !c.contains("retraso") ? Math.max(-16, left) : 0);
    }

    private void show() {
        String now = state();
        if (now.equals(shown)) return;
        shown = now;
        list.removeAllViews();
        worst = GOOD;
        TextView head = text("", 24, 0xFFFFFFFF, true);
        list.addView(head);
        Uri me = Uri.parse("package:" + getPackageName());
        Intent app = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, me);

        boolean on = Alerts.enabled(this);
        row(on ? GOOD : BAD, "Notificaciones", on ? "Activadas." : "Apagadas: no te enterarás de nada.",
                new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));

        AudioManager am = getSystemService(AudioManager.class);
        int v = am.getStreamVolume(AudioManager.STREAM_ALARM), max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM);
        row(v == 0 ? BAD : v * 3 < max ? WARN : GOOD, "Volumen de alarma", v == 0 ? "A cero: solo vibrará." : "Al " + 100 * v / max + " %."
                + (v * 3 < max ? " Está bajo." : ""), new Intent(Settings.ACTION_SOUND_SETTINGS));

        boolean exact = Build.VERSION.SDK_INT < 31 || getSystemService(AlarmManager.class).canScheduleExactAlarms();
        row(exact ? GOOD : BAD, "Alarmas a su hora", exact ? "Permitidas." : "Sin permiso: pueden llegar tarde.",
                Build.VERSION.SDK_INT < 31 ? null : new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, me));

        NotificationManager nm = getSystemService(NotificationManager.class);
        boolean full = Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent();
        row(full ? GOOD : WARN, "Alarma a pantalla completa", full ? "Permitida." : "Sin permiso: con el móvil bloqueado solo verás la notificación.",
                Build.VERSION.SDK_INT < 34 ? null : new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, me));

        int dnd = nm.getCurrentInterruptionFilter();
        row(dnd == NotificationManager.INTERRUPTION_FILTER_NONE ? BAD : GOOD, "No molestar",
                dnd == NotificationManager.INTERRUPTION_FILTER_NONE ? "Está en silencio total: calla también las alarmas."
                        : dnd == NotificationManager.INTERRUPTION_FILTER_ALL ? "Apagado." : "Activado, pero deja sonar las alarmas.",
                new Intent("android.settings.ZEN_MODE_SETTINGS"));

        boolean limited = Build.VERSION.SDK_INT >= 28 && getSystemService(ActivityManager.class).isBackgroundRestricted();
        boolean asleep = Build.VERSION.SDK_INT >= 30 && getSystemService(UsageStatsManager.class).getAppStandbyBucket()
                >= UsageStatsManager.STANDBY_BUCKET_RESTRICTED;
        boolean free = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
        row(limited || asleep ? BAD : free ? GOOD : WARN, "Batería", limited || asleep ? "El móvil tiene la app restringida y puede dormirla."
                : free ? "Sin restricciones." : "Optimizada. Suele funcionar; mejor \"Sin restricciones\".", app);

        result();
        head.setText(worst == GOOD ? "Todo correcto" : worst == WARN ? "Funciona, con algo mejorable" : "Hay algo que arreglar");
        head.setTextColor(COLORS[worst]);
    }

    /** Prueba de verdad: alarma con el movil bloqueado. */
    private void result() {
        SharedPreferences c = Alerts.check(this);
        long start = c.getLong("inicio", 0), left = Alerts.CHECK_SECONDS - (System.currentTimeMillis() - start) / 1000;
        TextView go = text("", 17, 0xFF101418, true);
        go.setGravity(android.view.Gravity.CENTER);
        go.setBackground(box(RingView.COLORS[Engine.AVAIL]));
        go.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, dp(20), 0, 0);
        if (start > 0 && c.contains("retraso")) {
            int late = c.getInt("retraso", 0) / 1000;
            row(late <= 5 ? GOOD : late <= 60 ? WARN : BAD, "Llegó a su hora", late <= 1 ? "Puntual." : "Con " + late + " s de retraso.", null);
            row(c.getInt("sono", 0) == 1 ? GOOD : BAD, "Sonido", c.getInt("sono", 0) == 1 ? "La app lo ha puesto a sonar." : "No ha podido sonar.", null);
            row(c.getInt("pantalla", 0) == 1 ? GOOD : WARN, "Pantalla completa", c.getInt("pantalla", 0) == 1 ? "Ha salido."
                    : "No ha salido. Es normal si el móvil estaba desbloqueado.", null);
        } else if (start > 0 && left < -15) row(BAD, "Prueba con el móvil bloqueado", "La alarma no ha llegado. Mira los puntos de arriba.", null);
        if (start > 0 && !c.contains("retraso") && left >= -15) {
            go.setText(left > 0 ? "Bloquea el móvil ya: sonará en " + left + " s" : "Tiene que sonar ahora…");
        } else {
            go.setText(start > 0 ? "Repetir la prueba bloqueado" : "Probar con el móvil bloqueado");
            go.setOnClickListener(v -> { Alerts.startCheck(this); show(); });
        }
        list.addView(go, p);
    }
}
