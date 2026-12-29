package es.tacografo.descansos;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Descarga un APK y solo lo da por bueno si es el que se esperaba y lleva la misma firma que esta app. */
final class Signed {
    private static final long MAX = 60L << 20;

    static File download(Context c, String name, String pkg) throws IOException { return Update.retry(() -> once(c, name, pkg)); }

    private static File once(Context c, String name, String pkg) throws IOException {
        File dir = new File(c.getCacheDir(), "version"), f = new File(dir, "descansos.apk");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new Update.Stop("No queda espacio. Borra algo y vuelve a intentarlo.");
        HttpURLConnection h = Update.open(name);
        long size = h.getContentLengthLong(), got = 0;
        Update.progress = 0;
        try (InputStream in = h.getInputStream(); OutputStream out = new FileOutputStream(f)) {
            byte[] b = new byte[32_768];
            for (int n; (n = in.read(b)) > 0; got += n) {
                if (got + n > MAX) throw new Update.Stop("El archivo no es el esperado. No se ha instalado nada.");
                out.write(b, 0, n);
                if (size > 0) Update.progress = (int) Math.min(100, (got + n) * 100 / size);
            }
        } finally { h.disconnect(); }
        if (size > 0 && got != size) throw new IOException("Descarga incompleta");
        if (!trusted(c, f, pkg)) { f.delete(); throw new Update.Stop("La firma no es la de Descansos. No se ha instalado nada."); }
        return f;
    }

    @SuppressWarnings("deprecation")
    static boolean trusted(Context c, File f, String pkg) {
        PackageManager pm = c.getPackageManager();
        // Algunos Android no rellenan signingInfo en un archivo sin instalar: se piden las dos formas.
        int flag = PackageManager.GET_SIGNATURES | (Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : 0);
        try {
            PackageInfo apk = pm.getPackageArchiveInfo(f.getPath(), flag);
            return apk != null && pkg.equals(apk.packageName) && !keys(apk).isEmpty() && keys(apk).equals(keys(pm.getPackageInfo(c.getPackageName(), flag)));
        } catch (PackageManager.NameNotFoundException e) { return false; }
    }

    @SuppressWarnings("deprecation")
    private static Set<Signature> keys(PackageInfo p) {
        Signature[] s = Build.VERSION.SDK_INT >= 28 && p.signingInfo != null ? p.signingInfo.getApkContentsSigners() : p.signatures;
        return s == null ? new HashSet<>() : new HashSet<>(Arrays.asList(s));
    }

    private Signed() { }
}
