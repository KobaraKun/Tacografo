package es.tacografo.descansos;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Icon;
import androidx.wear.watchface.complications.data.ComplicationData;
import androidx.wear.watchface.complications.data.ComplicationType;
import androidx.wear.watchface.complications.data.PhotoImageComplicationData;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** Las 24 h de hoy por colores, como el disco del tacografo. Es una imagen transparente para poner en la esfera. */
public class Disco extends Fuente {
    private static final int SIZE = 480;

    @Override ComplicationData make(ComplicationType type, Engine.Status s, long now) {
        if (type != ComplicationType.PHOTO_IMAGE) return null;
        Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas g = new Canvas(b);
        if (s == null) for (int[] x : new int[][]{{Engine.REST, 0, 480}, {Engine.WORK, 480, 500}, {Engine.DRIVE, 500, 630}, {Engine.REST, 630, 680}, {Engine.WORK, 680, 727}, {Engine.DRIVE, 727, 887}})
            arc(g, RingView.COLORS[x[0]], x[1], x[2]);
        else if (!s.empty) {
            ZoneId z = ZoneId.systemDefault();
            LocalDate today = Instant.ofEpochMilli(now).atZone(z).toLocalDate();
            List<Engine.Ev> l = Engine.normalize(Store.real(this));
            for (int i = 0; i < l.size(); i++) {
                long to = Math.min(now, i + 1 < l.size() ? l.get(i + 1).start : now);
                if (l.get(i).start < to) arc(g, RingView.COLORS[l.get(i).type], minute(l.get(i).start, today, z), minute(to, today, z));
            }
            // En claro, lo que queda hasta el proximo limite u objetivo
            long exit = leaving(s, now), to = exit > 0 ? exit : s.complete ? 0 : s.mainAt;
            if (to > now) arc(g, RingView.COLORS[s.act] & 0xFFFFFF | 0x55000000, minute(now, today, z), minute(to, today, z));
        }
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.PNG, 100, o); // comprimida: suelta no cabe en un envio entre apps
        return new PhotoImageComplicationData.Builder(Icon.createWithData(o.toByteArray(), 0, o.size()), plain("Tu día en 24 horas")).setTapAction(open()).build();
    }

    /** Minuto de hoy, de 0 a 1440, en hora de reloj; antes o despues de hoy se queda en el borde. */
    private static float minute(long t, LocalDate today, ZoneId z) {
        java.time.ZonedDateTime d = Instant.ofEpochMilli(t).atZone(z);
        int c = d.toLocalDate().compareTo(today);
        return c < 0 ? 0 : c > 0 ? 1440 : d.getHour() * 60 + d.getMinute() + d.getSecond() / 60f;
    }

    private static void arc(Canvas g, int color, float from, float to) {
        if (to <= from) return;
        float k = SIZE / 454f, m = 227 * k, r = 205 * k;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(28 * k); p.setColor(color);
        g.drawArc(m - r, m - r, m + r, m + r, -90 + from / 4, Math.max(0.4f, (to - from) / 4), false, p);
    }
}
