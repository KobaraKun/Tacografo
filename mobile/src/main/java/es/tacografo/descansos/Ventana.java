package es.tacografo.descansos;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.function.Consumer;

/** Las ventanas de la app, todas con el mismo aspecto. Se usa como AlertDialog.Builder. Lo que borra o quita algo sale en rojo solo. */
final class Ventana {
    private static final int WHITE = 0xFFFFFFFF, DIM = RingView.DIM, BODY = 0xFFDDE2E7, LINK = Estilo.LINK, RED = 0xFFFF7A7A,
            DARK = 0xFF101418, CARD = 0xFF171C22, ITEM = 0xFF20262D, GRAY = 0xFF262C34, LINE = 0xFF323A43;
    private static final String TEXT = "texto";

    private final Activity a;
    private final LinearLayout body;
    private CharSequence title = "", message = "";
    private final String[] name = new String[3]; // principal, la otra y la tercera
    private final DialogInterface.OnClickListener[] act = new DialogInterface.OnClickListener[3];
    private DialogInterface.OnCancelListener cancel;
    private boolean cancelable = true;
    private AlertDialog d;

    Ventana(Activity a) {
        this.a = a;
        body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
    }

    private int dp(float v) { return Math.round(v * a.getResources().getDisplayMetrics().density); }
    private static LinearLayout.LayoutParams lp(int w, int h, float weight) { return new LinearLayout.LayoutParams(w, h, weight); }
    private LinearLayout.LayoutParams gap(int top) { LinearLayout.LayoutParams p = lp(-1, -2, 0); p.topMargin = dp(top); return p; }

    private TextView text(CharSequence s, float size, int color, boolean bold) {
        TextView v = new TextView(a);
        v.setText(s); v.setTextSize(Estilo.s(size)); v.setTextColor(Estilo.c(color));
        if (bold) Estilo.bold(v);
        return v;
    }

    private GradientDrawable box(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Estilo.c(color)); g.setCornerRadius(dp(Estilo.r(radius)));
        return g;
    }

    private static boolean bad(String s) { return s.startsWith("Borrar") || s.startsWith("Quitar"); }

    Ventana setTitle(CharSequence s) { title = s; return this; }
    Ventana setMessage(CharSequence s) { message = s; return this; }
    Ventana setCancelable(boolean b) { cancelable = b; return this; }
    Ventana setOnCancelListener(DialogInterface.OnCancelListener l) { cancel = l; return this; }
    Ventana setPositiveButton(String s, DialogInterface.OnClickListener l) { name[0] = s; act[0] = l; return this; }
    Ventana setNegativeButton(String s, DialogInterface.OnClickListener l) { name[1] = s; act[1] = l; return this; }
    Ventana setNeutralButton(String s, DialogInterface.OnClickListener l) { name[2] = s; act[2] = l; return this; }

    Ventana setView(View v) {
        if (v instanceof EditText) field((EditText) v);
        body.addView(v, gap(body.getChildCount() == 0 ? 0 : 9));
        return this;
    }

    /** Un campo para escribir, con el mismo fondo que en el resto de pantallas. */
    void field(EditText e) {
        e.setTextSize(18); e.setTextColor(WHITE); e.setHintTextColor(0xFF8A949E);
        e.setPadding(dp(14), dp(14), dp(14), dp(14));
        e.setBackground(box(ITEM, 14));
    }

    private void press(int i, DialogInterface.OnClickListener l) { d.dismiss(); if (l != null) l.onClick(d, i); }

    Ventana setItems(String[] s, DialogInterface.OnClickListener l) { return setSingleChoiceItems(s, -1, l); }

    /** on: la elegida, que sale marcada; -1 si ninguna. */
    Ventana setSingleChoiceItems(String[] s, int on, DialogInterface.OnClickListener l) {
        if (Estilo.rows == 1) return list(s, on, l);
        for (int i = 0; i < s.length; i++) {
            int n = i;
            LinearLayout r = new LinearLayout(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(16), dp(10), dp(16), dp(10));
            r.setMinimumHeight(dp(54));
            GradientDrawable g = box(ITEM, 14);
            if (i == on) g.setStroke(dp(2), Estilo.c(LINK));
            r.setBackground(g);
            r.addView(text(s[i], 17, bad(s[i]) ? RED : WHITE, i == on), lp(0, -2, 1));
            if (i == on) r.addView(text("✓", 19, LINK, true));
            r.setSelected(i == on);
            r.setOnClickListener(v -> press(n, l));
            body.addView(r, gap(i == 0 ? 0 : 8));
        }
        return this;
    }

    /** Como las listas de Samsung: juntas, y la elegida en color con su marca. */
    private Ventana list(String[] s, int on, DialogInterface.OnClickListener l) {
        LinearLayout c = group();
        for (int i = 0; i < s.length; i++) {
            int n = i;
            if (i > 0 && on < 0) { View x = new View(a); x.setBackgroundColor(Estilo.c(LINE)); c.addView(x, lp(-1, dp(1), 0)); }
            LinearLayout r = new LinearLayout(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, dp(10), 0, dp(10));
            r.setMinimumHeight(dp(54));
            r.addView(text(s[i], 17, i == on ? LINK : bad(s[i]) ? RED : WHITE, i == on), lp(0, -2, 1));
            if (i == on) r.addView(text("✓", 20, LINK, true));
            r.setSelected(i == on);
            r.setOnClickListener(v -> press(n, l));
            c.addView(r);
        }
        body.addView(c, gap(0));
        return this;
    }

    private LinearLayout group() {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(2), dp(16), dp(2));
        c.setBackground(box(ITEM, 14));
        return c;
    }

    /** Ajustes en filas: el nombre a la izquierda y lo que hay puesto a la derecha. */
    Ventana setRows(String[][] s, DialogInterface.OnClickListener l) {
        LinearLayout c = group();
        for (int i = 0; i < s.length; i++) {
            int n = i;
            if (i > 0) { View x = new View(a); x.setBackgroundColor(Estilo.c(LINE)); c.addView(x, lp(-1, dp(1), 0)); }
            LinearLayout r = new LinearLayout(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setMinimumHeight(dp(58));
            TextView v = text(s[i][0], 16, 0xFFC3CAD2, false), w = text(s[i][1], 17, WHITE, true), go = text("›", 22, LINK, true);
            v.setPadding(0, 0, dp(12), 0);
            w.setGravity(Gravity.END);
            go.setPadding(dp(12), 0, 0, 0);
            r.addView(v); r.addView(w, lp(0, -2, 1));
            r.setContentDescription(s[i][0] + ": " + s[i][1]);
            // Con un tercer dato, la fila es solo para leerla.
            if (s[i].length < 3) { r.addView(go); r.setOnClickListener(x -> press(n, l)); }
            c.addView(r);
        }
        body.addView(c, gap(0));
        return this;
    }

    /** Un interruptor que se cambia sin cerrar la ventana. */
    Ventana setSwitch(String title, String sub, boolean on, Consumer<Boolean> set) {
        LinearLayout c = group(), r = new LinearLayout(a), q = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(66));
        q.setOrientation(LinearLayout.VERTICAL);
        q.setPadding(0, dp(8), dp(10), dp(8));
        q.addView(text(title, 17, WHITE, true));
        q.addView(text(sub, 14, DIM, false));
        r.addView(q, lp(0, -2, 1));
        Estilo.Palanca s = new Estilo.Palanca(a, LINK);
        s.setChecked(on);
        s.setClickable(false);
        s.setFocusable(false);
        r.addView(s);
        r.setContentDescription(title + (on ? ", activado" : ", desactivado"));
        r.setOnClickListener(v -> {
            boolean now = !s.isChecked();
            s.setChecked(now);
            r.setContentDescription(title + (now ? ", activado" : ", desactivado"));
            set.accept(now);
        });
        c.addView(r);
        body.addView(c, gap(0));
        return this;
    }

    /** Pasos numerados; entre asteriscos, lo que va en negrita. */
    Ventana setSteps(String head, String... s) {
        body.addView(text(head, 15, DIM, false), gap(14));
        for (int i = 0; i < s.length; i++) {
            LinearLayout r = new LinearLayout(a);
            TextView n = text("" + (i + 1), 14, LINK, true);
            n.setGravity(Gravity.CENTER);
            n.setBackground(box(GRAY, 13));
            r.addView(n, lp(dp(26), dp(26), 0));
            android.text.SpannableStringBuilder b = new android.text.SpannableStringBuilder();
            String[] p = s[i].split("\\*");
            for (int k = 0; k < p.length; k++) {
                int at = b.length();
                b.append(p[k]);
                if (k % 2 == 1) b.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), at, b.length(), 0);
            }
            TextView v = text(b, 16, BODY, false);
            v.setPadding(dp(11), dp(2), 0, 0);
            r.addView(v, lp(0, -2, 1));
            body.addView(r, gap(10));
        }
        return this;
    }

    /** Un apartado dentro de la ventana. */
    Ventana setHead(String s) { body.addView(text(s, 15, DIM, false), gap(body.getChildCount() == 0 ? 0 : 20)); return this; }

    /** Un cambio de la version: su icono en color, el titulo y la explicacion. */
    Ventana setNews(int icon, int color, String title, String sub) {
        LinearLayout r = new LinearLayout(a), q = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.ImageView i = new android.widget.ImageView(a);
        i.setImageResource(icon);
        i.setColorFilter(Estilo.c(color));
        i.setPadding(dp(9), dp(9), dp(9), dp(9));
        i.setBackground(box(color, 12));
        i.getBackground().setAlpha(38);
        r.addView(i, lp(dp(40), dp(40), 0));
        q.setOrientation(LinearLayout.VERTICAL);
        q.setPadding(dp(13), 0, 0, 0);
        q.addView(text(title, 17, WHITE, true));
        q.addView(text(sub, 15, DIM, false));
        r.addView(q, lp(0, -2, 1));
        body.addView(r, gap(body.getChildCount() == 0 ? 2 : 14));
        return this;
    }

    private TextView button(int i) {
        boolean red = bad(name[i]);
        TextView v = text(name[i], 17, i == 0 ? DARK : red ? RED : WHITE, true);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(54));
        v.setPadding(dp(8), dp(6), dp(8), dp(6));
        v.setBackground(box(i > 0 ? GRAY : red ? RED : LINK, 14));
        v.setOnClickListener(x -> press(i == 0 ? DialogInterface.BUTTON_POSITIVE : i == 1 ? DialogInterface.BUTTON_NEGATIVE : DialogInterface.BUTTON_NEUTRAL, act[i]));
        return v;
    }

    /** Dos botones van juntos, con el principal a la derecha, si caben en una linea. Si no, o si son tres, uno debajo de otro. */
    private void buttons(LinearLayout to) {
        int n = 0;
        for (String s : name) if (s != null) n++;
        if (n == 0) return;
        int side = name[1] != null ? 1 : 2;
        if (n == 2 && name[0] != null) {
            TextView x = button(side), y = button(0);
            float half = (a.getResources().getDisplayMetrics().widthPixels - dp(32 + 36 + 9)) / 2f - dp(18);
            if (x.getPaint().measureText(name[side]) <= half && y.getPaint().measureText(name[0]) <= half) {
                LinearLayout r = new LinearLayout(a);
                LinearLayout.LayoutParams p = lp(0, -1, 1);
                p.setMarginStart(dp(9));
                r.addView(x, lp(0, -1, 1));
                r.addView(y, p);
                to.addView(r, gap(18));
                return;
            }
        }
        boolean first = true;
        for (int i : new int[]{0, 2, 1}) if (name[i] != null) { to.addView(button(i), gap(first ? 18 : 9)); first = false; }
    }

    private static EditText find(View v) {
        if (v instanceof EditText) return (EditText) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { EditText e = find(((ViewGroup) v).getChildAt(i)); if (e != null) return e; }
        return null;
    }

    AlertDialog show() {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(18), dp(18), dp(18), dp(18));
        l.setBackground(box(CARD, 16));
        // En el titulo, lo que va tras el salto de linea es una aclaracion.
        String[] t = title.toString().split("\n", 2);
        l.addView(text(t[0], 20, WHITE, true));
        if (t.length > 1) l.addView(text(t[1], 15, DIM, false), gap(2));
        if (!TextUtils.isEmpty(message)) {
            TextView m = text(message, 16, BODY, false);
            m.setLineSpacing(0, 1.12f);
            m.setTag(TEXT);
            body.addView(m, 0, gap(0));
            if (body.getChildCount() > 1) ((LinearLayout.LayoutParams) body.getChildAt(1).getLayoutParams()).topMargin = dp(14);
        }
        if (body.getChildCount() > 0) {
            // Si es larga, se desplaza lo de dentro y los botones se quedan a la vista.
            ScrollView v = new ScrollView(a);
            v.addView(body);
            LinearLayout.LayoutParams p = lp(-1, -2, 1);
            p.topMargin = dp(12);
            l.addView(v, p);
        }
        buttons(l);
        if (Build.VERSION.SDK_INT >= 28) l.setAccessibilityPaneTitle(t[0]);
        d = new AlertDialog.Builder(a).setView(l).setCancelable(cancelable).setOnCancelListener(cancel).create();
        EditText e = find(body);
        if (e != null) e.requestFocus();
        d.show();
        d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
        Noche.paint(a, d);
        if (e != null) {
            d.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
            d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        return d;
    }

    /** Cambia el texto de una ventana ya abierta. */
    static void say(AlertDialog d, String s) {
        TextView v = d.getWindow().getDecorView().findViewWithTag(TEXT);
        if (v != null) v.setText(s);
    }
}
