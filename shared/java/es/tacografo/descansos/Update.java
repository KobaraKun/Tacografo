package es.tacografo.descansos;

import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.List;
import java.util.function.Consumer;

/** Se actualiza sola desde el repositorio publico de descargas. Android exige que la firma sea la misma. */
public class Update extends JobService {
    private static final String BASE = "https://raw.githubusercontent.com/KobaraKun/Tacografo-descargas/main/";
    private static final long EVERY = 6 * Engine.H;
    private static volatile boolean busy;

    /** Resultado de una comprobacion. */
    static final int NONE = 0, STARTED = 1, NEEDS_PERMISSION = 2, WAIT_DRIVING = 3, FAILED = 4;

    @Override public boolean onStartJob(JobParameters p) {
        run(this, false, r -> jobFinished(p, false));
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

    /** Comprueba y, si toca, descarga e instala. El resultado llega en el hilo principal. */
    static void run(Context ctx, boolean manual, Consumer<Integer> done) {
        Context c = ctx.getApplicationContext();
        Handler h = new Handler(Looper.getMainLooper());
        if (busy) { h.post(() -> done.accept(manual ? STARTED : NONE)); return; }
        busy = true;
        new Thread(() -> {
            int r;
            try { r = work(c, manual); } catch (Exception e) { r = FAILED; }
            busy = false;
            int res = r;
            h.post(() -> done.accept(res));
        }).start();
    }

    private static int work(Context c, boolean manual) throws IOException {
        if (latest() <= current(c)) return NONE;
        // Instalar cierra la app un momento: nunca mientras se conduce.
        Engine.Status s = Engine.compute(Store.load(c), System.currentTimeMillis(), ZoneId.systemDefault());
        if (!s.empty && s.act == Engine.DRIVE) return WAIT_DRIVING;
        if (!c.getPackageManager().canRequestPackageInstalls()) {
            if (!manual) Alerts.update(c, "Hay una versión nueva", "Abre Descansos para permitir las actualizaciones", null);
            return NEEDS_PERMISSION;
        }
        install(c);
        return STARTED;
    }

    private static HttpURLConnection open(String file) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(BASE + file).openConnection();
        h.setConnectTimeout(20_000); h.setReadTimeout(60_000); h.setUseCaches(false);
        if (h.getResponseCode() != 200) { h.disconnect(); throw new IOException("HTTP " + h.getResponseCode()); }
        return h;
    }

    private static int latest() throws IOException {
        HttpURLConnection h = open("version.txt");
        try (InputStream in = h.getInputStream()) {
            byte[] b = new byte[16];
            int n = in.read(b);
            return Integer.parseInt(new String(b, 0, Math.max(0, n), StandardCharsets.UTF_8).trim());
        } catch (NumberFormatException e) { throw new IOException(e); }
        finally { h.disconnect(); }
    }

    private static void install(Context c) throws IOException {
        boolean watch = c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_WATCH);
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(c.getPackageName());
        if (Build.VERSION.SDK_INT >= 31) p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        int id = pi.createSession(p);
        HttpURLConnection h = null;
        try (PackageInstaller.Session s = pi.openSession(id)) {
            h = open(watch ? "descansos-reloj.apk" : "descansos-movil.apk");
            long size = h.getContentLengthLong(), got = 0;
            try (InputStream in = h.getInputStream(); OutputStream out = s.openWrite("apk", 0, size > 0 ? size : -1)) {
                byte[] b = new byte[32_768];
                for (int n; (n = in.read(b)) > 0; got += n) out.write(b, 0, n);
                s.fsync(out);
            }
            if (size > 0 && got != size) throw new IOException("Descarga incompleta");
            Intent i = new Intent(c, Result.class);
            s.commit(PendingIntent.getBroadcast(c, 9, i, PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
        } catch (IOException | RuntimeException e) {
            try { pi.abandonSession(id); } catch (RuntimeException ignored) { }
            throw e;
        } finally { if (h != null) h.disconnect(); }
    }

    /** Pantalla de Android para dejar que esta app instale sus versiones. false si el aparato no la tiene. */
    static boolean askPermission(Context c) {
        try {
            c.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName())));
            return true;
        } catch (RuntimeException e) { return false; }
    }

    public static class Result extends BroadcastReceiver {
        @SuppressWarnings("deprecation")
        @Override public void onReceive(Context c, Intent i) {
            int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (st == PackageInstaller.STATUS_SUCCESS) return;
            if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (ask == null) return;
                Alerts.update(c, "Versión nueva lista", "Toca para instalarla", ask);
                try { c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { }
            } else Alerts.update(c, "No se ha podido actualizar", "Se volverá a intentar más tarde", null);
        }
    }
}
