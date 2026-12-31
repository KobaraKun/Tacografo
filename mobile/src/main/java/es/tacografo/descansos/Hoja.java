package es.tacografo.descansos;

import android.app.Activity;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PrintManager;
import android.print.pdf.PrintedPdfDocument;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** La hoja para casa: un folio apaisado con lo que toca cada dia y a que hora se empieza. Sin vehiculos ni notas. */
final class Hoja {
    /** Un A4 apaisado, en puntos. */
    private static final int W = 842, H = 595;
    private static final int INK = 0xFF15191E, SOFT = 0xFF525B66, LINE = 0xFFC3CAD2;
    /** Los colores de los servicios en la app, oscurecidos para papel blanco y en el mismo orden. */
    private static final int[] TINT = {0xFF7A3FC0, 0xFF0B7FA8, 0xFFB85E05, 0xFF0C7D69, 0xFFC23B4E, 0xFF3A55C8, 0xFF8A6D00, 0xFF4F7A12};
    private static final String[] DAY = {"Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo"};
    private static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("d 'de' MMMM", CuadranteActivity.ES), MONTH = DateTimeFormatter.ofPattern("d MMM", CuadranteActivity.ES);

    private final Turnos t;
    private final List<LocalDate> weeks;
    private final String name;

    /** Los dias que van con el numero en rojo. */
    java.util.function.Predicate<LocalDate> feast = d -> false;

    Hoja(Turnos t, List<LocalDate> weeks, String name) { this.t = t; this.weeks = weeks; this.name = name; }

    private LocalDate end() { return weeks.get(weeks.size() - 1).plusDays(6); }

    /** «Del 28 dic al 17 ene», o «Del 11 al 17 ene» si es el mismo mes. */
    String range() { return range(MONTH).replace(".", ""); }

    private String range(DateTimeFormatter f) {
        LocalDate a = weeks.get(0), z = end();
        return "Del " + (a.getMonth() == z.getMonth() ? "" + a.getDayOfMonth() : f.format(a)) + " al " + f.format(z);
    }

    private static TextPaint pen(float size, int color, boolean bold) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTextSize(size); p.setColor(color);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        return p;
    }

    private static void line(Canvas c, String s, float x, float y, float wide, TextPaint p) {
        float w = p.measureText(s);
        if (w > wide) p.setTextSize(p.getTextSize() * wide / w * .99f);
        c.drawText(s, x, y, p);
    }

    /** El nombre del servicio en varias lineas, lo mas grande que quepa sin partir palabras. */
    private static StaticLayout fit(String s, float size, int color, float wide, float high) {
        String x = s.replaceAll("-(?=\\p{L})", "-\u200B");
        for (float z = size; ; z -= .5f) {
            TextPaint p = pen(z, color, true);
            float word = 0;
            for (String w : x.split("[ \u200B]")) word = Math.max(word, p.measureText(w));
            StaticLayout l = StaticLayout.Builder.obtain(x, 0, x.length(), p, (int) wide).setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setLineSpacing(0, .95f)
                    .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE).build();
            if (word <= wide && l.getHeight() <= high || z <= 7) return l;
        }
    }

    private int tint(String service) {
        int own = Estilo.tint(service), i = 0;
        // El elegido, oscurecido para que se lea en papel.
        if (own != 0) { float[] v = new float[3]; android.graphics.Color.colorToHSV(own, v); v[1] = v[1] < .1f ? v[1] : Math.min(1, v[1] * 1.7f); v[2] = .6f; return android.graphics.Color.HSVToColor(v); }
        for (String x : t.services.keySet()) { if (x.equals(service)) return TINT[i % TINT.length]; i++; }
        return INK;
    }

    private void draw(Canvas c) {
        float left = 30, wide = W - 2 * left, gap = 6, cell = (wide - 6 * gap) / 7, top = 108, foot = H - 44;
        line(c, name.isEmpty() ? "Mis turnos" : "Turnos de " + name, left, 53, wide, pen(27, INK, true));
        line(c, range(LONG), left, 74, wide, pen(15, SOFT, false));
        TextPaint p = pen(14, SOFT, false);
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 7; i++) c.drawText(DAY[i], left + i * (cell + gap) + cell / 2, top - 8, p);
        // Con una o dos semanas las casillas crecen, pero sin llegar a llenar el folio de blanco.
        float high = Math.min(200, (foot - top + gap) / weeks.size() - gap);
        for (int w = 0; w < weeks.size(); w++) for (int i = 0; i < 7; i++) {
            LocalDate d = weeks.get(w).plusDays(i);
            box(c, d, t.days.get(d), left + i * (cell + gap), top + w * (high + gap), cell, high, w + i == 0 || d.getDayOfMonth() == 1);
        }
        c.drawText("La hora es a la que empieza a trabajar.", left, Math.min(H - 26, top + weeks.size() * (high + gap) + 14), pen(12.5f, SOFT, false));
    }

    private void box(Canvas c, LocalDate d, Turnos.Shift s, float x, float y, float w, float h, boolean month) {
        boolean free = s != null && s.free;
        RectF r = new RectF(x, y, x + w, y + h);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (free) { p.setColor(Marca.paper(s.mark())); c.drawRoundRect(r, 7, 7, p); }
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1); p.setColor(free ? Marca.edge(s.mark()) : LINE);
        c.drawRoundRect(r, 7, 7, p);
        float in = 8, room = w - 2 * in, small = h < 95 ? 12 : 14;
        c.drawText(month ? MONTH.format(d).replace(".", "") : "" + d.getDayOfMonth(), x + in, y + small + 5, pen(small, feast.test(d) ? 0xFFC62828 : SOFT, true));
        if (s == null) return;
        int m = t.minute(s);
        String eve = t.eve(s);
        float a = y + small + 9, b = y + h - 7;
        if (m >= 0) {
            TextPaint hour = pen(h < 95 ? 16 : 18, INK, true);
            c.drawText(CuadranteActivity.hm(m), x + in, b - 2, hour);
            b -= hour.getTextSize() + 2;
            if (!eve.isEmpty()) { line(c, eve, x + in, b - 1, room, pen(12, SOFT, false)); b -= 13; }
        }
        StaticLayout l = fit(s.title(), free ? 23 : 18, free ? Marca.write(s.mark()) : s.service.isEmpty() ? SOFT : tint(s.service), room, b - a);
        c.save();
        c.translate(x + in, free ? Math.max(a, y + (h - l.getHeight()) / 2) : a);
        l.draw(c);
        c.restore();
    }

    /** Encaja el folio en el papel que se haya elegido, sin deformarlo. */
    private void draw(Canvas c, int w, int h) {
        float k = Math.min(w / (float) W, h / (float) H);
        c.translate((w - W * k) / 2, w > h ? (h - H * k) / 2 : 0);
        c.scale(k, k);
        draw(c);
    }

    /** La pantalla de impresion de Android: la impresora de casa o «Guardar como PDF». */
    void print(Activity a) {
        PrintManager m = (PrintManager) a.getSystemService(Context.PRINT_SERVICE);
        m.print("Hoja de turnos", new PrintDocumentAdapter() {
            private PrintAttributes paper;

            @Override public void onLayout(PrintAttributes old, PrintAttributes now, CancellationSignal stop, LayoutResultCallback done, Bundle extras) {
                paper = now;
                done.onLayoutFinished(new PrintDocumentInfo.Builder("Turnos.pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build(), !now.equals(old));
            }

            @Override public void onWrite(PageRange[] pages, ParcelFileDescriptor to, CancellationSignal stop, WriteResultCallback done) {
                PrintedPdfDocument doc = new PrintedPdfDocument(a, paper);
                PdfDocument.Page g = doc.startPage(0);
                draw(g.getCanvas(), g.getInfo().getPageWidth(), g.getInfo().getPageHeight());
                doc.finishPage(g);
                try (FileOutputStream o = new FileOutputStream(to.getFileDescriptor())) {
                    doc.writeTo(o);
                    done.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
                } catch (IOException e) {
                    done.onWriteFailed(null);
                } finally {
                    doc.close();
                }
            }
        }, new PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape()).setColorMode(PrintAttributes.COLOR_MODE_COLOR).build());
    }

    /** El lector de PDF de Samsung va dentro de Samsung Notes. */
    private static final String READER = "com.samsung.android.app.notes";

    /** En PDF, con el lector de Samsung si esta; si no, con la app que se elija. */
    void open(Activity a) throws IOException {
        PdfDocument doc = new PdfDocument();
        PdfDocument.Page g = doc.startPage(new PdfDocument.PageInfo.Builder(W, H, 1).create());
        draw(g.getCanvas(), W, H);
        doc.finishPage(g);
        File dir = new File(a.getCacheDir(), "hoja"), f = new File(dir, "Turnos" + (name.isEmpty() ? "" : " de " + name.replaceAll("[^\\p{L}\\p{N} ]", "")) + ".pdf");
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { doc.writeTo(o); } finally { doc.close(); }
        Uri u = FileProvider.getUriForFile(a, a.getPackageName() + ".archivos", f);
        Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { a.startActivity(new Intent(i).setPackage(READER)); return; } catch (RuntimeException ignored) { }
        a.startActivity(i);
    }

    /** Como imagen, que en WhatsApp se ve sin abrir nada. */
    void send(Activity a) throws IOException {
        Bitmap b = Bitmap.createBitmap(W * 3, H * 3, Bitmap.Config.ARGB_8888);
        b.eraseColor(0xFFFFFFFF);
        draw(new Canvas(b), W * 3, H * 3);
        File dir = new File(a.getCacheDir(), "hoja"), f = new File(dir, "Turnos.png");
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        b.recycle();
        Uri u = FileProvider.getUriForFile(a, a.getPackageName() + ".archivos", f);
        Intent i = new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri("Turnos", u));
        // Descansos tambien recibe fotos, las del cuadrante: aqui no pinta nada.
        a.startActivity(Intent.createChooser(i, "Enviar la hoja").putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, new ComponentName[]{new ComponentName(a, CuadranteActivity.class)}));
    }
}
