package es.tacografo.descansos;
public class PruebaLector extends android.app.Activity {
    @Override protected void onCreate(android.os.Bundle b) {
        super.onCreate(b);
        String f = getIntent().getStringExtra("f"), n = getIntent().getStringExtra("n");
        android.util.Log.i("LECTOR", "empieza " + f);
        long t0 = System.currentTimeMillis();
        next(f, n.split(","), 0, t0);
    }
    private void next(String f, String[] all, int i, long t0) {
        if (i == all.length) return;
        String nn = all[i];
        Lector.read(this, android.net.Uri.fromFile(new java.io.File(getFilesDir(), f)), nn, java.util.List.of(), p -> {
            next(f, all, i + 1, System.currentTimeMillis());
            if (p == null) { android.util.Log.i("LECTOR", f + " NULO"); return; }
            android.util.Log.i("LECTOR", "== " + f + " " + nn + " ms " + (System.currentTimeMillis() - t0) + " palabras " + p.words);
            for (Cuadrante.Week q : p.weeks) {
                StringBuilder s = new StringBuilder(nn + " " + q.monday + " R" + q.route + ": ");
                for (Cuadrante.Day d : q.days) s.append(d.free ? "LIBRE" + d.service : d.unread() ? "??" : d.service).append(" | ");
                android.util.Log.i("LECTOR", s.toString());
            }
        });
    }
}
