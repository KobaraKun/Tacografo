package es.tacografo.descansos;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Los festivos en pantalla: el numero en rojo, el ayuntamiento y la lista nueva que se baja sola cuando la hay. */
final class Calendario {
    static final int RED = 0xFFFF6B6B;
    private static final long EVERY = 7 * 24 * Engine.H;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d 'de' MMMM", CuadranteActivity.ES);
    private static volatile Festivos f;

    private static File file(Context c) { return new File(c.getFilesDir(), "festivos.txt"); }

    private static String read(InputStream in) throws IOException {
        try (InputStream i = in; ByteArrayOutputStream o = new ByteArrayOutputStream()) {
            byte[] b = new byte[8192];
            for (int n; (n = i.read(b)) > 0 && o.size() < 500_000; ) o.write(b, 0, n);
            return o.toString("UTF-8");
        }
    }

    static Festivos get(Context c) {
        Festivos x = f;
        if (x == null) {
            try { x = Festivos.parse(read(c.getResources().openRawResource(R.raw.festivos))); } catch (IOException | RuntimeException ignored) { }
            if (file(c).exists()) try { Festivos y = Festivos.parse(read(new FileInputStream(file(c)))); if (y != null && (x == null || y.number > x.number)) x = y; } catch (IOException | RuntimeException ignored) { }
            if (x == null) x = new Festivos();
            f = x;
        }
        x.town = Store.prefs(c).getString("ayuntamiento", "");
        return x;
    }

    /** El nombre del festivo; vacio si no lo es o no los quiere ver. */
    static String on(Context c, LocalDate d) { return Estilo.shows("festivos") ? get(c).on(d) : ""; }

    /** Con internet, una vez por semana y sin molestar. */
    static void fetch(Context c) throws IOException {
        SharedPreferences p = Store.prefs(c);
        long now = System.currentTimeMillis();
        if (Math.abs(now - p.getLong("festivosVisto", 0)) < EVERY) return;
        HttpURLConnection h = Update.open("festivos.txt");
        String s;
        try { s = read(h.getInputStream()); } finally { h.disconnect(); }
        p.edit().putLong("festivosVisto", now).commit();
        Festivos x = Festivos.parse(s);
        if (x == null || x.number <= get(c).number) return;
        try (FileOutputStream o = new FileOutputStream(file(c))) { o.write(s.getBytes(StandardCharsets.UTF_8)); }
        f = null;
    }

    /** De que ayuntamiento son los dos festivos locales. */
    static void town(Activity a, Runnable done) {
        Festivos all = get(a);
        AlertDialog[] d = new AlertDialog[1];
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        EditText e = new EditText(a);
        e.setSingleLine(true);
        e.setHint("Escribe las primeras letras");
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        float dp = a.getResources().getDisplayMetrics().density;
        Runnable paint = () -> {
            l.removeAllViews();
            for (String t : all.towns(e.getText().toString(), 5)) {
                List<String> n = new ArrayList<>();
                for (LocalDate x : all.of(t)) n.add(DAY.format(x));
                LinearLayout r = new LinearLayout(a);
                r.setOrientation(LinearLayout.VERTICAL);
                r.setPadding(Math.round(4 * dp), Math.round(10 * dp), 0, Math.round(10 * dp));
                r.addView(line(a, t, 17, 0xFFFFFFFF));
                r.addView(line(a, String.join(" y ", n), 14, RingView.DIM));
                r.setContentDescription(t);
                r.setOnClickListener(v -> { d[0].dismiss(); set(a, t, done); });
                l.addView(r);
            }
        };
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int i, int n, int m) { }
            @Override public void onTextChanged(CharSequence s, int i, int n, int m) { }
            @Override public void afterTextChanged(Editable s) { paint.run(); }
        });
        Ventana v = new Ventana(a).setTitle("¿De qué ayuntamiento?\nEl de tu centro de trabajo, para los dos festivos locales").setView(e).setView(l).setNegativeButton("Cancelar", null);
        if (!all.town.isEmpty()) v.setNeutralButton("Quitar " + all.town, (x, w) -> set(a, "", done));
        d[0] = v.show();
    }

    private static TextView line(Activity a, String s, float size, int color) {
        TextView v = new TextView(a);
        v.setText(s); v.setTextSize(Estilo.s(size)); v.setTextColor(color);
        return v;
    }

    private static void set(Activity a, String town, Runnable done) {
        Store.prefs(a).edit().putString("ayuntamiento", town).commit();
        Widget.update(a);
        done.run();
    }

    private Calendario() { }
}
