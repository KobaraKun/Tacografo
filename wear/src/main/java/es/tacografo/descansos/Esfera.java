package es.tacografo.descansos;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.RemoteException;
import androidx.wear.watchface.complications.data.ComplicationData;
import androidx.wear.watchface.complications.data.ComplicationText;
import androidx.wear.watchface.complications.data.ComplicationType;
import androidx.wear.watchface.complications.data.CountDownTimeReference;
import androidx.wear.watchface.complications.data.CountUpTimeReference;
import androidx.wear.watchface.complications.data.MonochromaticImage;
import androidx.wear.watchface.complications.data.PlainComplicationText;
import androidx.wear.watchface.complications.data.RangedValueComplicationData;
import androidx.wear.watchface.complications.data.ShortTextComplicationData;
import androidx.wear.watchface.complications.data.TimeDifferenceComplicationText;
import androidx.wear.watchface.complications.data.TimeDifferenceStyle;
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceService;
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester;
import androidx.wear.watchface.complications.datasource.ComplicationRequest;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.TimeUnit;

/** La cuenta atras en la esfera del reloj. Los minutos los descuenta la propia esfera, sin despertar la app. */
public class Esfera extends ComplicationDataSourceService {
    static void update(Context c) {
        ComplicationDataSourceUpdateRequester.create(c, new ComponentName(c, Esfera.class)).requestUpdateAll();
    }

    @Override public void onComplicationRequest(ComplicationRequest r, ComplicationRequestListener l) {
        long now = System.currentTimeMillis();
        Engine.Status s = Engine.compute(Store.real(this), now, ZoneId.systemDefault(), Store.settled(this, false));
        ComplicationText t;
        float done = 0;
        if (s.empty) t = plain("--");
        else if (s.complete) { t = plain("Hecho"); done = 1; }
        else {
            boolean late = now >= s.mainAt;
            // STOPWATCH con minutos da «12:21» y «0:20»; el formato con letras no cabe en los arcos de Samsung.
            // La esfera redondea hacia arriba; en los limites la app redondea hacia abajo, para no pasarse.
            Instant at = Instant.ofEpochMilli(late || s.goal ? s.mainAt : s.mainAt - Engine.MIN + 1);
            TimeDifferenceComplicationText.Builder b = late
                    ? new TimeDifferenceComplicationText.Builder(TimeDifferenceStyle.STOPWATCH, new CountUpTimeReference(at)).setText("+^1")
                    : new TimeDifferenceComplicationText.Builder(TimeDifferenceStyle.STOPWATCH, new CountDownTimeReference(at));
            t = b.setMinimumTimeUnit(TimeUnit.MINUTES).build();
            done = late || s.mainAt <= s.mainFrom ? 1 : Math.max(0, Math.min(1, (now - s.mainFrom) / (float) (s.mainAt - s.mainFrom)));
        }
        ComplicationData d = data(r.getComplicationType(), t, done, s.empty ? R.drawable.ic_reloj : Alerts.ICONS[s.act],
                s.empty ? "Descansos" : Engine.NAMES[s.act] + ". " + s.mainLabel + " a las " + Engine.clock(s.mainAt));
        try { l.onComplicationData(d); } catch (RemoteException ignored) { } // la esfera ya no esta: volvera a pedirla
    }

    @Override public ComplicationData getPreviewData(ComplicationType type) {
        return data(type, plain("1:49"), 0.6f, R.drawable.ic_conducir, "Cuenta atrás");
    }

    private static ComplicationText plain(String s) { return new PlainComplicationText.Builder(s).build(); }

    private ComplicationData data(ComplicationType type, ComplicationText t, float done, int icon, String text) {
        MonochromaticImage i = new MonochromaticImage.Builder(Icon.createWithResource(this, icon)).build();
        PendingIntent open = PendingIntent.getActivity(this, 2, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        if (type == ComplicationType.RANGED_VALUE)
            return new RangedValueComplicationData.Builder(done, 0, 1, plain(text)).setText(t).setMonochromaticImage(i).setTapAction(open).build();
        if (type == ComplicationType.SHORT_TEXT)
            return new ShortTextComplicationData.Builder(t, plain(text)).setMonochromaticImage(i).setTapAction(open).build();
        return null;
    }
}
