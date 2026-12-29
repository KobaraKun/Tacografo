package es.tacografo.descansos;

import android.app.Notification;
import android.content.Context;
import java.time.LocalDate;
import java.time.ZoneId;

/** Al empezar la jornada pregunta que vehiculo se lleva, si no se sabe ya por la tarjeta. */
final class Ask {
    private static final int ID = 8;
    /** La app esta abierta delante: pregunta ella y sobra la notificacion. */
    static boolean open;

    /** El dia por el que hay que preguntar; null si no hay jornada, ya se sabe o no hay vehiculos que ofrecer. */
    static LocalDate day(Context c, Engine.Status s) {
        if (s.empty || s.dayStart < 0) return null;
        Turnos t = Agenda.load(c);
        Dias d = Agenda.dias(c, t);
        LocalDate day = t.day(Agenda.local(s.dayStart));
        return d.known(day).isEmpty() && !d.list(LocalDate.now()).isEmpty() ? day : null;
    }

    static boolean asked(Context c, long dayStart) { return Store.prefs(c).getLong("preguntado", -1) == dayStart; }

    static void asking(Context c, long dayStart) {
        Store.prefs(c).edit().putLong("preguntado", dayStart).commit();
        done(c);
    }

    static void done(Context c) { Alerts.manager(c).cancel(ID); }

    /** La jornada puede empezar desde el reloj o la notificacion: entonces se deja un aviso sin sonido. */
    static void check(Context c) {
        long now = System.currentTimeMillis();
        Engine.Status s = Engine.compute(Store.real(c), now, ZoneId.systemDefault());
        if (s.empty || s.dayStart < 0) { done(c); return; }
        if (open || asked(c, s.dayStart) || Store.prefs(c).getLong("avisado", -1) == s.dayStart || now - s.dayStart > 2 * Engine.H || day(c, s) == null) return;
        Store.prefs(c).edit().putLong("avisado", s.dayStart).commit();
        Notification.Builder b = Alerts.base(c, Alerts.CH_NOW).setContentTitle("¿Qué llevas hoy?").setContentText("Toca para elegir la matrícula, con el vehículo parado").setAutoCancel(true);
        Alerts.manager(c).notify(ID, b.build());
    }

    private Ask() { }
}
