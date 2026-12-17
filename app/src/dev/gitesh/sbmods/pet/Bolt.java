package dev.gitesh.sbmods.pet;


import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;
import java.util.Random;

/** Thunderbolt burst around the pet. Drawn only while it plays (~1.3 s), then the window is removed. */
final class Bolt extends View {
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG), core = new Paint(Paint.ANTI_ALIAS_FLAG),
        halo = new Paint(Paint.ANTI_ALIAS_FLAG), flash = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path[] paths = new Path[6];
    private final Random rnd = new Random();
    private float t;
    private int color = 0xFFFFE14D;
    private ValueAnimator va;
    private int lastSeg = -1;

    Bolt(Context c) {
        super(c);
        float d = c.getResources().getDisplayMetrics().density;
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeWidth(7 * d);
        glow.setStrokeJoin(Paint.Join.MITER);
        glow.setMaskFilter(new BlurMaskFilter(6 * d, BlurMaskFilter.Blur.NORMAL));
        core.setStyle(Paint.Style.STROKE);
        core.setStrokeWidth(2.4f * d);
        core.setStrokeJoin(Paint.Join.MITER);
        core.setColor(0xFFFFFFFF);
        setLayerType(LAYER_TYPE_SOFTWARE, null); // blur mask filter
        for (int i = 0; i < paths.length; i++) paths[i] = new Path();
    }

    void play(int color, int strikes, Runnable end) {
        this.color = color;
        glow.setColor(color);
        if (va != null) va.cancel();
        va = ValueAnimator.ofFloat(0f, strikes);
        va.setDuration(420L * strikes);
        va.setInterpolator(new LinearInterpolator());
        va.addUpdateListener(a -> { t = (float) a.getAnimatedValue(); invalidate(); });
        va.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) { t = -1; invalidate(); if (end != null) end.run(); }
        });
        lastSeg = -1;
        va.start();
    }

    void cancel() { if (va != null) va.cancel(); }

    private void regen(float w, float h) {
        float cx = w / 2f, cy = h / 2f, r0 = Math.min(w, h) * 0.30f, r1 = Math.min(w, h) * 0.49f;
        for (int i = 0; i < paths.length; i++) {
            Path p = paths[i];
            p.reset();
            double a = (Math.PI * 2 * i / paths.length) + rnd.nextFloat() * 0.6 - 0.3;
            float x = (float) (cx + Math.cos(a) * r0), y = (float) (cy + Math.sin(a) * r0);
            p.moveTo(x, y);
            int seg = 4;
            for (int s = 1; s <= seg; s++) {
                float rr = r0 + (r1 - r0) * s / seg;
                double aa = a + (rnd.nextFloat() - 0.5f) * 0.55f;
                p.lineTo((float) (cx + Math.cos(aa) * rr), (float) (cy + Math.sin(aa) * rr));
            }
        }
    }

    @Override protected void onDraw(Canvas c) {
        if (t < 0) return;
        float w = getWidth(), h = getHeight();
        int seg = (int) t;
        float f = t - seg;                   // 0..1 inside one strike
        if (seg != lastSeg) { regen(w, h); lastSeg = seg; }
        // halo: quick flash then fade
        float a = f < 0.15f ? f / 0.15f : Math.max(0f, 1f - (f - 0.15f) / 0.85f);
        int ac = (int) (a * 150);
        halo.setShader(new RadialGradient(w / 2f, h / 2f, Math.min(w, h) / 2f,
            new int[]{(ac << 24) | (color & 0xFFFFFF), (ac / 3 << 24) | (color & 0xFFFFFF), 0}, new float[]{0.2f, 0.6f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(w / 2f, h / 2f, Math.min(w, h) / 2f, halo);
        if (f < 0.55f) {
            int alpha = (int) (255 * (1f - f / 0.55f));
            glow.setAlpha(alpha);
            core.setAlpha(alpha);
            for (Path p : paths) { c.drawPath(p, glow); c.drawPath(p, core); }
        }
        if (f < 0.08f) { flash.setColor(0x55FFFFFF); c.drawCircle(w / 2f, h / 2f, Math.min(w, h) * 0.32f, flash); }
    }
}
