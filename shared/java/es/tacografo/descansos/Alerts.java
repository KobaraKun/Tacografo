package es.tacografo.descansos;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import java.time.ZoneId;
import java.util.List;

/** Programa el siguiente aviso y mantiene la notificacion con la cuenta atras. */
public class Alerts extends BroadcastReceiver {
    static final String FIRE = "es.tacografo.descansos.AVISO", SWITCH = "es.tacografo.descansos.CAMBIAR",
            TICK = "es.tacografo.descansos.REFRESCO", GONE = "es.tacografo.descansos.QUITADA";
    private static final String CH_ALERT = "alarma2", CH_QUIET = "descansos", CH_NOW = "actual";
    private static final AudioAttributes ALARM = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    private static final int ID_NOW = 1, ID_ALERT = 2, ID_UPDATE = 3, ID_TEST = 4;

    /** Simbolos del tacografo, en el orden de Engine. */
    static final int[] ICONS = {R.drawable.ic_conducir, R.drawable.ic_trabajo, R.drawable.ic_disponible,
            R.drawable.ic_descanso, R.drawable.ic_hueco};

    /** Pone el simbolo de la actividad en la barra de estado y, en su color, dentro de la notificacion. */
    private static Notification.Builder icon(Context c, Notification.Builder b, List<Engine.Ev> l, long now) {
        Engine.Status s = Engine.compute(l, now, ZoneId.systemDefault());
        if (s.empty) return b;
        Bitmap m = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888);
        Canvas g = new Canvas(m);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(RingView.COLORS[s.act]);
        g.drawRoundRect(0, 0, 144, 144, 44, 44, p);
        Drawable d = c.getDrawable(ICONS[s.act]).mutate();
        d.setTint(0xFF101418);
        d.setBounds(28, 28, 116, 116);
        d.draw(g);
        return b.setSmallIcon(ICONS[s.act]).setColor(RingView.COLORS[s.act]).setLargeIcon(m);
    }

    @Override public void onReceive(Context c, Intent i) {
        if (FIRE.equals(i.getAction())) {
            Store.prefs(c).edit().remove("quitada").commit(); // con cada aviso vuelve la cuenta atras
            PendingResult wait = goAsync(); // que Android no pare la app hasta que acabe de sonar
            fire(c, ID_ALERT, i.getStringExtra("t"), i.getStringExtra("x"), i.getBooleanExtra("l", true),
                    Store.real(c), System.currentTimeMillis(), wait::finish);
        }
        if (SWITCH.equals(i.getAction())) {
            int type = i.getIntExtra("a", -1);
            if (type >= 0 && type < Engine.UNKNOWN) Store.switchReal(c, type);
        }
        // Si el usuario quita la notificacion, no vuelve hasta que cambie de actividad.
        if (GONE.equals(i.getAction())) Store.prefs(c).edit().putLong("quitada", Store.version(c)).apply();
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) manager(c).cancel(ID_UPDATE);
        Update.plan(c);
        schedule(c); // tambien tras reiniciar, actualizar o cambiar la hora
    }

    /** Aviso del modo prueba: suena y vibra igual que uno real. */
    static void test(Context c, String title, String text, boolean loud) {
        fire(c, ID_TEST, "PRUEBA: " + title, text, loud, Store.load(c), Store.now(c), () -> { });
    }

    static boolean alarmMuted(Context c) { return c.getSystemService(AudioManager.class).getStreamVolume(AudioManager.STREAM_ALARM) == 0; }

    /** Suena por el volumen de alarma, tambien en silencio. En una llamada, solo vibra. */
    private static void ring(Context c, Runnable done) {
        AudioManager am = c.getSystemService(AudioManager.class);
        if (am.getMode() != AudioManager.MODE_NORMAL) { done.run(); return; }
        AudioFocusRequest f = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(ALARM).build();
        MediaPlayer p = null;
        try {
            p = MediaPlayer.create(c.getApplicationContext(), R.raw.aviso, ALARM, am.generateAudioSessionId());
        } catch (RuntimeException ignored) { }
        if (p == null) { done.run(); return; }
        am.requestAudioFocus(f);
        p.setOnCompletionListener(x -> { x.release(); am.abandonAudioFocusRequest(f); done.run(); });
        p.setOnErrorListener((x, a, b) -> { x.release(); am.abandonAudioFocusRequest(f); done.run(); return true; });
        p.start();
    }

    private static void fire(Context c, int id, String title, String text, boolean loud, List<Engine.Ev> l, long now,
                             Runnable done) {
        NotificationManager m = manager(c);
        m.cancel(id);
        m.notify(id, icon(c, base(c, loud ? CH_ALERT : CH_QUIET).setContentTitle(title).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setCategory(loud ? Notification.CATEGORY_ALARM : Notification.CATEGORY_STATUS).setAutoCancel(true), l, now).build());
        if (!loud || !enabled(c)) { done.run(); return; }
        ring(c, done);
        c.getSystemService(Vibrator.class).vibrate(VibrationEffect.createWaveform(
                new long[]{0, 600, 250, 600, 250, 900, 400, 900}, -1), ALARM);
    }

    /** Si Android deja que los avisos suenen: ni la app ni el canal estan apagados. */
    static boolean enabled(Context c) {
        NotificationManager m = manager(c);
        return m.areNotificationsEnabled() && m.getNotificationChannel(CH_ALERT).getImportance() >= NotificationManager.IMPORTANCE_DEFAULT;
    }

    static void update(Context c, String title, String text, Intent open) {
        Notification.Builder b = base(c, CH_NOW).setContentTitle(title).setContentText(text).setAutoCancel(true);
        if (open != null) b.setContentIntent(PendingIntent.getActivity(c, 3, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        manager(c).notify(ID_UPDATE, b.build());
    }

    static void schedule(Context c) {
        long now = System.currentTimeMillis();
        Engine.Status s = Engine.compute(Store.real(c), now, ZoneId.systemDefault(), Store.settled(c, false));
        showNow(c, s);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        Intent i = new Intent(c, Alerts.class).setAction(FIRE);
        Engine.Mark m = s.empty ? null : Engine.nextAlert(s, now);
        if (m == null) { am.cancel(PendingIntent.getBroadcast(c, 0, i, flags)); return; }
        i.putExtra("t", m.title).putExtra("x", m.text)
                .putExtra("l", m.loud && !(s.act == Engine.REST && Store.quiet(c, s.actStart, false)));
        PendingIntent p = PendingIntent.getBroadcast(c, 0, i, flags);
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, m.at, p);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, m.at, p);
    }

    private static PendingIntent self(Context c, String action, int code, int type) {
        return PendingIntent.getBroadcast(c, code, new Intent(c, Alerts.class).setAction(action).putExtra("a", type),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void showNow(Context c, Engine.Status s) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent tick = self(c, TICK, 20, -1);
        if (s.empty || Store.prefs(c).getLong("quitada", -1) == Store.version(c)) {
            am.cancel(tick);
            manager(c).cancel(ID_NOW);
            return;
        }
        // Mueve la barra cada 5 min, sin despertar el movil si esta dormido.
        am.set(AlarmManager.RTC, System.currentTimeMillis() + 5 * Engine.MIN, tick);
        Notification.Builder b = base(c, CH_NOW)
                .setContentTitle(s.pauseDone ? "Descanso · pausa hecha" : Engine.NAMES[s.act])
                .setContentText(s.mainLabel.replace("Empezar descanso", "Descanso")
                        + (s.complete ? " desde las " : s.over ? " · era a las " : s.goal || s.mainLabel.startsWith("Límite") ? " a las " : " antes de las ")
                        + Engine.clock(s.mainAt))
                .setOngoing(true).setOnlyAlertOnce(true).setDeleteIntent(self(c, GONE, 21, -1));
        long total = s.mainAt - s.mainFrom, done = System.currentTimeMillis() - s.mainFrom;
        b.setProgress(1000, total <= 0 ? 1000 : (int) Math.max(0, Math.min(1000, done * 1000 / total)), false);
        for (int type : new int[]{Engine.DRIVE, Engine.REST, Engine.WORK, Engine.AVAIL})
            if (type != s.act) b.addAction(new Notification.Action.Builder(Icon.createWithResource(c, ICONS[type]),
                    Engine.NAMES[type], self(c, SWITCH, 10 + type, type)).build());
        if (s.mainAt > System.currentTimeMillis())
            b.setWhen(s.mainAt).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true);
        manager(c).notify(ID_NOW, icon(c, b, Store.real(c), System.currentTimeMillis()).build());
    }

    private static NotificationManager manager(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.deleteNotificationChannel("avisos"); // los de versiones anteriores
        nm.deleteNotificationChannel("alarma");
        NotificationChannel a = new NotificationChannel(CH_ALERT, "Alarma de pausas y límites", NotificationManager.IMPORTANCE_HIGH);
        a.setSound(null, null); // lo pone ring(): Samsung calla el del canal con el movil en silencio
        a.enableVibration(false);
        nm.createNotificationChannel(a);
        nm.createNotificationChannel(new NotificationChannel(CH_QUIET, "Descansos largos, sin sonido",
                NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel(CH_NOW, "Cuenta atrás actual",
                NotificationManager.IMPORTANCE_LOW));
        return nm;
    }

    private static Notification.Builder base(Context c, String channel) {
        // Local: cada dispositivo avisa por su cuenta, asi no llegan dobles al reloj.
        return new Notification.Builder(c, channel).setSmallIcon(R.drawable.ic_reloj).setLocalOnly(true)
                .setGroup(channel) // que Android no junte el aviso con la cuenta atras
                .setContentIntent(PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE));
    }
}
