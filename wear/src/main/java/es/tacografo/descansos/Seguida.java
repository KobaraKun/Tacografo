package es.tacografo.descansos;

import androidx.wear.watchface.complications.data.ComplicationData;
import androidx.wear.watchface.complications.data.ComplicationType;

/** Conduccion desde la ultima pausa completa, sobre 4:30. */
public class Seguida extends Fuente {
    @Override ComplicationData make(ComplicationType type, Engine.Status s, long now) {
        long d = s == null ? 160 * Engine.MIN : s.empty ? 0 : s.cont;
        return data(type, plain(Engine.hm(d, false)), "Seguida", d / Engine.MIN, 270, R.drawable.ic_conducir, "Conducción seguida " + Engine.hm(d, false));
    }
}
