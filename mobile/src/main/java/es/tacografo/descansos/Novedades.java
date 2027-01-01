package es.tacografo.descansos;

import android.app.Activity;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.view.View;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Lo que ha cambiado en cada version. Sale una vez al abrir la app ya actualizada, y siempre que se quiera desde Mas. */
final class Novedades {
    private static final String SEEN = "novedadesVista";
    private static final int GREEN = 0xFF4CD08A, BLUE = 0xFF6FB1FF, AMBER = 0xFFF2C14E, PURPLE = 0xFFC58BFF;

    private static final class Version {
        final int number;
        final List<String[]> lines = new ArrayList<>();
        Version(int n) { number = n; }
    }

    private Novedades() { }

    /** res/raw/novedades.txt: el numero de la version y debajo icono|titulo|explicacion. La mas nueva, la primera. */
    private static List<Version> all(Activity a) {
        List<Version> l = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(a.getResources().openRawResource(R.raw.novedades), StandardCharsets.UTF_8))) {
            for (String s; (s = r.readLine()) != null; ) {
                String[] p = s.split("\\|");
                if (p.length == 3 && !l.isEmpty()) l.get(l.size() - 1).lines.add(p);
                else if (!s.trim().isEmpty()) l.add(new Version(Integer.parseInt(s.trim())));
            }
        } catch (IOException | NumberFormatException e) { l.clear(); }
        return l;
    }

    /** Recien instalada no hay nada que contar. */
    private static boolean updated(Activity a) {
        try { PackageInfo p = a.getPackageManager().getPackageInfo(a.getPackageName(), 0); return p.lastUpdateTime != p.firstInstallTime; }
        catch (PackageManager.NameNotFoundException e) { return false; }
    }

    private static void seen(Activity a, int n) { Store.prefs(a).edit().putInt(SEEN, n).apply(); }

    /** Al volver a una pantalla. Espera a que este delante y sin otra ventana encima, y no sale conduciendo. */
    static void check(Activity a) { look(a, 6); }

    private static void look(Activity a, int times) {
        View v = a.getWindow().getDecorView();
        v.postDelayed(() -> {
            if (a.isFinishing() || a.isDestroyed()) return;
            if (!a.hasWindowFocus()) { if (times > 1) look(a, times - 1); return; }
            List<Version> l = all(a), fresh = new ArrayList<>();
            if (l.isEmpty()) return;
            int top = l.get(0).number, last = Store.prefs(a).getInt(SEEN, -1);
            if (last >= top) return;
            if (FamiliaActivity.on(a) || last < 0 && !updated(a)) { seen(a, top); return; }
            Engine.Status s = Engine.compute(Store.real(a), System.currentTimeMillis(), java.time.ZoneId.systemDefault());
            if (!s.empty && s.act == Engine.DRIVE) return;
            // Si se ha saltado alguna version, las de todas. La primera vez no se sabe de cual viene: solo la ultima.
            for (Version x : l) if (last < 0 ? x == l.get(0) : x.number > last) fresh.add(x);
            show(a, fresh).setOnDismissListener(d -> seen(a, top));
        }, 600);
    }

    static void showAll(Activity a) { show(a, all(a)); }

    private static android.app.AlertDialog show(Activity a, List<Version> l) {
        Ventana v = new Ventana(a).setTitle(l.size() == 1 ? "Novedades\nVersión 1." + l.get(0).number : "Novedades");
        for (Version x : l) {
            if (l.size() > 1) v.setHead("Versión 1." + x.number);
            for (String[] p : x.lines) v.setNews(icon(p[0]), color(p[0]), p[1], p[2]);
        }
        return v.setPositiveButton("Listo", null).show();
    }

    private static int icon(String s) {
        switch (s) {
            case "reloj": return R.drawable.nv_reloj;
            case "texto": return R.drawable.nv_texto;
            case "camion": return R.drawable.ic_camion;
            case "volante": return R.drawable.nv_volante;
            case "luna": return R.drawable.nv_luna;
            case "resumen": return R.drawable.nv_resumen;
            case "paleta": return R.drawable.nv_paleta;
            case "calendario": return R.drawable.ic_nav_turnos;
            case "bluetooth": return R.drawable.nv_bluetooth;
            case "copia": return R.drawable.nv_copia;
            case "barra": return R.drawable.nv_barra;
            case "paso": return R.drawable.nv_paso;
            default: return R.drawable.nv_nuevo;
        }
    }

    private static int color(String s) {
        switch (s) {
            case "reloj": case "resumen": case "copia": return GREEN;
            case "texto": case "volante": case "calendario": return AMBER;
            case "luna": case "paleta": return PURPLE;
            default: return BLUE;
        }
    }
}
