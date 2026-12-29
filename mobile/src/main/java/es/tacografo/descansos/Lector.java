package es.tacografo.descansos;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.Rect;
import android.net.Uri;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Lee el texto de una foto en el propio movil: la foto no sale de el. */
final class Lector {
    static final class Page {
        final int w, h; final int[] px; final List<Cuadrante.Word> words = new ArrayList<>();
        Page(int w, int h) { this.w = w; this.h = h; px = new int[w * h]; }
    }

    /** done recibe null si no se puede abrir o leer. Se llama en el hilo principal. */
    static void read(Context ctx, Uri u, Consumer<Page> done) {
        Context c = ctx.getApplicationContext();
        android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        new Thread(() -> {
            try {
                Bitmap b = open(c, u);
                Page p = new Page(b.getWidth(), b.getHeight());
                b.getPixels(p.px, 0, p.w, 0, 0, p.w, p.h);
                // La letra de estos cuadrantes es muy pequeña: ampliada se lee mucho mejor.
                float k = Math.max(1, Math.min(3, 3000f / Math.max(p.w, p.h)));
                Bitmap big = k == 1 ? b : Bitmap.createScaledBitmap(b, Math.round(p.w * k), Math.round(p.h * k), true);
                TextRecognizer r = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
                r.process(InputImage.fromBitmap(big, 0)).addOnCompleteListener(t -> {
                    r.close();
                    if (!t.isSuccessful()) { done.accept(null); return; }
                    for (Text.TextBlock x : t.getResult().getTextBlocks()) for (Text.Line y : x.getLines()) for (Text.Element e : y.getElements()) {
                        Rect q = e.getBoundingBox();
                        if (q != null) p.words.add(new Cuadrante.Word(e.getText(), Math.round(q.left / k), Math.round(q.top / k), Math.round(q.right / k), Math.round(q.bottom / k)));
                    }
                    done.accept(p);
                });
            } catch (Exception | OutOfMemoryError e) { h.post(() -> done.accept(null)); }
        }).start();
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
