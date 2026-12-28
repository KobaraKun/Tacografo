package es.tacografo.descansos;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import java.util.function.Consumer;

/** Boton que se arrastra hacia cualquier lado y se suelta fuera del anillo. Si se suelta antes, vuelve al centro. */
final class SlideView extends View {
    static final int RING = 0, HALO = 1, BOTH = 2;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int style, color;
    private final Runnable done;
    private final Consumer<Boolean> ready;
    private final float dp;
    private float dx, dy, downX, downY;
    private boolean drag, full;
    private ValueAnimator back;

    SlideView(Context c, int style, int color, Runnable done, Consumer<Boolean> ready) {
        super(c);
        this.style = style; this.color = color; this.done = done; this.ready = ready;
        dp = getResources().getDisplayMetrics().density;
        setContentDescription("Parar la alarma");
        setClickable(true); // TalkBack la para con doble toque; un toque normal no hace nada
    }

    @Override public boolean performClick() { super.performClick(); done.run(); return true; }

    private float progress() { return Math.min(1, (float) Math.hypot(dx, dy) / (92 * dp)); }

    @Override protected void onDraw(Canvas g) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, f = progress(), r = 98 * dp;
        if (style != RING) {
            float h = (72 + 68 * f) * dp;
            int a = Math.round(38 + 46 * f);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(cx, cy, h, new int[]{a << 24 | 0xFFFFFF, 0x00FFFFFF}, new float[]{0.15f, 1}, Shader.TileMode.CLAMP));
            g.drawCircle(cx, cy, h, p);
            p.setShader(null);
        }
        if (style != HALO) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(7 * dp); p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(RingView.TRACK);
            g.drawCircle(cx, cy, r, p);
            if (f > 0.02f) { p.setColor(color); g.drawArc(cx - r, cy - r, cx + r, cy + r, -90, 360 * f, false, p); }
        }
        float x = cx + dx, y = cy + dy, k = 50 * dp, m = 13 * dp;
        p.setStyle(Paint.Style.FILL);
        p.setColor(style == RING ? 0xFFFFFFFF : RingView.ALERT);
        g.drawCircle(x, y, k, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4.5f * dp); p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(style == RING ? 0xFF101418 : 0xFFFFFFFF);
        g.drawLine(x - m, y - m, x + m, y + m, p);
        g.drawLine(x + m, y - m, x - m, y + m, p);
    }

    private void move(float x, float y) {
        dx = x; dy = y;
        boolean f = progress() >= 1;
        if (f != full) { full = f; ready.accept(f); if (f) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); }
        invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (Math.hypot(e.getX() - getWidth() / 2f, e.getY() - getHeight() / 2f) > 70 * dp) return false;
                if (back != null) back.cancel();
                downX = e.getX() - dx; downY = e.getY() - dy; drag = true;
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (drag) move(e.getX() - downX, e.getY() - downY);
                return true;
            case MotionEvent.ACTION_UP:
                if (drag && full) { drag = false; done.run(); return true; }
                // sin llegar: vuelve al centro
            case MotionEvent.ACTION_CANCEL:
                drag = false;
                float x = dx, y = dy;
                back = ValueAnimator.ofFloat(1, 0).setDuration(180);
                back.addUpdateListener(a -> move(x * (float) a.getAnimatedValue(), y * (float) a.getAnimatedValue()));
                back.start();
                return true;
            default: return true;
        }
    }
}
