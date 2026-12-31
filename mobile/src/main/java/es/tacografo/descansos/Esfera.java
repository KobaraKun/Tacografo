package es.tacografo.descansos;

import android.content.Context;

/** El reloj pone al dia sus esferas; el movil, el cuadrante y el widget. */
final class Esfera {
    /** La pantalla de inicio de este aparato. */
    static final Class<?> HOME = HoyActivity.class;

    static void update(Context c) { Agenda.refresh(c); }
    /** Con internet, al mirar si hay version nueva. */
    static void online(Context c) throws java.io.IOException { Calendario.fetch(c); }

    private Esfera() { }
}
