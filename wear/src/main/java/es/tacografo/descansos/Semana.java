package es.tacografo.descansos;

import androidx.wear.watchface.complications.data.ComplicationData;
import androidx.wear.watchface.complications.data.ComplicationType;

/** Conduccion de la semana, sobre 56 h. */
public class Semana extends Fuente {
    @Override ComplicationData make(ComplicationType type, Engine.Status s, long now) {
        long d = s == null ? 1112 * Engine.MIN : s.empty ? 0 : s.weekDrive;
        return data(type, plain(Engine.hm(d, false)), "semana", d / Engine.MIN, 3360, R.drawable.ic_conducir, "Conducción de la semana " + Engine.hm(d, false));
    }
}
