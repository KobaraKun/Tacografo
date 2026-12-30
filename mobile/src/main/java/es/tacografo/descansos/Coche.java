package es.tacografo.descansos;

import android.Manifest;
import android.app.Notification;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Al conectarse el movil al Bluetooth del vehiculo, saca la matricula del nombre que le puso el conductor y la apunta en el dia.
 *  Va exportado porque el Bluetooth de Android no es el sistema: solo se atiende a su aviso, que nadie mas puede mandar. */
public class Coche extends BroadcastReceiver {
    private static final int ID = 11;

    @SuppressWarnings("deprecation") @Override public void onReceive(Context c, Intent i) {
        if (!BluetoothDevice.ACTION_ACL_CONNECTED.equals(i.getAction()) || !on(c)) return;
        BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
        if (d != null) heard(c, name(d));
    }

    /** Para probarlo sin un vehiculo delante; no es accesible desde otras apps. */
    public static class Prueba extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) { if (on(c) && i.getStringExtra("nombre") != null) heard(c, i.getStringExtra("nombre")); }
    }

    static boolean allowed(Context c) { return Build.VERSION.SDK_INT < 31 || c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED; }
    static boolean on(Context c) { return Store.prefs(c).getBoolean("coche", false) && allowed(c); }
    static void set(Context c, boolean on) { Store.prefs(c).edit().putBoolean("coche", on).commit(); }
    static String word(Context c) { return Store.prefs(c).getString("cochePalabra", ""); }
    static void word(Context c, String s) { Store.prefs(c).edit().putString("cochePalabra", s.trim()).commit(); }

    /** El nombre que le ha puesto el conductor; de fabrica pueden llamarse todos igual. */
    private static String name(BluetoothDevice d) {
        try {
            String s = Build.VERSION.SDK_INT >= 30 ? d.getAlias() : null;
            if (s == null) s = d.getName();
            return s == null ? "" : s;
        } catch (SecurityException e) { return ""; }
    }

    /** Los nombres de los Bluetooth guardados en el movil. */
    static List<String> saved(Context c) {
        List<String> l = new ArrayList<>();
        try {
            BluetoothManager m = c.getSystemService(BluetoothManager.class);
            BluetoothAdapter a = m == null ? null : m.getAdapter();
            if (a != null && allowed(c)) for (BluetoothDevice d : a.getBondedDevices()) if (!name(d).isEmpty()) l.add(name(d));
        } catch (SecurityException ignored) { }
        java.util.Collections.sort(l);
        return l;
    }

    private static void heard(Context c, String name) {
        if (name.isEmpty()) return;
        Store.prefs(c).edit().putString("cocheVisto", System.currentTimeMillis() + "|" + name).commit();
        apply(c);
    }

    /** Al conectarse y al empezar la jornada: se puede subir al vehiculo antes o despues de marcarla. */
    static void apply(Context c) {
        SharedPreferences p = Store.prefs(c);
        String[] seen = p.getString("cocheVisto", "").split("\\|", 2);
        if (seen.length < 2 || !on(c)) return;
        long now = System.currentTimeMillis(), at = Long.parseLong(seen[0]);
        Turnos t = Agenda.load(c);
        Dias d = Agenda.dias(c, t);
        String plate = d.heard(seen[1], word(c), LocalDate.now());
        if (plate == null || plate.isEmpty()) return;
        Engine.Status s = Engine.compute(Store.real(c), now, ZoneId.systemDefault());
        boolean open = !s.empty && s.dayStart >= 0 && !(s.act == Engine.REST && s.elapsed >= 3 * Engine.H);
        // Lo de ayer no vale para hoy.
        if (at < (open ? s.dayStart : now) - 3 * Engine.H) return;
        LocalDate day = t.day(Agenda.local(open ? s.dayStart : now));
        Turnos.Shift x = t.on(day);
        if (!open && (x == null || x.free)) return; // un dia libre no se apunta hasta que empiece a trabajar
        String known = d.known(day), mark = day + "|" + plate;
        if (Dias.same(known, plate) || known.equals(Dias.NONE)) return;
        boolean fresh = !d.has(plate), van = fresh ? x != null && !x.free && t.van(x) : d.van(plate);
        boolean mine = p.getString("cochePuesto", "").equals(day + "|" + known);
        if (known.isEmpty() || mine && d.van(known) == van) {
            if (fresh) { d.add(plate, van); Agenda.save(c, d); }
            p.edit().putString("cochePuesto", mark).commit();
            Agenda.choose(c, day, plate, van);
            tell(c, "Hoy llevas " + Picker.name(plate) + (van ? " · Furgón" : " · Camión"), "Por el Bluetooth. Si no es, toca para cambiarlo");
            Alerts.schedule(c);
        } else if (!p.getString("cocheDuda", "").equals(mark)) {
            // Cambiar de camion a furgon cambia las cuentas de todo el dia: eso lo decide el conductor.
            p.edit().putString("cocheDuda", mark).commit();
            tell(c, "¿Cambias a " + Picker.name(plate) + "?", "Hoy tienes apuntado " + Picker.name(known) + ". Toca para cambiarlo");
        }
    }

    private static void tell(Context c, String title, String text) {
        Notification.Builder b = Alerts.base(c, Alerts.CH_NOW).setContentTitle(title).setContentText(text).setAutoCancel(true).setTimeoutAfter(2 * Engine.H);
        Alerts.manager(c).notify(ID, b.build());
    }
}
