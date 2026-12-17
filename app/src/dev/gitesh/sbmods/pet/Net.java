package dev.gitesh.sbmods.pet;


import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

final class Net {
    /** Downloads url to f (atomic rename). Blocking. */
    static boolean get(String url, File f) {
        try {
            f.getParentFile().mkdirs();
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(20000);
            try {
                if (c.getResponseCode() != 200) return false;
                File tmp = new File(f.getPath() + ".part");
                try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[16384]; int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                return tmp.renameTo(f);
            } finally { c.disconnect(); }
        } catch (Exception e) { return false; }
    }

    private Net() {}
}
