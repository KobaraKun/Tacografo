package es.tacografo.descansos;

import android.Manifest;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Baja el APK, comprueba su firma y se lo da a Android, que pide confirmacion.
 *  Abrir el archivo con el instalador del movil quitaba en cada version el permiso de la alarma a pantalla completa. */
final class Installer {
    static void install(Context c) throws IOException {
        File f = Signed.download(c, "descansos-movil.apk", c.getPackageName());
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(c.getPackageName());
        // Se queda como lo tenga el conductor: si lo ha quitado el, no se vuelve a poner.
        if (Build.VERSION.SDK_INT >= 34 && c.getSystemService(NotificationManager.class).canUseFullScreenIntent())
            p.setPermissionState(Manifest.permission.USE_FULL_SCREEN_INTENT, PackageInstaller.SessionParams.PERMISSION_STATE_GRANTED);
        int id = pi.createSession(p);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = new FileInputStream(f); OutputStream out = s.openWrite("apk", 0, f.length())) {
                byte[] b = new byte[65_536];
                for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                s.fsync(out);
            }
            s.commit(PendingIntent.getBroadcast(c, 9, new Intent(c, Result.class), PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
        } catch (IOException | RuntimeException e) {
            try { pi.abandonSession(id); } catch (RuntimeException ignored) { }
            throw e;
        } finally { f.delete(); }
    }

    public static class Result extends BroadcastReceiver {
        @SuppressWarnings("deprecation")
        @Override public void onReceive(Context c, Intent i) {
            int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (ask == null) return;
                Alerts.update(c, "Versión nueva lista", "Toca para instalarla", ask);
                try { c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { }
            } else if (st == PackageInstaller.STATUS_FAILURE_ABORTED) Alerts.updated(c);
            else if (st != PackageInstaller.STATUS_SUCCESS) Alerts.update(c, "No se ha podido actualizar",
                    st == PackageInstaller.STATUS_FAILURE_STORAGE ? "No queda espacio en el móvil"
                            : st == PackageInstaller.STATUS_FAILURE_BLOCKED ? "El móvil no deja instalarla. Mira si está puesto el Bloqueador automático."
                            : "Fallo " + st + ". Abre Descansos y prueba otra vez.", null);
        }
    }

    private Installer() { }
}
