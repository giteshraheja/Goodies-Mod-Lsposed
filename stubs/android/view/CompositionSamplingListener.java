package android.view;

import android.graphics.Rect;
import java.util.concurrent.Executor;

/** Compile-only stub of the hidden framework class (SurfaceFlinger median-luma sampling). */
public abstract class CompositionSamplingListener {
    public CompositionSamplingListener(Executor executor) {}
    public void destroy() {}
    public abstract void onSampleCollected(float medianLuma);
    public static void register(CompositionSamplingListener l, int displayId, SurfaceControl stopLayer, Rect area) {}
    public static void unregister(CompositionSamplingListener l) {}
}
