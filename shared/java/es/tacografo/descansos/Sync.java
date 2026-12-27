package es.tacografo.descansos;

import android.content.Context;
import com.google.android.gms.wearable.DataEvent;
import com.google.android.gms.wearable.DataEventBuffer;
import com.google.android.gms.wearable.DataItem;
import com.google.android.gms.wearable.DataMap;
import com.google.android.gms.wearable.DataMapItem;
import com.google.android.gms.wearable.PutDataMapRequest;
import com.google.android.gms.wearable.Wearable;
import com.google.android.gms.wearable.WearableListenerService;

/** Sincroniza movil y reloj por la capa de datos de Wear OS. Sin conexion, cada uno sigue solo. */
public class Sync extends WearableListenerService {
    static final String PATH = "/estado";

    static void push(Context c) {
        if (Store.version(c) == 0) return;
        PutDataMapRequest r = PutDataMapRequest.create(PATH);
        r.getDataMap().putString("s", Store.raw(c));
        r.getDataMap().putLong("v", Store.version(c));
        r.setUrgent();
        Wearable.getDataClient(c.getApplicationContext()).putDataItem(r.asPutDataRequest());
    }

    /** Al abrir la app: recoge lo del otro dispositivo y, despues, envia lo propio. */
    static void pull(Context ctx) {
        Context c = ctx.getApplicationContext();
        Wearable.getDataClient(c).getDataItems().addOnSuccessListener(items -> {
            for (DataItem i : items) read(c, i);
            items.release();
            push(c);
        });
    }

    private static void read(Context c, DataItem i) {
        if (!PATH.equals(i.getUri().getPath())) return;
        DataMap m = DataMapItem.fromDataItem(i).getDataMap();
        Store.acceptRemote(c, m.getString("s"), m.getLong("v"));
    }

    @Override public void onDataChanged(DataEventBuffer events) {
        for (DataEvent e : events) if (e.getType() == DataEvent.TYPE_CHANGED) read(this, e.getDataItem());
    }
}
