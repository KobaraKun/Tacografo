package es.tacografo.descansos;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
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
        boolean in = BluetoothDevice.ACTION_ACL_CONNECTED.equals(i.getAction());
        if (!in && !BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(i.getAction()) || !on(c)) return;
        BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
        if (d == null) return;
        if (in) heard(c, name(d), System.currentTimeMillis()); else gone(c, name(d), System.currentTimeMillis());
    }

    /** Para probarlo sin un vehiculo delante; no es accesible desde otras apps. */
    public static class Prueba extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            String n = i.getStringExtra("nombre");
            if (!on(c) || n == null) return;
            // hace: segundos que lleva conectado
            if (i.getBooleanExtra("fuera", false)) gone(c, n, System.currentTimeMillis()); else heard(c, n, System.currentTimeMillis() - i.getIntExtra("hace", 0) * 1000L);
        }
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

    /** Lo que tarda en creerse que va en ese: al lado del de un compañero, el movil se engancha un momento al suyo. */
    private static final long WAIT = Engine.MIN, AGAIN = Engine.H;

    /** Cambiar sin preguntar, avisando; de entrada pregunta. */
    static boolean alone(Context c) { return Store.prefs(c).getBoolean("cocheSolo", false); }
    static void alone(Context c, boolean on) { Store.prefs(c).edit().putBoolean("cocheSolo", on).commit(); }

    private static void heard(Context c, String name, long at) {
        Dias d = Agenda.dias(c, Agenda.load(c));
        if (name.isEmpty() || d.heard(name, word(c), LocalDate.now()) == null) return;
        SharedPreferences p = Store.prefs(c);
        String old = p.getString("cocheVisto", "");
        // Un mismo aparato avisa dos veces al engancharse.
        if (old.endsWith("|" + name) && p.getLong("cocheFuera", 0) == 0 && !lasted(old, 0, at - WAIT)) return;
        SharedPreferences.Editor e = p.edit().putString("cocheVisto", at + "|" + name).putLong("cocheFuera", 0);
        if (lasted(old, p.getLong("cocheFuera", 0), at)) e.putString("cocheAntes", old);
        e.commit();
        apply(c);
        AlarmManager a = c.getSystemService(AlarmManager.class);
        a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at + WAIT + 1000, answer(c, 4, "mira"));
    }

    /** Se ha soltado: si no llego al minuto, como si no hubiera estado. */
    private static void gone(Context c, String name, long now) {
        SharedPreferences p = Store.prefs(c);
        String seen = p.getString("cocheVisto", "");
        if (!seen.endsWith("|" + name)) return;
        if (lasted(seen, 0, now)) p.edit().putLong("cocheFuera", now).commit();
        else p.edit().putString("cocheVisto", p.getString("cocheAntes", "")).putLong("cocheFuera", now).commit();
    }

    /** out: cuando se solto; 0 si sigue. */
    private static boolean lasted(String seen, long out, long now) {
        int i = seen.indexOf('|');
        return i > 0 && (out > 0 ? out : now) - Long.parseLong(seen.substring(0, i)) >= WAIT;
    }

    /** Al conectarse y al empezar la jornada: se puede subir al vehiculo antes o despues de marcarla. */
    static void apply(Context c) {
        SharedPreferences p = Store.prefs(c);
        String[] seen = p.getString("cocheVisto", "").split("\\|", 2);
        long now = System.currentTimeMillis();
        if (seen.length < 2 || !on(c) || !lasted(seen[0] + "|", 0, now)) return;
        long at = Long.parseLong(seen[0]);
        Turnos t = Agenda.load(c);
        Dias d = Agenda.dias(c, t);
        String plate = d.heard(seen[1], word(c), LocalDate.now());
        if (plate == null || plate.isEmpty()) return;
        Engine.Status s = Engine.compute(Store.real(c), now, ZoneId.systemDefault());
        boolean open = open(s);
        // Lo de ayer no vale para hoy.
        if (at < (open ? s.dayStart : now) - 3 * Engine.H) return;
        LocalDate day = t.day(Agenda.local(open ? s.dayStart : now));
        Turnos.Shift x = t.on(day);
        if (!open && (x == null || x.free)) return; // un dia libre no se apunta hasta que empiece a trabajar
        String known = d.known(day), mark = day + "|" + plate + "|" + at;
        if (Dias.same(known, plate)) { if (!p.getString("cochePregunta", "").isEmpty()) forget(c); return; }
        if (known.equals(Dias.NONE) || Dias.same(pending(c), plate)) return;
        if (known.isEmpty()) {
            boolean van = take(c, mark);
            tell(c, "Hoy llevas " + Picker.name(plate) + (van ? " · Furgón" : " · Camión"), "Por el Bluetooth. Si no es, toca para cambiarlo");
            return;
        }
        // Uno puesto a mano despues de engancharse manda.
        List<Dias.Use> l = d.uses(day);
        int from = l.get(l.size() - 1).from;
        String[] no = p.getString("cocheNo", "").split("\\|", 2);
        if (p.getString("cocheDuda", "").equals(mark) || l.size() > 1 && from != Dias.NO && Dias.minutes(day, Agenda.local(at)) <= from
                || no.length == 2 && Dias.same(no[1], plate) && Math.abs(now - Long.parseLong(no[0])) < AGAIN) return;
        p.edit().putString("cocheDuda", mark).commit();
        if (alone(c)) {
            String was = d.days() + "\n#" + (t.van(x == null ? new Turnos.Shift(day) : x) ? 1 : 0) + "|" + day;
            boolean van = take(c, mark);
            p.edit().putString("cocheDeshacer", was).putString("cocheUltimo", plate).commit();
            ask(c, "Ahora llevas " + Picker.name(plate) + (van ? " · Furgón" : " · Camión"), "Desde las " + Engine.clock(at) + ". Antes, " + Dias.letters(known), new Notification.Action.Builder(null, "Deshacer", answer(c, 3, "deshacer")).build());
            return;
        }
        p.edit().putString("cochePregunta", mark).commit();
        ask(c, "¿Has cambiado a " + Picker.name(plate) + "?", "Conectado desde las " + Engine.clock(at) + ". Ahora tienes " + Dias.letters(known),
                new Notification.Action.Builder(null, "Sí, he cambiado", answer(c, 1, "si")).build(), new Notification.Action.Builder(null, "No", answer(c, 2, "no")).build());
    }

    static boolean open(Engine.Status s) { return !s.empty && s.dayStart >= 0 && !(s.act == Engine.REST && s.elapsed >= 3 * Engine.H); }

    /** Lo apunta: el primero del dia o, con la jornada empezada, otro mas desde que se conecto. Dice si es furgon. */
    private static boolean take(Context c, String mark) {
        String[] m = mark.split("\\|");
        LocalDate day = LocalDate.parse(m[0]);
        long at = Long.parseLong(m[2]);
        Turnos t = Agenda.load(c);
        Dias d = Agenda.dias(c, t);
        Turnos.Shift x = t.on(day);
        boolean fresh = !d.has(m[1]), van = fresh ? d.known(day).isEmpty() && x != null && !x.free && t.van(x) : d.van(m[1]);
        if (fresh) { d.add(m[1], van); Agenda.save(c, d); }
        Engine.Status s = Engine.compute(Store.real(c), System.currentTimeMillis(), ZoneId.systemDefault());
        if (!d.known(day).isEmpty() && open(s) && at > s.dayStart) Agenda.change(c, day, m[1], van, at); else Agenda.choose(c, day, m[1], van);
        Alerts.schedule(c);
        return van;
    }

    /** La pregunta que esta sin contestar: la matricula; vacio si no hay. */
    static String pending(Context c) {
        String[] m = Store.prefs(c).getString("cochePregunta", "").split("\\|");
        if (m.length < 3) return "";
        if (System.currentTimeMillis() - Long.parseLong(m[2]) > 12 * Engine.H) { forget(c); return ""; }
        return m[1];
    }

    static void reply(Context c, boolean yes) {
        SharedPreferences p = Store.prefs(c);
        String mark = p.getString("cochePregunta", "");
        forget(c);
        if (mark.isEmpty()) return;
        if (yes) take(c, mark); else p.edit().putString("cocheNo", System.currentTimeMillis() + "|" + mark.split("\\|")[1]).commit();
    }

    private static void forget(Context c) {
        Store.prefs(c).edit().remove("cochePregunta").commit();
        Alerts.manager(c).cancel(ID);
    }

    private static void undo(Context c) {
        SharedPreferences p = Store.prefs(c);
        String s = p.getString("cocheDeshacer", "");
        int i = s.lastIndexOf('#');
        Alerts.manager(c).cancel(ID);
        if (i < 0) return;
        LocalDate day = LocalDate.parse(s.substring(i + 3));
        Turnos t = Agenda.load(c);
        Dias d = Agenda.dias(c, t);
        // Solo el vehiculo de ese dia: las horas extra o la nota pueden haber cambiado.
        d.set(day, Dias.parse(s.substring(0, i), "", new ArrayList<>(), t, ZoneId.systemDefault()).uses(day));
        p.edit().remove("cocheDeshacer").putString("cocheNo", System.currentTimeMillis() + "|" + p.getString("cocheUltimo", "")).commit();
        Agenda.save(c, d);
        if (t.drive(day, s.charAt(i + 1) == '1')) Agenda.save(c, t);
        Alerts.schedule(c);
    }

    /** Los botones del aviso y la espera del minuto; cerrado a otras apps. */
    public static class Respuesta extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            String a = String.valueOf(i.getAction());
            if (a.equals("mira")) apply(c); else if (a.equals("deshacer")) undo(c); else if (a.equals("si") || a.equals("no")) reply(c, a.equals("si"));
        }
    }

    private static PendingIntent answer(Context c, int n, String action) {
        return PendingIntent.getBroadcast(c, 110 + n, new Intent(c, Respuesta.class).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void ask(Context c, String title, String text, Notification.Action... actions) {
        Alerts.manager(c).createNotificationChannel(new NotificationChannel("vehiculo", "Cambio de vehículo", NotificationManager.IMPORTANCE_HIGH));
        Notification.Builder b = Alerts.base(c, "vehiculo").setContentTitle(title).setContentText(text).setAutoCancel(true).setTimeoutAfter(4 * Engine.H);
        for (Notification.Action a : actions) b.addAction(a);
        Alerts.manager(c).notify(ID, b.build());
    }

    private static void tell(Context c, String title, String text) {
        Notification.Builder b = Alerts.base(c, Alerts.CH_NOW).setContentTitle(title).setContentText(text).setAutoCancel(true).setTimeoutAfter(2 * Engine.H);
        Alerts.manager(c).notify(ID, b.build());
    }
}
