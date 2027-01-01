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
import androidx.wear.watchface.complications.data.MonochromaticImage;
import androidx.wear.watchface.complications.data.PlainComplicationText;
import androidx.wear.watchface.complications.data.RangedValueComplicationData;
import androidx.wear.watchface.complications.data.ShortTextComplicationData;
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceService;
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester;
import androidx.wear.watchface.complications.datasource.ComplicationRequest;
import java.time.ZoneId;

/** Base de los datos que la app da a las esferas. */
abstract class Fuente extends ComplicationDataSourceService {
    static void update(Context c) {
        for (Class<?> k : new Class<?>[]{Esfera.class, Hoy.class, Semana.class, Seguida.class, Disco.class})
            ComplicationDataSourceUpdateRequester.create(c, new ComponentName(c, k)).requestUpdateAll();
    }

    /** s es null en la vista previa. */
    abstract ComplicationData make(ComplicationType type, Engine.Status s, long now);

    @Override public final void onComplicationRequest(ComplicationRequest r, ComplicationRequestListener l) {
        long now = System.currentTimeMillis();
        ComplicationData d = make(r.getComplicationType(),
                Store.status(this, Store.real(this), now, false), now);
        try { l.onComplicationData(d); } catch (RemoteException ignored) { } // la esfera ya no esta: volvera a pedirla
    }

    @Override public final ComplicationData getPreviewData(ComplicationType type) { return make(type, null, 0); }

    /** La salida, si llega antes que el siguiente descanso por completar, como en la cuenta del movil; si no, 0. Con todo hecho, solo el ultimo dia. */
    final long leaving(Engine.Status s, long now) {
        if (s.empty || s.act != Engine.REST) return 0;
        Engine.Plan p = Store.plan(this, Store.real(this), s, now, false);
        return Engine.leaving(s, p, now) == null || s.complete && p.exit - now > 24 * Engine.H ? 0 : p.exit;
    }

    static ComplicationText plain(String s) { return new PlainComplicationText.Builder(s).build(); }

    PendingIntent open() { return PendingIntent.getActivity(this, 2, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE); }

    ComplicationData data(ComplicationType type, ComplicationText t, String title, float value, float max, int icon, String said) {
        MonochromaticImage i = new MonochromaticImage.Builder(Icon.createWithResource(this, icon)).build();
        if (type == ComplicationType.RANGED_VALUE)
            return new RangedValueComplicationData.Builder(Math.max(0, Math.min(max, value)), 0, max, plain(said))
                    .setText(t).setTitle(plain(title)).setMonochromaticImage(i).setTapAction(open()).build();
        if (type == ComplicationType.SHORT_TEXT)
            return new ShortTextComplicationData.Builder(t, plain(said)).setMonochromaticImage(i).setTapAction(open()).build();
        return null;
    }
}
