package es.tacografo.descansos;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Avisa sin sonido de si es dia libre o toca trabajar. Una app no puede cambiar la esfera, pero las rutinas de Samsung
 *  si, y se ponen en marcha con una notificacion que lleve esas palabras: no usarlas en ningun otro aviso. */
public class Modo extends BroadcastReceiver {
    static final String FREE = "Día libre", WORK = "Toca trabajar";
    private static final String CH = "modo2";
    private static final int ID = 9;

    @Override public void onReceive(Context c, Intent i) { check(c); }

    static boolean on(Context c) { return Store.prefs(c).getBoolean("modo", false); }

    static void set(Context c, boolean on) {
        Store.prefs(c).edit().putBoolean("modo", on).remove("modoActual").commit();
        check(c);
    }

    private static PendingIntent wake(Context c) {
        return PendingIntent.getBroadcast(c, 52, new Intent(c, Modo.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Solo avisa cuando cambia. */
    static void check(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (!on(c)) { am.cancel(wake(c)); return; }
        long ms = System.currentTimeMillis();
        LocalDateTime now = Agenda.local(ms);
        Turnos t = Agenda.load(c);
        Engine.Status s = Engine.compute(Store.real(c), ms, ZoneId.systemDefault());
        // Con 3 h de descanso ya se ha acabado la jornada; una pausa no cuenta.
        boolean rest = s.act == Engine.REST, busy = !s.empty && s.dayStart >= 0 && !(rest && s.elapsed >= 3 * Engine.H);
        int work = t.work(busy, now);
        if (work >= 0 && work != Store.prefs(c).getInt("modoActual", -1)) {
            Store.prefs(c).edit().putInt("modoActual", work).commit();
            tell(c, work == 1);
        }
        long at = t.change(now).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() + 1000;
        if (busy && rest) at = Math.min(at, s.actStart + 3 * Engine.H + 1000);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, wake(c));
    }

    /** Se quita la anterior para que cada una cuente como nueva. La rutina la ve al llegar: a los 10 s sobra y se borra sola. */
    static void tell(Context c, boolean work) {
        NotificationManager nm = Alerts.manager(c);
        nm.deleteNotificationChannel("modo");
        NotificationChannel h = new NotificationChannel(CH, "Cambio de esfera, sin sonido", NotificationManager.IMPORTANCE_LOW);
        h.setShowBadge(false);
        nm.createNotificationChannel(h);
        nm.cancel(ID); nm.cancel(ID + 1);
        nm.notify(ID + (work ? 1 : 0), Alerts.base(c, CH).setContentTitle(work ? WORK : FREE).setContentText("Para la rutina que cambia la esfera")
                .setAutoCancel(true).setTimeoutAfter(10_000).build());
    }
}
