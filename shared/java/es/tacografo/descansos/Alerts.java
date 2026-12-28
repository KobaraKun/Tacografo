package es.tacografo.descansos;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import java.time.ZoneId;

/** Programa el siguiente aviso y mantiene la notificacion con la cuenta atras. */
public class Alerts extends BroadcastReceiver {
    static final String FIRE = "es.tacografo.descansos.AVISO";
    private static final String CH_ALERT = "avisos", CH_NOW = "actual";
    private static final int ID_NOW = 1, ID_ALERT = 2, ID_UPDATE = 3, ID_TEST = 4;

    @Override public void onReceive(Context c, Intent i) {
        if (FIRE.equals(i.getAction())) {
            Notification.Builder b = base(c, CH_ALERT)
                    .setContentTitle(i.getStringExtra("t")).setContentText(i.getStringExtra("x"))
                    .setCategory(Notification.CATEGORY_ALARM).setAutoCancel(true);
            manager(c).notify(ID_ALERT, b.build());
        }
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) manager(c).cancel(ID_UPDATE);
        Update.plan(c);
        schedule(c); // tambien tras reiniciar, actualizar o cambiar la hora
    }

    /** Aviso del modo prueba: suena y vibra igual que uno real. */
    static void test(Context c, String title, String text) {
        manager(c).notify(ID_TEST, base(c, CH_ALERT).setContentTitle("PRUEBA: " + title).setContentText(text)
                .setCategory(Notification.CATEGORY_ALARM).setAutoCancel(true).build());
    }

    static void update(Context c, String title, String text, Intent open) {
        Notification.Builder b = base(c, CH_NOW).setContentTitle(title).setContentText(text).setAutoCancel(true);
        if (open != null) b.setContentIntent(PendingIntent.getActivity(c, 3, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        manager(c).notify(ID_UPDATE, b.build());
    }

    static void schedule(Context c) {
        long now = System.currentTimeMillis();
        Engine.Status s = Engine.compute(Store.real(c), now, ZoneId.systemDefault());
        showNow(c, s);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        Intent i = new Intent(c, Alerts.class).setAction(FIRE);
        Engine.Mark m = s.empty ? null : Engine.nextAlert(s, now);
        if (m == null) { am.cancel(PendingIntent.getBroadcast(c, 0, i, flags)); return; }
        i.putExtra("t", m.title).putExtra("x", m.text);
        PendingIntent p = PendingIntent.getBroadcast(c, 0, i, flags);
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, m.at, p);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, m.at, p);
    }

    private static void showNow(Context c, Engine.Status s) {
        if (s.empty) { manager(c).cancel(ID_NOW); return; }
        Notification.Builder b = base(c, CH_NOW)
                .setContentTitle(Engine.NAMES[s.act])
                .setContentText(s.mainLabel + " · " + Engine.clock(s.mainAt))
                .setOngoing(true).setOnlyAlertOnce(true);
        if (s.mainAt > System.currentTimeMillis())
            b.setWhen(s.mainAt).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true);
        manager(c).notify(ID_NOW, b.build());
    }

    private static NotificationManager manager(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel a = new NotificationChannel(CH_ALERT, "Avisos de límites y descansos",
                NotificationManager.IMPORTANCE_HIGH);
        a.enableVibration(true);
        a.setVibrationPattern(new long[]{0, 500, 200, 500, 200, 800});
        nm.createNotificationChannel(a);
        nm.createNotificationChannel(new NotificationChannel(CH_NOW, "Cuenta atrás actual",
                NotificationManager.IMPORTANCE_LOW));
        return nm;
    }

    private static Notification.Builder base(Context c, String channel) {
        // Local: cada dispositivo avisa por su cuenta, asi no llegan dobles al reloj.
        return new Notification.Builder(c, channel).setSmallIcon(R.drawable.ic_reloj).setLocalOnly(true)
                .setContentIntent(PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE));
    }
}
