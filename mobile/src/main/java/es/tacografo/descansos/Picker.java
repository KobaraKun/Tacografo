package es.tacografo.descansos;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Elegir vehiculo, con las letras de la matricula en grande. */
final class Picker {
    interface Done { void pick(String plate, boolean van); }

    private static final int WHITE = 0xFFFFFFFF, DIM = RingView.DIM, LINK = RingView.COLORS[Engine.AVAIL], AMBER = RingView.COLORS[Engine.WORK];
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", new Locale("es"));
    private final Activity a;
    private final Dias dias;
    private final Done done;
    private AlertDialog dialog;

    private Picker(Activity a, Done done) { this.a = a; this.done = done; dias = Agenda.dias(a, Agenda.load(a)); }

    private int dp(float v) { return Math.round(v * a.getResources().getDisplayMetrics().density); }
    private static LinearLayout.LayoutParams lp(int w, int h, float weight) { return new LinearLayout.LayoutParams(w, h, weight); }
    private LinearLayout.LayoutParams gap(int top) { LinearLayout.LayoutParams p = lp(-1, -2, 0); p.topMargin = dp(top); return p; }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView v = new TextView(a);
        v.setText(s); v.setTextSize(size); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private GradientDrawable box(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radius));
        return g;
    }

    /** «BCD 1234», con los numeros apagados. */
    static CharSequence name(String plate) {
        SpannableStringBuilder b = new SpannableStringBuilder(Dias.letters(plate));
        String n = Dias.digits(plate);
        if (!n.isEmpty()) { b.append(" ").append(n); b.setSpan(new ForegroundColorSpan(DIM), b.length() - n.length(), b.length(), 0); }
        return b;
    }

    /** usual: el de siempre en ese servicio; fixed: se elige el de siempre y no el de un dia. */
    static void show(Activity a, String title, String now, String usual, String service, boolean fixed, Done done) {
        new Picker(a, done).open(title, now, usual, service, fixed);
    }

    private void close(String plate, boolean van) { dialog.dismiss(); done.pick(plate, van); }

    private void open(String title, String now, String usual, String service, boolean fixed) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(18), dp(18), dp(18), dp(10));
        l.setBackground(box(0xFF171C22, 16));
        ScrollView sv = new ScrollView(a);
        sv.addView(l);
        dialog = new AlertDialog.Builder(a).setView(sv).create();
        l.addView(text(title, 20, WHITE, true));
        LocalDate today = LocalDate.now();
        List<Dias.Vehicle> list = dias.list(today);
        String most = !list.isEmpty() && list.get(0).uses > 1 ? list.get(0).plate : "";
        list.sort((x, y) -> Boolean.compare(Dias.same(y.plate, usual), Dias.same(x.plate, usual)));
        for (Dias.Vehicle v : list) {
            LinearLayout r = new LinearLayout(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(14), dp(8), dp(14), dp(8));
            r.setMinimumHeight(dp(64));
            boolean on = !now.isEmpty() && Dias.same(v.plate, now);
            GradientDrawable g = box(0xFF20262D, 16);
            if (on) g.setStroke(dp(2), LINK);
            r.setBackground(g);
            LinearLayout p = new LinearLayout(a), q = new LinearLayout(a);
            p.setOrientation(LinearLayout.VERTICAL); q.setOrientation(LinearLayout.VERTICAL);
            TextView big = text(Dias.letters(v.plate), 24, v.van ? AMBER : LINK, true);
            big.setMaxLines(1);
            p.addView(big);
            if (!Dias.digits(v.plate).isEmpty()) p.addView(text(Dias.digits(v.plate), 14, DIM, false));
            p.setMinimumWidth(dp(84));
            r.addView(p);
            q.setPadding(dp(8), 0, dp(8), 0);
            q.addView(text(v.van ? "Furgón" : "Camión", 16, WHITE, true));
            String sub = !fixed && Dias.same(v.plate, usual) ? "El de siempre en " + service : v.plate.equals(most) ? "El que más llevas"
                    : v.last == null ? v.van ? "Sin tacógrafo" : "" : v.last.equals(today.minusDays(1)) ? "Ayer" : DAY.format(v.last).replace(".", "");
            if (!sub.isEmpty()) q.addView(text(sub, 14, DIM, false));
            r.addView(q, lp(0, -2, 1));
            if (on) r.addView(text("✓", 20, LINK, true));
            r.setContentDescription((v.van ? "Furgón " : "Camión ") + v.plate + (on ? ", elegido" : ""));
            if (service != null) r.setOnClickListener(x -> close(v.plate, v.van));
            l.addView(r, gap(9));
        }
        if (list.isEmpty()) l.addView(text("Añade tus vehículos una vez y luego los eliges con un toque. Al leer la tarjeta, los camiones salen solos.", 15, DIM, false), gap(10));
        link(l, "+ Añadir vehículo", this::add);
        if (service == null) link(l, "Listo", () -> dialog.dismiss());
        else if (fixed) link(l, "Cambia cada día", () -> close("", false));
        else {
            link(l, "Un camión, sin apuntar cuál", () -> close(Dias.NONE, false));
            link(l, "Un furgón, sin apuntar cuál", () -> close(Dias.NONE, true));
        }
        if (!list.isEmpty()) link(l, "Quitar uno de la lista", () -> remove(list));
        dialog.show();
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0));
    }

    private void link(LinearLayout l, String s, Runnable r) {
        TextView v = text(s, 16, LINK, true);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(48));
        v.setOnClickListener(x -> r.run());
        l.addView(v, gap(2));
    }

    private void add() {
        EditText e = new EditText(a);
        e.setHint("Las letras, o la matrícula entera");
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(14)});
        LinearLayout l = new LinearLayout(a);
        l.setPadding(dp(22), dp(8), dp(22), 0);
        l.addView(e, lp(-1, -2, 0));
        new AlertDialog.Builder(a).setTitle("Añadir vehículo").setView(l)
                .setPositiveButton("Es camión", (d, w) -> added(e, false)).setNegativeButton("Es furgón", (d, w) -> added(e, true))
                .setNeutralButton("Cancelar", null).show();
    }

    private void added(EditText e, boolean van) {
        String p = Dias.plate(e.getText().toString());
        if (p.isEmpty()) { Toast.makeText(a, "Escribe al menos las letras", Toast.LENGTH_LONG).show(); return; }
        for (Dias.Vehicle v : dias.list(LocalDate.now())) if (Dias.same(v.plate, p) && v.plate.length() > p.length()) p = v.plate;
        dias.add(p, van);
        Agenda.save(a, dias);
        close(p, van);
    }

    private void remove(List<Dias.Vehicle> list) {
        String[] n = new String[list.size()];
        for (int i = 0; i < n.length; i++) n[i] = name(list.get(i).plate).toString();
        new AlertDialog.Builder(a).setTitle("¿Cuál quitas?").setItems(n, (d, i) -> {
            dias.hide(list.get(i).plate);
            Agenda.save(a, dias);
            dialog.dismiss();
            Toast.makeText(a, "Quitado de la lista. Los días apuntados se quedan.", Toast.LENGTH_LONG).show();
        }).setNegativeButton("Cancelar", null).show();
    }
}
