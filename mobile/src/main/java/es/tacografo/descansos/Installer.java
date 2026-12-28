package es.tacografo.descansos;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;

/** Baja el APK y lo abre con el instalador normal de Android, que lo analiza y pide confirmacion. */
final class Installer {
    static void install(Context c) throws IOException {
        File dir = new File(c.getCacheDir(), "version"), f = new File(dir, "descansos.apk");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Sin espacio");
        HttpURLConnection h = Update.open("descansos-movil.apk");
        long size = h.getContentLengthLong(), got = 0;
        try (InputStream in = h.getInputStream(); OutputStream out = new FileOutputStream(f)) {
            byte[] b = new byte[32_768];
            for (int n; (n = in.read(b)) > 0; got += n) out.write(b, 0, n);
        } finally { h.disconnect(); }
        if (size > 0 && got != size) throw new IOException("Descarga incompleta");
        Uri u = FileProvider.getUriForFile(c, c.getPackageName() + ".archivos", f);
        c.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION));
    }

    private Installer() { }
}
