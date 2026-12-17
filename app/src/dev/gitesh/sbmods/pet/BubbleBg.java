package dev.gitesh.sbmods.pet;


import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Speech bubble: rounded card with a small tail pointing at the pet, soft shadow, thin accent outline. */
final class BubbleBg extends Drawable {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float r, tail, shadow;
    private boolean tailRight = true;
    private float tailY = -1;

    BubbleBg(float density) {
        r = 20 * density;
        tail = 9 * density;
        shadow = 10 * density;
        fill.setStyle(Paint.Style.FILL);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(1.2f * density);
    }

    /** Space to leave around the content: shadow on every side, plus the tail on one side. */
    float tail() { return tail; }
    float shadow() { return shadow; }

    void style(int bg, int accent, boolean dark) {
        fill.setColor(bg);
        fill.setShadowLayer(shadow * 0.8f, 0, shadow * 0.25f, dark ? 0x66000000 : 0x33000000);
        line.setColor((accent & 0x00FFFFFF) | (dark ? 0x80000000 : 0x99000000));
        invalidateSelf();
    }

    void tail(boolean right, float y) { tailRight = right; tailY = y; invalidateSelf(); }

    @Override public void draw(Canvas c) {
        RectF b = new RectF(getBounds());
        b.inset(shadow, shadow);
        if (tailRight) b.right -= tail; else b.left += tail;
        float ty = tailY < 0 ? b.centerY() : Math.max(b.top + r, Math.min(b.bottom - r, tailY));
        path.reset();
        path.addRoundRect(b, r, r, Path.Direction.CW);
        Path t = new Path();
        if (tailRight) { t.moveTo(b.right - 1, ty - tail); t.lineTo(b.right + tail, ty); t.lineTo(b.right - 1, ty + tail); }
        else { t.moveTo(b.left + 1, ty - tail); t.lineTo(b.left - tail, ty); t.lineTo(b.left + 1, ty + tail); }
        t.close();
        path.op(t, Path.Op.UNION);
        c.drawPath(path, fill);
        c.drawPath(path, line);
    }

    @Override public void setAlpha(int a) { fill.setAlpha(a); line.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter cf) { fill.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
