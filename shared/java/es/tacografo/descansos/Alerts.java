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
import android.media.AudioManager;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import java.time.ZoneId;
import java.util.List;

/** Programa el siguiente aviso y mantiene la notificacion con la cuenta atras. */
public class Alerts extends BroadcastReceiver {
    static final String FIRE = "es.tacografo.descansos.AVISO", SWITCH = "es.tacografo.descansos.CAMBIAR",
            TICK = "es.tacografo.descansos.REFRESCO", GONE = "es.tacografo.descansos.QUITADA",
            HUSH = "es.tacografo.descansos.PARAR", SNOOZE = "es.tacografo.descansos.POSPONER", REPEAT = "es.tacografo.descansos.REPETIR", CHECK = "es.tacografo.descansos.REVISAR";
    static final String CH_ALERT = "alarma2", CH_QUIET = "descansos", CH_NOW = "actual2";
    private static final int ID_NOW = 1, ID_ALERT = 2, ID_UPDATE = 3, ID_TEST = 4;
    static final int ID_RING = 5, ID_WAIT = 6;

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
        p.setShader(new android.graphics.LinearGradient(0, 0, 144, 144, RingView.LIGHT[s.act], RingView.DEEP[s.act], android.graphics.Shader.TileMode.CLAMP));
        g.drawCircle(72, 72, 72, p);
        Drawable d = c.getDrawable(ICONS[s.act]).mutate();
        d.setTint(0xFF101418);
        d.setBounds(28, 28, 116, 116);
        d.draw(g);
        return b.setSmallIcon(ICONS[s.act]).setColor(RingView.COLORS[s.act]).setLargeIcon(m);
    }

    @Override public void onReceive(Context c, Intent i) {
        if (FIRE.equals(i.getAction())) {
            Store.prefs(c).edit().remove("quitada").commit(); // con cada aviso vuelve la cuenta atras
            fire(c, ID_ALERT, i.getStringExtra("t"), i.getStringExtra("x"), i.getBooleanExtra("l", true),
                    Store.real(c), System.currentTimeMillis());
            if (i.getBooleanExtra("b", false) && !i.getBooleanExtra("l", true)) buzz(c);
        }
        if (CHECK.equals(i.getAction())) {
            note(c, "retraso", (int) Math.min(100_000, System.currentTimeMillis() - i.getLongExtra("at", 0)));
            ring(c, "Revisión del móvil", "Párala y vuelve a la app para ver el resultado", 0);
            return;
        }
        if (HUSH.equals(i.getAction())) { PendingResult r = goAsync(); hush(c); Sync.stop(c, r::finish); return; }
        if (SNOOZE.equals(i.getAction())) {
            PendingResult r = goAsync();
            String t = i.getStringExtra("t"), x = i.getStringExtra("x");
            snooze(c, t, x, i.getIntExtra("n", 0));
            Sync.snooze(c, t, x, i.getIntExtra("n", 0), r::finish);
            return;
        }
        if (REPEAT.equals(i.getAction())) { ring(c, i.getStringExtra("t"), i.getStringExtra("x"), i.getIntExtra("n", 0)); return; }
        if (SWITCH.equals(i.getAction())) {
            int type = i.getIntExtra("a", -1);
            if (type >= 0 && type < Engine.UNKNOWN) Store.switchReal(c, type);
        }
        // Si el usuario quita la notificacion, no vuelve hasta que abra la app, cambie de actividad, llegue un aviso, actualice o reinicie.
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) back(c);
        if (GONE.equals(i.getAction())) Store.prefs(c).edit().putLong("quitada", Store.version(c)).apply();
        if (Store.prefs(c).getBoolean("familia", false)) return; // ese movil solo mira los turnos de otra persona
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) {
            manager(c).cancel(ID_UPDATE);
            // El instalador del movil puede quitar este permiso: se dice en el momento, no cuando haga falta la alarma.
            if (Build.VERSION.SDK_INT >= 34 && !c.getPackageManager().hasSystemFeature("android.hardware.type.watch") && !manager(c).canUseFullScreenIntent())
                update(c, "Falta el permiso de la alarma", "Toca para que se vea con el móvil bloqueado",
                        new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, android.net.Uri.parse("package:" + c.getPackageName())));
        }
        Update.plan(c);
        schedule(c); // tambien tras reiniciar, actualizar o cambiar la hora
    }

    /** Dos toques, para lo que no merece una alarma. */
    static void buzz(Context c) { c.getSystemService(Vibrator.class).vibrate(VibrationEffect.createWaveform(new long[]{0, 350, 200, 350}, -1), Ring.ALARM); }

    /** Aviso del modo prueba: suena y vibra igual que uno real. */
    static void test(Context c, String title, String text, boolean loud) {
        fire(c, ID_TEST, "PRUEBA: " + title, text, loud, Store.load(c), Store.now(c));
    }

    static boolean alarmMuted(Context c) { return c.getSystemService(AudioManager.class).getStreamVolume(AudioManager.STREAM_ALARM) == 0; }

    // ---- Revision: una alarma de verdad dentro de 20 s, para ver si llega con el movil bloqueado.

    static final int CHECK_SECONDS = 20;

    static android.content.SharedPreferences check(Context c) { return c.getSharedPreferences("revision", Context.MODE_PRIVATE); }

    /** Apunta un resultado, solo si hay una revision en marcha. */
    static void note(Context c, String key, int value) {
        if (System.currentTimeMillis() - check(c).getLong("inicio", 0) < 3 * Engine.MIN) check(c).edit().putInt(key, value).commit();
    }

    static void startCheck(Context c) {
        hush(c);
        long at = System.currentTimeMillis() + CHECK_SECONDS * 1000L;
        check(c).edit().clear().putLong("inicio", System.currentTimeMillis()).commit();
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(c, 40, new Intent(c, Alerts.class).setAction(CHECK).putExtra("at", at),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
    }

    // ---- Alarma: suena en Ring, se para, se pospone o se repite.

    private static void ring(Context c, String title, String text, int left) {
        repeatAlarm(c, null, null, 0);
        manager(c).cancel(ID_WAIT);
        try {
            c.startForegroundService(new Intent(c, Ring.class).putExtra("t", title).putExtra("x", text).putExtra("n", left));
        } catch (RuntimeException e) { // Android no deja arrancarla: al menos, notificacion y vibracion
            manager(c).notify(ID_WAIT, ringing(c, title, text, left, false, false));
            c.getSystemService(Vibrator.class).vibrate(VibrationEffect.createWaveform(Ring.PATTERN, -1), Ring.ALARM);
        }
    }

    /** Solo nuestra notificacion lo sabe: asi otra app no puede callar la alarma abriendo esta. */
    static synchronized String token(Context c) {
        android.content.SharedPreferences p = c.getSharedPreferences("alarma", Context.MODE_PRIVATE);
        String t = p.getString("clave", null);
        if (t == null) p.edit().putString("clave", t = java.util.UUID.randomUUID().toString()).commit();
        return t;
    }

    /** El usuario la para: se calla aqui y en el otro dispositivo. */
    static void stop(Context c) { hush(c); Sync.stop(c, () -> { }); }

    /** La para del todo en este dispositivo, tambien las repeticiones. */
    static void hush(Context c) {
        repeatAlarm(c, null, null, 0);
        c.stopService(new Intent(c, Ring.class));
        manager(c).cancel(ID_RING);
        manager(c).cancel(ID_WAIT);
    }

    /** La calla y vuelve a sonar pasado el intervalo elegido. */
    static void snooze(Context c, String title, String text, int left) {
        c.stopService(new Intent(c, Ring.class));
        repeatAlarm(c, title, text, Math.max(left - 1, left < 0 ? -1 : 0));
        manager(c).notify(ID_WAIT, ringing(c, title, text, left, false, true));
    }

    static void unanswered(Context c, String title, String text, int left) {
        if (left != 0) repeatAlarm(c, title, text, left < 0 ? -1 : left - 1);
        manager(c).notify(ID_WAIT, ringing(c, title, text, left, false, left != 0));
    }

    /** Suena enseguida, con una alarma de verdad: asi Android deja abrirla aunque la app este cerrada. */
    static void soon(Context c, String title, String text, int left) { repeatAlarm(c, title, text, left, 500); }

    private static void repeatAlarm(Context c, String title, String text, int left) {
        repeatAlarm(c, title, text, left, Math.max(1, Ring.Settings.every(c)) * Engine.MIN);
    }

    private static void repeatAlarm(Context c, String title, String text, int left, long in) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(c, 22, new Intent(c, Alerts.class).setAction(REPEAT)
                .putExtra("t", title).putExtra("x", text).putExtra("n", left), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (title == null) { am.cancel(p); return; }
        long at = System.currentTimeMillis() + in;
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
    }

    /** Prueba desde los ajustes: suena y se enseña la pantalla entera, sin la notificacion flotante encima. */
    static void preview(Context c) {
        String t = "PRUEBA: Pausa completa", x = "Así te avisará la app";
        int left = Ring.Settings.repeats(c);
        hush(c);
        c.startForegroundService(new Intent(c, Ring.class).putExtra("t", t).putExtra("x", x).putExtra("n", left).putExtra("s", true));
        c.startActivity(new Intent(c, RingActivity.class).putExtra("t", t).putExtra("x", x).putExtra("n", left));
        Sync.test(c, t, x, left);
    }

    static Notification ringing(Context c, String title, String text, int left, boolean now, boolean again) {
        return ringing(c, title, text, left, now, again, false);
    }

    static Notification ringing(Context c, String title, String text, int left, boolean now, boolean again, boolean shown) {
        int f = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE, every = Ring.Settings.every(c);
        PendingIntent stop = PendingIntent.getBroadcast(c, 30, new Intent(c, Alerts.class).setAction(HUSH), f);
        Notification.Builder b = icon(c, base(c, now && !shown ? CH_ALERT : CH_NOW).setContentTitle(title)
                .setContentText(!again ? text : text + " · Vuelve a sonar en " + every + " min")
                .setCategory(Notification.CATEGORY_ALARM).setAutoCancel(true).setOngoing(now).setDeleteIntent(stop)
                .setContentIntent(PendingIntent.getActivity(c, 32, new Intent(c, MainActivity.class).putExtra("parar", token(c))
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), f)), Store.load(c), Store.now(c));
        if (now || again) b.addAction(new Notification.Action.Builder(null, "PARAR", stop).build());
        if (now && every > 0) b.addAction(new Notification.Action.Builder(null, "Posponer " + every + " min",
                PendingIntent.getBroadcast(c, 31, new Intent(c, Alerts.class).setAction(SNOOZE)
                        .putExtra("t", title).putExtra("x", text).putExtra("n", left), f)).build());
        if (now && !shown) b.setFullScreenIntent(PendingIntent.getActivity(c, 33, new Intent(c, RingActivity.class)
                .putExtra("t", title).putExtra("x", text).putExtra("n", left)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP), f), true);
        return b.build();
    }

    private static void fire(Context c, int id, String title, String text, boolean loud, List<Engine.Ev> l, long now) {
        NotificationManager m = manager(c);
        if (loud && enabled(c)) { m.cancel(id); ring(c, title, text, Ring.Settings.repeats(c)); return; }
        m.cancel(id);
        m.notify(id, icon(c, base(c, CH_QUIET).setContentTitle(title).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setCategory(Notification.CATEGORY_STATUS).setAutoCancel(true), l, now).build());
    }

    /** Si Android deja que los avisos suenen: ni la app ni el canal estan apagados. */
    static boolean enabled(Context c) {
        NotificationManager m = manager(c);
        return m.areNotificationsEnabled() && m.getNotificationChannel(CH_ALERT).getImportance() >= NotificationManager.IMPORTANCE_DEFAULT;
    }

    static void updated(Context c) { manager(c).cancel(ID_UPDATE); }

    static void update(Context c, String title, String text, Intent open) {
        Notification.Builder b = base(c, CH_NOW).setContentTitle(title).setContentText(text).setAutoCancel(true);
        if (open != null) b.setContentIntent(PendingIntent.getActivity(c, 3, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        manager(c).notify(ID_UPDATE, b.build());
    }

    static void schedule(Context c) {
        long now = System.currentTimeMillis();
        Engine.Status s = Store.status(c, Store.real(c), now, false);
        Engine.Plan next = s.empty ? null : Store.plan(c, Store.real(c), s, now, false);
        if (!s.empty) Engine.planMarks(s, next, Store.nextName(c, s, now, false));
        s.van = Store.van(c, s, now, false) == 1;
        showNow(c, s, next);
        Esfera.update(c);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        Intent i = new Intent(c, Alerts.class).setAction(FIRE);
        Engine.Mark m = s.empty ? null : Engine.nextAlert(s, now);
        if (m == null) { am.cancel(PendingIntent.getBroadcast(c, 0, i, flags)); return; }
        i.putExtra("t", m.title).putExtra("x", m.text)
                .putExtra("b", m.buzz).putExtra("l", m.loud && !(s.act == Engine.REST && Store.quiet(c, s.actStart, false)));
        PendingIntent p = PendingIntent.getBroadcast(c, 0, i, flags);
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, m.at, p);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, m.at, p);
    }

    private static PendingIntent self(Context c, String action, int code, int type) {
        return PendingIntent.getBroadcast(c, code, new Intent(c, Alerts.class).setAction(action).putExtra("a", type),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static final String[] SHORT = {"Conducir", "Trabajo", "Dispon.", "Descanso"};

    /** Vuelve a poner la cuenta atras aunque se hubiera quitado; hace falta llamar despues a schedule. */
    static void back(Context c) { if (Store.prefs(c).contains("quitada")) Store.prefs(c).edit().remove("quitada").commit(); }

    private static void showNow(Context c, Engine.Status s, Engine.Plan next) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent tick = self(c, TICK, 20, -1);
        if (s.empty || Store.prefs(c).getLong("quitada", -1) == Store.version(c)) {
            am.cancel(tick);
            manager(c).cancel(ID_NOW);
            return;
        }
        // Mueve la barra cada 5 min, sin despertar el movil si esta dormido.
        am.set(AlarmManager.RTC, System.currentTimeMillis() + 5 * Engine.MIN, tick);
        // En el reloj la cuenta atras ya esta en la esfera, y una notificacion fija dejaria siempre el punto de avisos.
        if (Ring.watch(c)) { manager(c).cancel(ID_NOW); return; }
        // Con el descanso ya hecho, lo que cuenta es la salida, no las 24 h.
        long now = System.currentTimeMillis();
        String leaving = Engine.leaving(s, next, now);
        long at = leaving == null ? s.mainAt : next.exit, from = leaving == null ? s.mainFrom : s.actStart;
        Notification.Builder b = base(c, CH_NOW)
                .setContentTitle(leaving != null ? leaving : s.pauseDone ? "Descanso · pausa hecha" : s.name())
                .setContentText(leaving != null ? "Sales" + Engine.at(at, now) : s.mainLabel.replace("Empezar descanso", "Descanso")
                        + (s.complete ? " desde las " : s.over ? " · era a las " : s.goal || s.mainLabel.startsWith("Límite") ? " a las " : " antes de las ")
                        + Engine.clock(at))
                .setOngoing(true).setOnlyAlertOnce(true).setDeleteIntent(self(c, GONE, 21, -1));
        long total = at - from, done = now - from;
        b.setProgress(1000, total <= 0 ? 1000 : (int) Math.max(0, Math.min(1000, done * 1000 / total)), false);
        // En la Now Bar solo mientras haya algo que contar. Ahi los botones son estrechos.
        boolean live = at > now && Live.dress(c, b, s, leaving == null ? Scale.of(s, now) : Scale.exit(s, at, now));
        if (live) {
            // Samsung pega el tiempo al titulo: los dos espacios fijos lo separan.
            b.setContentTitle((leaving == null ? s.name() : leaving) + "\u00A0\u00A0").setVisibility(Notification.VISIBILITY_PUBLIC);
            if (leaving == null) b.setContentText(Engine.brief(s, now));
        }
        for (int type : new int[]{Engine.DRIVE, Engine.REST, Engine.WORK, Engine.AVAIL})
            if (type != s.act && !(s.van && (type == Engine.DRIVE || type == Engine.AVAIL))) b.addAction(new Notification.Action.Builder(Icon.createWithResource(c, ICONS[type]),
                    s.van && type == Engine.WORK ? "Trabajo y furgón" : live ? SHORT[type] : Engine.NAMES[type], self(c, SWITCH, 10 + type, type)).build());
        if (at > now)
            b.setWhen(at).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true);
        // Al cambiar de una forma a otra se pone de nuevo, para que Samsung no conserve la de antes.
        if (live && Store.prefs(c).getBoolean("nowSuya", false) != Live.own(c)) {
            manager(c).cancel(ID_NOW);
            Store.prefs(c).edit().putBoolean("nowSuya", Live.own(c)).apply();
        }
        manager(c).notify(ID_NOW, icon(c, b, Store.real(c), System.currentTimeMillis()).build());
    }

    static NotificationManager manager(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.deleteNotificationChannel("avisos"); // los de versiones anteriores
        nm.deleteNotificationChannel("alarma");
        NotificationChannel a = new NotificationChannel(CH_ALERT, "Alarma de pausas y límites", NotificationManager.IMPORTANCE_HIGH);
        a.setSound(null, null); // lo pone Ring: Samsung calla el del canal con el movil en silencio
        a.enableVibration(false);
        nm.createNotificationChannel(a);
        nm.createNotificationChannel(new NotificationChannel(CH_QUIET, "Descansos largos, sin sonido",
                NotificationManager.IMPORTANCE_LOW));
        // Siempre esta puesta: que no deje el numero encima del icono. En un canal ya creado no se puede cambiar, por eso es otro.
        nm.deleteNotificationChannel("actual");
        NotificationChannel now = new NotificationChannel(CH_NOW, "Cuenta atrás actual", NotificationManager.IMPORTANCE_LOW);
        now.setShowBadge(false);
        nm.createNotificationChannel(now);
        return nm;
    }

    static Notification.Builder base(Context c, String channel) {
        // Local: cada dispositivo avisa por su cuenta, asi no llegan dobles al reloj.
        return new Notification.Builder(c, channel).setSmallIcon(R.drawable.ic_reloj).setLocalOnly(true)
                .setGroup(channel) // que Android no junte el aviso con la cuenta atras
                .setContentIntent(PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE));
    }
}
