package es.tacografo.descansos;

import android.app.Activity;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Copia de seguridad: guardarla en Documentos, mandarla fuera del movil y recuperarla. */
final class Copias {
    static final int PICK = 5;
    private static final int ID = 13;
    private static final String FOLDER = "Documents/Descansos/";
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", CuadranteActivity.ES), LONG = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM, 'a las' HH:mm", CuadranteActivity.ES);
    private static final String[] EVERY = {"Nunca", "Cada mes", "Cada 3 meses"};
    private static final int[] DAYS = {0, 30, 91};

    /** Una copia abierta desde otra app, a la espera de que salga la pantalla principal. */
    static String pending;
    /** La ultima vez, «Mis archivos» no devolvio nada que se pudiera leer. */
    private static boolean plain;

    private static SharedPreferences alarm(Context c) { return c.getSharedPreferences("alarma", Context.MODE_PRIVATE); }
    private static void toast(Context c, String s) { Toast.makeText(c, s, Toast.LENGTH_LONG).show(); }
    private static int every(Context c) { int n = Store.prefs(c).getInt("copiaCada", 1); return n >= 0 && n < DAYS.length ? n : 1; }

    static void show(Activity a) {
        long last = Store.prefs(a).getLong("copiaUltima", 0);
        new Ventana(a).setTitle("Copia de seguridad").setMessage("Jornadas, turnos, horas, vehículos y ajustes, en un archivo.")
                .setRows(new String[][]{{"Última copia", last == 0 ? "Ninguna" : DAY.format(Instant.ofEpochMilli(last).atZone(ZoneId.systemDefault())).replace(".", ""), ""}, {"Se hace sola", EVERY[every(a)]}}, (d, i) ->
                        new Ventana(a).setTitle("¿Cada cuánto se hace sola?").setSingleChoiceItems(EVERY, every(a), (e, w) -> { Store.prefs(a).edit().putInt("copiaCada", w).commit(); show(a); })
                                .setNegativeButton("Cancelar", null).show())
                .setPositiveButton("Guardar copia", (d, w) -> save(a)).setNeutralButton("Recuperar", (d, w) -> pick(a)).show();
    }

    private static String text(Context c) { return Copia.write(Store.prefs(c).getAll(), alarm(c).getAll(), LocalDateTime.now(), "1." + Update.current(c)); }
    /** Con la version, para saber de cual es sin abrirla. */
    private static String name(Context c) { return "Descansos copia " + LocalDate.now() + " v1." + Update.current(c) + ".txt"; }

    private static void save(Activity a) {
        String s = text(a), name = name(a);
        boolean kept = keep(a, name, s);
        Store.prefs(a).edit().putLong("copiaUltima", System.currentTimeMillis()).commit();
        Alerts.manager(a).cancel(ID);
        saved(a, kept);
    }

    /** Ya esta en Documentos: falta sacarla del movil. */
    static void saved(Activity a, boolean kept) {
        String s = text(a), name = name(a);
        new Ventana(a).setTitle(kept ? "Copia guardada" : "Copia hecha")
                .setMessage((kept ? "Está en Mis archivos, en Documentos › Descansos.\n\nSi el móvil se rompe o se pierde, esa copia se va con él. " : "No se ha podido guardar en Documentos. ")
                        + "Mándala también fuera: a OneDrive, a tu correo o a tu propio WhatsApp.")
                .setPositiveButton("Mandarla fuera", (d, w) -> send(a, name, s)).setNegativeButton("Listo", null).show();
    }

    /** En Documentos, donde sigue aunque se quite la app. La del mismo dia se cambia por la nueva. */
    private static boolean keep(Context c, String name, String s) {
        if (Build.VERSION.SDK_INT < 29) return false;
        ContentResolver r = c.getContentResolver();
        Uri all = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), u = null;
        try {
            try (Cursor q = r.query(all, new String[]{MediaStore.MediaColumns._ID}, MediaStore.MediaColumns.DISPLAY_NAME + "=? AND " + MediaStore.MediaColumns.RELATIVE_PATH + "=?", new String[]{name, FOLDER}, null)) {
                if (q != null && q.moveToFirst()) u = ContentUris.withAppendedId(all, q.getLong(0));
            }
            if (u == null) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                v.put(MediaStore.MediaColumns.MIME_TYPE, "text/plain");
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, FOLDER);
                u = r.insert(all, v);
            }
            try (OutputStream o = r.openOutputStream(u, "wt")) { o.write(s.getBytes(StandardCharsets.UTF_8)); }
            return true;
        } catch (IOException | RuntimeException e) { android.util.Log.w("Descansos", "Copia", e); return false; }
    }

    private static void send(Activity a, String name, String s) {
        try {
            File dir = new File(a.getCacheDir(), "hoja"), f = new File(dir, name);
            dir.mkdirs();
            try (FileOutputStream o = new FileOutputStream(f)) { o.write(s.getBytes(StandardCharsets.UTF_8)); }
            Uri u = FileProvider.getUriForFile(a, a.getPackageName() + ".archivos", f);
            Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.setClipData(android.content.ClipData.newRawUri("Copia", u));
            a.startActivity(Intent.createChooser(i, "Mandar la copia").putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, new ComponentName[]{new ComponentName(a, CuadranteActivity.class)}));
        } catch (IOException | RuntimeException e) { toast(a, "No se ha podido mandar"); }
    }

    /** Con «Mis archivos» de Samsung, si esta; si no, o si no devolvio nada util, con el selector de Android. */
    static void pick(Activity a) {
        Intent mine = new Intent("com.sec.android.app.myfiles.PICK_DATA").putExtra("CONTENT_TYPE", "*/*").addCategory(Intent.CATEGORY_DEFAULT),
                any = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
        for (Intent i : plain ? new Intent[]{any} : new Intent[]{mine, any}) try { a.startActivityForResult(i, PICK); return; } catch (RuntimeException ignored) { }
        toast(a, "No se pueden abrir archivos en este móvil");
    }

    static void picked(Activity a, Uri u) {
        String s = FamiliaActivity.text(a, u);
        if (s == null && !plain) { plain = true; toast(a, "No se ha podido abrir. Elígela otra vez aquí"); pick(a); return; }
        offer(a, s == null ? "" : s);
    }

    /** Dice lo que lleva antes de cambiar nada. */
    static void offer(Activity a, String s) {
        Copia c = Copia.read(s);
        String no = c == null ? "Ese archivo no es una copia de Descansos." : c.newer ? "Está hecha con una versión más nueva de Descansos. Actualiza la app y vuelve a probar."
                : c.broken || c.main.isEmpty() ? "Está dañada o le falta un trozo. Prueba con otra." : null;
        if (no != null) { new Ventana(a).setTitle("No se puede recuperar").setMessage(no).setPositiveButton("Otra copia", (d, w) -> pick(a)).setNegativeButton("Cerrar", null).show(); return; }
        Turnos t = Turnos.parse(c.text("turnos"), c.text("servicios"));
        TreeSet<LocalDate> days = new TreeSet<>();
        for (Engine.Ev e : Engine.decode(c.text("s"))) if (e.type != Engine.UNKNOWN) days.add(Agenda.local(e.start).toLocalDate());
        int cars = 0;
        for (String x : c.text("vehiculos").split("\n")) if (!x.isEmpty() && !x.endsWith("|2")) cars++;
        new Ventana(a).setTitle("¿Recuperar esta copia?")
                .setMessage((c.when == null ? "" : "Es del " + LONG.format(c.when) + (c.app.isEmpty() ? "" : ", hecha con la versión " + c.app) + ".\n\n") + "Lleva " + days.size() + (days.size() == 1 ? " día" : " días") + " de jornadas" + (cars > 0 ? ", " : " y ") + t.days.size() + " de turnos"
                        + (cars > 0 ? " y " + cars + (cars == 1 ? " vehículo tuyo" : " vehículos tuyos") : "") + ".\n\nCambia lo que hay ahora en la app.")
                .setPositiveButton("Recuperar", (d, w) -> restore(a, c)).setNegativeButton("Cancelar", null).show();
    }

    private static void put(SharedPreferences.Editor e, List<String> keys, Map<String, Object> all) {
        for (String k : keys) {
            Object v = all.get(k);
            if (v == null) e.remove(k);
            else if (v instanceof String) e.putString(k, (String) v);
            else if (v instanceof Long) e.putLong(k, (Long) v);
            else if (v instanceof Integer) e.putInt(k, (Integer) v);
            else e.putBoolean(k, (Boolean) v);
        }
    }

    private static void restore(Activity a, Copia c) {
        List<Engine.Ev> l;
        // Antes de tocar nada: lo que habia, por si se elige la que no era, y que las jornadas se puedan leer.
        try { l = Engine.decode(c.text("s")); } catch (RuntimeException e) { toast(a, "Esa copia está dañada"); return; }
        if (!Store.real(a).isEmpty() || !Agenda.load(a).days.isEmpty()) keep(a, "Descansos antes de recuperar.txt", text(a));
        if (Store.testing(a)) Store.setTesting(a, false);
        SharedPreferences.Editor e = Store.prefs(a).edit(), r = alarm(a).edit();
        put(e, Copia.MAIN, c.main);
        for (String k : new String[]{"familia", "familiaDe", "familiaCuando", "modoActual", "preguntado", "avisado", "cocheVisto", "cochePuesto", "cocheDuda", "cochePregunta", "cocheNo", "cocheAntes", "cocheFuera", "cocheDeshacer", "cocheUltimo", "quitada", "nowSuya"}) e.remove(k);
        e.commit();
        put(r, Copia.ALARM, c.alarm);
        r.commit();
        Store.save(a, l); // avisos y reloj
        Agenda.save(a, Agenda.load(a));
        Agenda.refresh(a);
        Sync.settings(a);
        toast(a, "Copia recuperada");
        a.finish();
        a.startActivity(new Intent(a, HoyActivity.class));
    }

    /** Cuando la ultima ya es vieja se hace otra sola, nunca conduciendo, y se avisa sin sonido para mandarla fuera.
     *  Si no se puede guardar, el aviso es para hacerla a mano; como mucho uno por semana. */
    static void check(Context c) {
        SharedPreferences p = Store.prefs(c);
        long now = System.currentTimeMillis(), last = p.getLong("copiaUltima", 0), day = 24 * Engine.H;
        int days = DAYS[every(c)];
        List<Engine.Ev> l = Store.real(c);
        // Sin ninguna, la primera llega cuando ya hay algo que perder.
        if (days == 0 || p.getBoolean("familia", false) || l.isEmpty() || now - (last == 0 ? l.get(0).start : last) < (last == 0 ? 7 : days) * day) return;
        Engine.Status s = Engine.compute(l, now, ZoneId.systemDefault());
        if (!s.empty && s.act == Engine.DRIVE) return;
        if (keep(c, name(c), text(c))) {
            p.edit().putLong("copiaUltima", now).commit();
            tell(c, "Copia de seguridad hecha", "Toca para mandarla también fuera del móvil", "copiaFuera");
        } else if (now - p.getLong("copiaAviso", 0) >= 7 * day) {
            p.edit().putLong("copiaAviso", now).commit();
            tell(c, "Copia de seguridad pendiente", "Toca para hacerla. Se tarda un momento.", "copia");
        }
    }

    private static void tell(Context c, String title, String text, String extra) {
        Alerts.manager(c).notify(ID, Alerts.base(c, Alerts.CH_NOW).setContentTitle(title).setContentText(text)
                .setContentIntent(android.app.PendingIntent.getActivity(c, 53, new Intent(c, HoyActivity.class).putExtra(extra, true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE)).setAutoCancel(true).build());
    }

    private Copias() { }
}
