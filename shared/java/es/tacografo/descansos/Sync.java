package es.tacografo.descansos;

import android.content.Context;
import com.google.android.gms.wearable.DataEvent;
import com.google.android.gms.wearable.DataEventBuffer;
import com.google.android.gms.wearable.DataItem;
import com.google.android.gms.wearable.DataMap;
import com.google.android.gms.wearable.DataMapItem;
import com.google.android.gms.wearable.MessageEvent;
import com.google.android.gms.wearable.Node;
import com.google.android.gms.wearable.PutDataMapRequest;
import com.google.android.gms.wearable.Wearable;
import com.google.android.gms.wearable.WearableListenerService;

/** Sincroniza movil y reloj por la capa de datos de Wear OS. Sin conexion, cada uno sigue solo. */
public class Sync extends WearableListenerService {
    static final String PATH = "/estado", SETTINGS = "/estado/ajustes", STOP = "/estado/parar", SNOOZE = "/estado/posponer", TEST = "/estado/probar";

    /** El aspecto del reloj, que se elige en el movil. */
    private static final String[] LOOK = {"estiloReloj", "estiloCamion", "estiloFurgon"};

    static void push(Context c) {
        if (Store.version(c) == 0) return;
        PutDataMapRequest r = PutDataMapRequest.create(PATH);
        r.getDataMap().putString("s", Store.raw(c));
        r.getDataMap().putLong("v", Store.version(c));
        r.setUrgent();
        Wearable.getDataClient(c.getApplicationContext()).putDataItem(r.asPutDataRequest());
    }

    /** El movil manda en los ajustes: descanso largo, compensados y como es la alarma. */
    static void settings(Context c) {
        if (Ring.watch(c)) return;
        PutDataMapRequest r = PutDataMapRequest.create(SETTINGS);
        DataMap m = r.getDataMap();
        android.content.SharedPreferences p = Store.prefs(c), a = c.getSharedPreferences("alarma", MODE_PRIVATE);
        m.putLong("callado", p.getLong("callado", -1));
        m.putString("compensados", p.getString("compensados", ""));
        m.putLong("salida", p.getLong("salida", 0));
        m.putLong("salidaPuesta", p.getLong("salidaPuesta", 0));
        m.putString("salidaRuta", p.getString("salidaRuta", ""));
        m.putString("salidas", p.getString("salidas", ""));
        m.putString("llevas", p.getString("llevas", ""));
        for (String k : LOOK) m.putInt(k, p.getInt(k, 0));
        for (String k : new String[]{"segundos", "cada", "veces"}) if (a.contains(k)) m.putInt(k, a.getInt(k, 0));
        r.setUrgent();
        Wearable.getDataClient(c.getApplicationContext()).putDataItem(r.asPutDataRequest());
    }

    private static void readSettings(Context c, DataMap m) {
        if (!Ring.watch(c)) return;
        android.content.SharedPreferences p = Store.prefs(c);
        boolean quiet = m.getLong("callado") != p.getLong("callado", -1);
        p.edit().putLong("callado", m.getLong("callado")).putString("compensados", m.getString("compensados"))
                .putLong("salida", m.getLong("salida")).putLong("salidaPuesta", m.getLong("salidaPuesta")).putString("salidaRuta", m.getString("salidaRuta"))
                .putString("salidas", m.getString("salidas", "")).putString("llevas", m.getString("llevas", "")).commit();
        android.content.SharedPreferences.Editor look = p.edit();
        for (String k : LOOK) look.putInt(k, m.containsKey(k) ? m.getInt(k) : 0);
        look.commit();
        android.content.SharedPreferences.Editor a = c.getSharedPreferences("alarma", MODE_PRIVATE).edit();
        for (String k : new String[]{"segundos", "cada", "veces"}) if (m.containsKey(k)) a.putInt(k, m.getInt(k));
        a.commit();
        if (quiet) Alerts.hush(c);
        Alerts.schedule(c);
    }

    /** Si se para o se pospone en uno, tambien en el otro. */
    static void stop(Context c, Runnable end) { tell(c, STOP, "", end); }
    static void snooze(Context c, String t, String x, int left, Runnable end) { tell(c, SNOOZE, left + "\n" + t + "\n" + x, end); }

    /** Al probar la alarma en el movil, vibra tambien el reloj. */
    static void test(Context c, String t, String x, int left) { tell(c, TEST, left + "\n" + t + "\n" + x, () -> { }); }

    private static void tell(Context ctx, String path, String text, Runnable end) {
        Context c = ctx.getApplicationContext();
        byte[] b = text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Wearable.getNodeClient(c).getConnectedNodes().addOnCompleteListener(t -> {
            if (t.isSuccessful()) for (Node n : t.getResult()) Wearable.getMessageClient(c).sendMessage(n.getId(), path, b);
            end.run();
        });
    }

    @Override public void onMessageReceived(MessageEvent e) {
        if (STOP.equals(e.getPath())) Alerts.hush(this);
        boolean test = TEST.equals(e.getPath()) && Ring.watch(this);
        if (SNOOZE.equals(e.getPath()) && Ring.on || test) {
            String[] p = new String(e.getData(), java.nio.charset.StandardCharsets.UTF_8).split("\n", 3);
            if (p.length == 3 && test) Alerts.soon(this, p[1], p[2], Integer.parseInt(p[0]));
            else if (p.length == 3) Alerts.snooze(this, p[1], p[2], Integer.parseInt(p[0]));
        }
    }

    /** Al abrir la app: recoge lo del otro dispositivo y, despues, envia lo propio. */
    static void pull(Context ctx) {
        Context c = ctx.getApplicationContext();
        Wearable.getDataClient(c).getDataItems().addOnSuccessListener(items -> {
            for (DataItem i : items) read(c, i);
            items.release();
            push(c);
            settings(c);
        });
    }

    private static void read(Context c, DataItem i) {
        DataMap m = DataMapItem.fromDataItem(i).getDataMap();
        if (SETTINGS.equals(i.getUri().getPath())) readSettings(c, m);
        if (!PATH.equals(i.getUri().getPath())) return;
        Store.acceptRemote(c, m.getString("s"), m.getLong("v"));
    }

    @Override public void onDataChanged(DataEventBuffer events) {
        for (DataEvent e : events) if (e.getType() == DataEvent.TYPE_CHANGED) read(this, e.getDataItem());
    }
}
