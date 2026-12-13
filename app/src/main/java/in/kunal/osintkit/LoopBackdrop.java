package in.kunal.osintkit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

/**
 * Decorative background: concentric loops and symmetric spokes, rotating slowly.
 * Costs a handful of canvas primitives every 40 ms and nothing else — the cards
 * above it are opaque, so the work stays inside this view.
 */
public class LoopBackdrop extends View {

    private static final long FRAME_MS = 40;

    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint spoke = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float phase = 0f;
    private boolean running = false;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) {
                return;
            }
            phase += 0.014f;
            if (phase > (float) (Math.PI * 2)) {
                phase -= (float) (Math.PI * 2);
            }
            invalidate();
            postDelayed(this, FRAME_MS);
        }
    };

    public LoopBackdrop(Context context) {
        super(context);
        init(context);
    }

    public LoopBackdrop(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public LoopBackdrop(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        init(context);
    }

    private void init(Context context) {
        float density = getResources().getDisplayMetrics().density;
        int accent = ContextCompat.getColor(context, R.color.accent);

        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(density);
        ring.setColor(accent);

        spoke.setStyle(Paint.Style.STROKE);
        spoke.setStrokeWidth(density);
        spoke.setColor(accent);
    }

    public void start() {
        if (running) {
            return;
        }
        running = true;
        postDelayed(tick, FRAME_MS);
    }

    public void stop() {
        running = false;
        removeCallbacks(tick);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) {
            return;
        }

        float cx = w / 2f;
        float cy = h * 0.40f;
        float max = Math.max(w, h) * 0.78f;

        int rings = 7;
        for (int i = rings; i >= 1; i--) {
            ring.setAlpha(8 + (rings - i) * 3);
            canvas.drawCircle(cx, cy, max * i / rings, ring);
        }

        spoke.setAlpha(14);
        int spokes = 10;
        for (int i = 0; i < spokes; i++) {
            double a = phase + i * (Math.PI * 2 / spokes);
            float x = (float) (cx + Math.cos(a) * max);
            float y = (float) (cy + Math.sin(a) * max);
            canvas.drawLine(cx, cy, x, y, spoke);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        start();
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }
}
