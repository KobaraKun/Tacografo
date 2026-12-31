package es.tacografo.descansos;

import android.content.Context;
import androidx.wear.watchface.complications.data.ComplicationData;
import androidx.wear.watchface.complications.data.ComplicationText;
import androidx.wear.watchface.complications.data.ComplicationType;
import androidx.wear.watchface.complications.data.CountDownTimeReference;
import androidx.wear.watchface.complications.data.CountUpTimeReference;
import androidx.wear.watchface.complications.data.LongTextComplicationData;
import androidx.wear.watchface.complications.data.TimeDifferenceComplicationText;
import androidx.wear.watchface.complications.data.TimeDifferenceStyle;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

/** La cuenta atras en la esfera del reloj. Los minutos los descuenta la propia esfera, sin despertar la app. */
public class Esfera extends Fuente {
    /** La pantalla de inicio de este aparato. */
    static final Class<?> HOME = MainActivity.class;

    static void update(Context c) { Fuente.update(c); }
    static void online(Context c) { }

    /** Para que, en muy corto. */
    static String goal(String label) {
        if (label.startsWith("Empezar")) return "descanso";
        if (label.startsWith("Límite")) return label.contains("10 h") ? "10 h" : label.contains("9 h") ? "9 h" : "límite";
        if (label.contains("ompensación")) return "saldar";
        if (label.contains("diario partido")) return "9 h";
        if (label.contains("diario reducido")) return "9 h";
        if (label.contains("diario")) return "11 h";
        if (label.contains("semanal reducido")) return "24 h";
        if (label.contains("semanal")) return "45 h";
        if (label.startsWith("3 h")) return "3 h";
        if (label.toLowerCase().contains("pausa")) return "pausa";
        return "descanso";
    }

    @Override ComplicationData make(ComplicationType type, Engine.Status s, long now) {
        if (s == null) return type == ComplicationType.LONG_TEXT ? line("para la pausa", "antes de 16:37", "Pausa antes de las 16:37")
                : data(type, plain("1:50"), "pausa", 593, 1000, R.drawable.ic_conducir, "Cuenta atrás");
        if (s.empty) return type == ComplicationType.LONG_TEXT ? line("elige actividad", "en la app", "Elige actividad en la app")
                : data(type, plain("--"), "sin datos", 0, 1004, R.drawable.ic_reloj, "Descansos");
        boolean late = !s.complete && now >= s.mainAt;
        String said = Engine.NAMES[s.act] + ". " + s.mainLabel + " a las " + Engine.clock(s.mainAt), goal = goal(s.mainLabel);
        if (type == ComplicationType.LONG_TEXT) {
            boolean limit = s.mainLabel.startsWith("Límite");
            return line(s.complete ? "completo" : late ? "fuera de plazo" : goal.equals("pausa") ? "para la pausa" : goal.equals("descanso") ? "para descansar" : goal.equals("saldar") ? "para compensar" : limit ? goal.equals("límite") ? s.mainLabel.toLowerCase() : "límite de " + goal : "para " + goal,
                    (s.complete ? "desde las " : s.goal || late ? "a las " : "antes de ") + Engine.clock(s.mainAt), said);
        }
        ComplicationText t;
        float done = 1;
        if (s.complete) t = plain("Hecho");
        else {
            // STOPWATCH con minutos da «12:21» y «0:20»; el formato con letras no cabe en los arcos de Samsung.
            // La esfera redondea hacia arriba; en los limites la app redondea hacia abajo, para no pasarse.
            Instant at = Instant.ofEpochMilli(late || s.goal ? s.mainAt : s.mainAt - Engine.MIN + 1);
            TimeDifferenceComplicationText.Builder b = late
                    ? new TimeDifferenceComplicationText.Builder(TimeDifferenceStyle.STOPWATCH, new CountUpTimeReference(at)).setText("+^1")
                    : new TimeDifferenceComplicationText.Builder(TimeDifferenceStyle.STOPWATCH, new CountDownTimeReference(at));
            t = b.setMinimumTimeUnit(TimeUnit.MINUTES).build();
            if (!late && s.mainAt > s.mainFrom) done = (now - s.mainFrom) / (float) (s.mainAt - s.mainFrom);
        }
        // El maximo lleva la actividad (1000 + tipo; 1005 = fuera de plazo): asi nuestras esferas saben que color poner.
        float max = 1000 + (late || s.over ? 5 : s.act);
        return data(type, t, goal, done * max, max, Alerts.ICONS[s.act], said);
    }

    private ComplicationData line(String title, String text, String said) {
        return new LongTextComplicationData.Builder(plain(text), plain(said)).setTitle(plain(title)).setTapAction(open()).build();
    }
}
