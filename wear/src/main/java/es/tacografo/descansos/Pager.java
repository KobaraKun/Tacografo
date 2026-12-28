package es.tacografo.descansos;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

/** Paginas de lado a lado. En la primera, deslizar a la derecha sale de la app, como en todo el reloj. */
final class Pager extends HorizontalScrollView {
    private final int width;
    private final LinearLayout row;
    private int page;
    private boolean moved;

    Pager(Context c, int width) {
        super(c);
        this.width = width;
        row = new LinearLayout(c);
        addView(row, new LayoutParams(-2, -1));
        setHorizontalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
    }

    void add(View v) { row.addView(v, new LinearLayout.LayoutParams(width, -1)); }

    void go(int n, boolean smooth) {
        page = Math.max(0, Math.min(row.getChildCount() - 1, n));
        if (smooth) smoothScrollTo(page * width, 0); else scrollTo(page * width, 0);
    }
    void step(int n) { go(page + n, true); }

    @Override public void fling(int v) { moved = true; step(v > 0 ? 1 : -1); }

    @Override public boolean onTouchEvent(MotionEvent e) {
        moved = false;
        boolean r = super.onTouchEvent(e);
        int a = e.getActionMasked();
        if (!moved && (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL)) {
            // Basta con mover un 15 % para pasar de pagina, aunque el gesto sea lento.
            int off = getScrollX() - page * width;
            step(Math.abs(off) > width * 0.15f ? Integer.signum(off) : 0);
        }
        return r;
    }
}
