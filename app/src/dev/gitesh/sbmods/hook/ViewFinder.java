// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2025-2026 Gitesh Raheja
package dev.gitesh.sbmods.hook;

import android.os.SystemClock;
import android.util.SparseArray;
import android.view.View;

import java.lang.ref.WeakReference;

/**
 * findViewById for code that runs before every status bar frame: remembers each result, so the tree is
 * searched only when the remembered view left the window, the root changed, or once a second (Samsung may swap a view).
 * Main thread only.
 */
final class ViewFinder {
    private static final WeakReference<View> NONE = new WeakReference<>(null);
    private final SparseArray<WeakReference<View>> found = new SparseArray<>();
    private WeakReference<View> root = NONE;
    private long at;

    View find(View r, int id) {
        if (r == null || id == 0) return null;
        long now = SystemClock.uptimeMillis();
        if (r != root.get() || now - at > 1000) { found.clear(); root = new WeakReference<>(r); at = now; }
        WeakReference<View> w = found.get(id);
        if (w == NONE) return null;
        View v = w == null ? null : w.get();
        if (v != null && v.isAttachedToWindow()) return v;
        v = r.findViewById(id);
        found.put(id, v == null ? NONE : new WeakReference<>(v));
        return v;
    }
}
