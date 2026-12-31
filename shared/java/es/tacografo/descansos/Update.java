package es.tacografo.descansos;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.List;
import java.util.function.Consumer;

/** Avisa de versiones nuevas (ultima release publica de GitHub) y las instala solo si el usuario lo pide. */
public class Update extends JobService {
    private static final String BASE = "https://github.com/KobaraKun/Tacografo/releases/latest/download/";
    private static final long EVERY = 6 * Engine.H;
    private static volatile boolean busy;
    /** Por que fallo la ultima vez, para decirselo al conductor. */
    static volatile String why = "";
    /** Tanto por ciento descargado. */
    static volatile int progress;

    /** Resultado de una comprobacion. */
    static final int NONE = 0, STARTED = 1, NEEDS_PERMISSION = 2, WAIT_DRIVING = 3, FAILED = 4, AVAILABLE = 5;

    @Override public boolean onStartJob(JobParameters p) {
        run(this, false, false, r -> {
            if (r == AVAILABLE) Alerts.update(this, "Hay una versión nueva", "Toca para actualizar Descansos", null);
            jobFinished(p, false);
        });
        return true;
    }
    @Override public boolean onStopJob(JobParameters p) { return false; }

    static void plan(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js.getPendingJob(7) != null) return;
        js.schedule(new JobInfo.Builder(7, new ComponentName(c, Update.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(EVERY).setPersisted(true).build());
    }

    static int current(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; }
        catch (PackageManager.NameNotFoundException e) { throw new IllegalStateException(e); }
    }

    /** Comprueba si hay version nueva; con install la descarga y pide a Android que la instale. El resultado llega en el hilo principal. */
    static void run(Context ctx, boolean install, boolean asked, Consumer<Integer> done) {
        Context c = ctx.getApplicationContext();
        Handler h = new Handler(Looper.getMainLooper());
        if (busy) { h.post(() -> done.accept(install ? STARTED : NONE)); return; }
        busy = true;
        new Thread(() -> {
            int r;
            try { r = work(c, install, asked); } catch (Exception e) { r = FAILED; why = reason(e); android.util.Log.w("Descansos", "Actualizar", e); }
            try { if (!install) Esfera.online(c); } catch (Exception e) { android.util.Log.w("Descansos", "Festivos", e); }
            busy = false;
            int res = r;
            h.post(() -> done.accept(res));
        }).start();
    }

    private static int work(Context c, boolean install, boolean asked) throws IOException {
        // El movil de la familia solo se entera de las versiones que cambian algo de lo que ve.
        boolean family = !install && Store.prefs(c).getBoolean("familia", false);
        if (Update.<Integer>retry(() -> latest(family ? "familia.txt" : "version.txt")) <= current(c)) return NONE;
        // Conduciendo no se ofrece sola; si lo pide el usuario, si.
        Engine.Status s = Engine.compute(Store.real(c), System.currentTimeMillis(), ZoneId.systemDefault());
        if (!asked && !s.empty && s.act == Engine.DRIVE) return WAIT_DRIVING;
        if (!install) return AVAILABLE;
        if (!c.getPackageManager().canRequestPackageInstalls()) return NEEDS_PERMISSION;
        Installer.install(c);
        return STARTED;
    }

    /** Un fallo que no se arregla repitiendo. */
    static final class Stop extends IOException { Stop(String s) { super(s); } }

    static String reason(Exception e) {
        String m = "" + e.getMessage();
        if (e instanceof Stop) return m;
        if (m.contains("ENOSPC") || m.contains("No space")) return "No queda espacio. Borra algo y vuelve a intentarlo.";
        if (e instanceof java.net.UnknownHostException || e instanceof java.net.ConnectException || e instanceof java.net.NoRouteToHostException) return "No hay conexión a internet.";
        if (e instanceof java.net.SocketTimeoutException) return "La conexión va muy lenta. Prueba con wifi.";
        if (m.startsWith("HTTP ")) return "GitHub no responde (" + m + "). Prueba dentro de un rato.";
        if (e instanceof IOException) return "Se ha cortado la descarga. Prueba con wifi.";
        return "Ha fallado algo (" + e.getClass().getSimpleName() + ").";
    }

    interface Job<T> { T run() throws IOException; }

    /** Hasta tres intentos: en ruta la conexion se corta a menudo. */
    static <T> T retry(Job<T> j) throws IOException {
        for (int i = 1; ; i++) {
            try { return j.run(); }
            catch (IOException e) {
                if (i == 3 || e instanceof Stop || reason(e).startsWith("No queda")) throw e;
                try { Thread.sleep(i * 3000L); } catch (InterruptedException x) { throw e; }
            }
        }
    }

    static HttpURLConnection open(String file) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(BASE + file).openConnection();
        h.setConnectTimeout(20_000); h.setReadTimeout(60_000); h.setUseCaches(false);
        if (h.getResponseCode() != 200) { h.disconnect(); throw new IOException("HTTP " + h.getResponseCode()); }
        return h;
    }

    private static int latest(String file) throws IOException {
        HttpURLConnection h = open(file);
        try (InputStream in = h.getInputStream()) {
            byte[] b = new byte[16];
            int n = in.read(b);
            return Integer.parseInt(new String(b, 0, Math.max(0, n), StandardCharsets.UTF_8).trim());
        } catch (NumberFormatException e) { throw new IOException(e); }
        finally { h.disconnect(); }
    }

    /** Pantalla de Android para dejar que esta app instale sus versiones. false si el aparato no la tiene. */
    static boolean askPermission(Context c) {
        try {
            c.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName())));
            return true;
        } catch (RuntimeException e) { return false; }
    }
}
