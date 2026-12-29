package es.tacografo.descansos;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** En el reloj no hay instalador de archivos: se usa la sesion de instalacion, que tambien pide confirmacion. */
final class Installer {
    static void install(Context c) throws IOException { install(c, "descansos-reloj.apk", c.getPackageName()); }

    static void install(Context c, String file, String pkg) throws IOException {
        java.io.File f = Signed.download(c, file, pkg);
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(pkg);
        int id = pi.createSession(p);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = new java.io.FileInputStream(f); OutputStream out = s.openWrite("apk", 0, f.length())) {
                byte[] b = new byte[32_768];
                for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                s.fsync(out);
            }
            Intent i = new Intent(c, Result.class).putExtra("esfera", !pkg.equals(c.getPackageName()));
            s.commit(PendingIntent.getBroadcast(c, 9, i, PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
        } catch (IOException | RuntimeException e) {
            try { pi.abandonSession(id); } catch (RuntimeException ignored) { }
            throw e;
        } finally { f.delete(); }
    }

    private static String why(int st) {
        return st == PackageInstaller.STATUS_FAILURE_ABORTED ? "Se ha cancelado. Abre Descansos y acepta."
                : st == PackageInstaller.STATUS_FAILURE_STORAGE ? "No queda espacio en el reloj"
                : st == PackageInstaller.STATUS_FAILURE_BLOCKED ? "El reloj no deja instalarla"
                : st == PackageInstaller.STATUS_FAILURE_CONFLICT ? "Choca con la versión instalada"
                : "Fallo " + st + ". Abre Descansos y prueba otra vez.";
    }

    public static class Result extends BroadcastReceiver {
        @SuppressWarnings("deprecation")
        @Override public void onReceive(Context c, Intent i) {
            int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (st == PackageInstaller.STATUS_SUCCESS) { Alerts.updated(c); return; }
            if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (ask == null) return;
                boolean face = i.getBooleanExtra("esfera", false);
                Alerts.update(c, face ? "Esfera lista" : "Versión nueva lista", "Toca para instalarla", ask);
                try { c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { }
            } else Alerts.update(c, i.getBooleanExtra("esfera", false) ? "No se ha podido instalar la esfera" : "No se ha podido actualizar",
                    why(st), null);
        }
    }

    private Installer() { }
}
