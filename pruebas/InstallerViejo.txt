package es.tacografo.descansos;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.IOException;

/** Baja el APK, comprueba su firma y lo abre con el instalador normal de Android, que lo analiza y pide confirmacion. */
final class Installer {
    static void install(Context c) throws IOException {
        File f = Signed.download(c, "descansos-movil.apk", c.getPackageName());
        Uri u = FileProvider.getUriForFile(c, c.getPackageName() + ".archivos", f);
        c.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION));
    }

    private Installer() { }
}
