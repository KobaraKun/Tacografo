package es.tacografo.descansos;

import android.content.Context;

/** El reloj pone al dia sus esferas; el movil, el cuadrante y el widget. */
final class Esfera {
    static void update(Context c) { Agenda.refresh(c); }

    private Esfera() { }
}
