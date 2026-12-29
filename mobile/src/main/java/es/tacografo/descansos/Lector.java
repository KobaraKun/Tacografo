package es.tacografo.descansos;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Lee el texto de una foto en el propio movil: la foto no sale de el. */
final class Lector {
    /** Lo que se ha sacado; weeks vacio si no encuentra el nombre, words 0 si no se ve texto. */
    static final class Result { List<Cuadrante.Week> weeks = new ArrayList<>(); int words; }

    private static final int GAP = 90;

    /** done recibe null si no se puede abrir o leer. Se llama en el hilo principal. */
    static void read(Context ctx, Uri u, String name, List<String> known, Consumer<Result> done) {
        Context c = ctx.getApplicationContext();
        Handler h = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            Result r = null;
            try { r = work(open(c, u), name, known); } catch (Exception | OutOfMemoryError e) { android.util.Log.w("Descansos", "Lector", e); }
            Result out = r;
            h.post(() -> done.accept(out));
        }).start();
    }

    private static Result work(Bitmap b, String name, List<String> known) throws Exception {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        Result out = new Result();
        try (TextRecognizer r = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)) {
            // Primero la hoja entera, para saber donde esta cada cosa. La letra es muy pequeña: ampliada se lee mejor.
            float k = Math.max(1, Math.min(3, 3000f / Math.max(w, h)));
            List<Cuadrante.Word> words = words(r, k == 1 ? b : Bitmap.createScaledBitmap(b, Math.round(w * k), Math.round(h * k), true), k);
            out.words = words.size();
            List<Cuadrante.Row> rows = Cuadrante.rows(w, h, px, words, name, LocalDate.now());
            if (rows.isEmpty()) return out;
            // Despues solo sus casillas, separadas unas de otras: juntas, el texto de una se mezcla con el de al lado.
            int wide = 1, high = 1;
            for (Cuadrante.Row q : rows) { high = Math.max(high, q.bottom - q.top); for (int i = 0; i < 7; i++) wide = Math.max(wide, q.x[i + 1] - q.x[i]); }
            float z = Math.max(1, Math.min(4, 440f / wide));
            int cw = Math.round(wide * z) + GAP, ch = Math.round(high * z) + GAP;
            Bitmap sheet = Bitmap.createBitmap(cw * rows.size(), ch * 7, Bitmap.Config.ARGB_8888);
            Canvas g = new Canvas(sheet);
            g.drawColor(0xFFFFFFFF);
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
            for (int a = 0; a < rows.size(); a++) for (int i = 0; i < 7; i++) {
                Cuadrante.Row q = rows.get(a);
                if (q.green[i]) continue;
                Rect from = new Rect(q.x[i] + (i == 0 ? 4 : 2), q.top + 2, q.x[i + 1] - (i == 6 ? 3 : 1), q.bottom - 1);
                int x = a * cw + GAP / 2, y = i * ch + GAP / 2;
                g.drawBitmap(b, from, new Rect(x, y, x + Math.round(from.width() * z), y + Math.round(from.height() * z)), p);
            }
            List<Cuadrante.Word> cells = words(r, sheet, 1);
            String[][] text = new String[rows.size()][7];
            for (int a = 0; a < rows.size(); a++) for (int i = 0; i < 7; i++) {
                List<Cuadrante.Word> in = new ArrayList<>();
                for (Cuadrante.Word x : cells) if (x.x() / cw == a && x.y() / ch == i) in.add(x);
                text[a][i] = Cuadrante.spell(Cuadrante.cell(in), words);
            }
            out.weeks = Cuadrante.weeks(rows, text, new ArrayList<>(known));
        }
        return out;
    }

    private static List<Cuadrante.Word> words(TextRecognizer r, Bitmap b, float k) throws Exception {
        List<Cuadrante.Word> l = new ArrayList<>();
        for (Text.TextBlock x : Tasks.await(r.process(InputImage.fromBitmap(b, 0))).getTextBlocks()) for (Text.Line y : x.getLines()) for (Text.Element e : y.getElements()) {
            Rect q = e.getBoundingBox();
            if (q != null) l.add(new Cuadrante.Word(e.getText(), Math.round(q.left / k), Math.round(q.top / k), Math.round(q.right / k), Math.round(q.bottom / k)));
        }
        return l;
    }

    @SuppressWarnings("deprecation")
    private static Bitmap open(Context c, Uri u) throws java.io.IOException {
        if (android.os.Build.VERSION.SDK_INT >= 28) return ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), u), (d, i, s) -> {
            d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            int m = Math.max(i.getSize().getWidth(), i.getSize().getHeight());
            if (m > 3000) d.setTargetSize(i.getSize().getWidth() * 3000 / m, i.getSize().getHeight() * 3000 / m);
        }).copy(Bitmap.Config.ARGB_8888, false);
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (java.io.InputStream in = c.getContentResolver().openInputStream(u)) { android.graphics.BitmapFactory.decodeStream(in, null, o); }
        o.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(1, Math.max(o.outWidth, o.outHeight) / 2000)));
        o.inJustDecodeBounds = false;
        try (java.io.InputStream in = c.getContentResolver().openInputStream(u)) {
            Bitmap b = android.graphics.BitmapFactory.decodeStream(in, null, o);
            if (b == null) throw new java.io.IOException("No es una imagen");
            return b;
        }
    }

    private Lector() { }
}
