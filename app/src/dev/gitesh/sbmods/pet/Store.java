package dev.gitesh.sbmods.pet;


import android.content.Context;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Full replies for the viewer and the history list: files/replies/<id>.txt, newest 30 kept. Live events (with intents) in memory. */
final class Store {
    static final Map<String, Ev> live = new HashMap<>();
    static final int KEEP = 200;   // a busy day of replies, for the nightly recap and history

    static File dir(Context c) {
        File d = new File(c.getFilesDir(), "replies");
        d.mkdirs();
        return d;
    }

    static void save(Context c, Ev e) {
        synchronized (live) {
            live.put(e.id, e);
            if (live.size() > KEEP) {
                String oldest = null; long t = Long.MAX_VALUE;
                for (Ev x : live.values()) if (x.at < t) { t = x.at; oldest = x.id; }
                live.remove(oldest);
            }
        }
        try {
            String head = e.state + "\t" + e.src + "\t" + e.title.replace('\t', ' ') + "\t" + (e.pkg == null ? "" : e.pkg) + "\t" + e.at + "\t" + e.sid
                + "\t" + (e.change == null ? "" : e.change) + "\n";
            try (FileOutputStream o = new FileOutputStream(new File(dir(c), e.id + ".txt"))) {
                o.write((head + e.full).getBytes(StandardCharsets.UTF_8));
            }
            File[] fs = dir(c).listFiles();
            if (fs != null && fs.length > KEEP) {
                Arrays.sort(fs, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
                for (int i = KEEP; i < fs.length; i++) fs[i].delete();
            }
        } catch (Exception ignored) {}
    }

    static Ev load(Context c, String id) {
        synchronized (live) { Ev e = live.get(id); if (e != null) return e; }
        try {
            File f = new File(dir(c), id + ".txt");
            byte[] b = new byte[(int) f.length()];
            try (FileInputStream in = new FileInputStream(f)) { int n = 0; while (n < b.length) { int r = in.read(b, n, b.length - n); if (r < 0) break; n += r; } }
            String s = new String(b, StandardCharsets.UTF_8);
            int nl = s.indexOf('\n');
            String[] h = s.substring(0, nl).split("\t", -1);
            Ev e = new Ev(h[0], h[1], h[2], s.substring(nl + 1), h[3].isEmpty() ? null : h[3], null, null, h.length > 5 ? h[5] : null, Long.parseLong(h[4]));
            if (h.length > 6 && !h[6].isEmpty()) e.change = h[6];
            return e;
        } catch (Exception e) { return null; }
    }

    /** Newest first. */
    static List<Ev> recent(Context c, int max) {
        List<Ev> out = new ArrayList<>();
        File[] fs = dir(c).listFiles();
        if (fs == null) return out;
        Arrays.sort(fs, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (File f : fs) {
            if (out.size() >= max) break;
            String n = f.getName();
            if (!n.endsWith(".txt")) continue;
            Ev e = load(c, n.substring(0, n.length() - 4));
            if (e != null) out.add(e);
        }
        return out;
    }

    private Store() {}
}
