package es.tacografo.descansos;

import androidx.wear.watchface.complications.data.ComplicationData;
import androidx.wear.watchface.complications.data.ComplicationType;

/** Conduccion de la jornada, sobre 9 h (10 si ya se ha ampliado). */
public class Hoy extends Fuente {
    @Override ComplicationData make(ComplicationType type, Engine.Status s, long now) {
        long d = s == null ? 290 * Engine.MIN : s.empty ? 0 : s.dayDrive;
        return data(type, plain(Engine.hm(d, false)), "Hoy", d / Engine.MIN, d > 9 * Engine.H ? 600 : 540, R.drawable.ic_conducir, "Conducción de hoy " + Engine.hm(d, false));
    }
}
