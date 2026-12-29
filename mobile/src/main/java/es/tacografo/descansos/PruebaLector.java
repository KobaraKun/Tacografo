package es.tacografo.descansos;
public class PruebaLector extends android.app.Activity {
    @Override protected void onCreate(android.os.Bundle b) {
        super.onCreate(b);
        String f = getIntent().getStringExtra("f"), n = getIntent().getStringExtra("n");
        android.util.Log.i("LECTOR", "empieza " + f);
        long t0 = System.currentTimeMillis();
        Lector.read(this, android.net.Uri.fromFile(new java.io.File(getFilesDir(), f)), p -> {
            if (p == null) { android.util.Log.i("LECTOR", f + " NULO"); return; }
            android.util.Log.i("LECTOR", "== " + f + " " + n + " ms " + (System.currentTimeMillis() - t0) + " palabras " + p.words.size());
            for (Cuadrante.Word w : p.words) android.util.Log.i("LECTOR", "W\t" + f + "\t" + w.text + "\t" + w.l + "\t" + w.t + "\t" + w.r + "\t" + w.b);
            for (String nn : n.split(",")) for (Cuadrante.Week q : Cuadrante.read(p.w, p.h, p.px, p.words, nn, java.time.LocalDate.of(2026, 12, 29), java.util.List.of())) {
                StringBuilder s = new StringBuilder(nn + " " + q.monday + " R" + q.route + ": ");
                for (Cuadrante.Day d : q.days) s.append(d.free ? "LIBRE" + d.service : d.unread() ? "??" : d.service).append(" | ");
                android.util.Log.i("LECTOR", s.toString());
            }
        });
    }
}
