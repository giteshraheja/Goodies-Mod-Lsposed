package dev.gitesh.sbmods.pet;


import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Session team: each Claude Code project gets its own Pokémon (up to 6 in the party), so you see which one needs you. */
final class Team {
    private static final int[] POOL = {6, 150, 448, 94, 384, 658, 133, 249, 493, 644};
    private static final String K = "team:";

    /** Pokémon for this event: the project's team member, else your main pet. */
    static int dexFor(Context c, Ev e) {
        SharedPreferences p = Prefs.get(c);
        int main = p.getInt(Prefs.DEX, 25);
        if (!p.getBoolean(Prefs.TEAM, true) || e == null || !"cc".equals(e.src)) return main;
        String proj = e.title;
        if (proj == null || proj.isEmpty() || "cc".equals(proj) || "test".equals(proj)) return main;
        int d = p.getInt(K + proj, 0);
        if (d != 0) return d;
        List<Integer> used = new ArrayList<>();
        used.add(main);
        for (Map.Entry<String, ?> en : p.getAll().entrySet())
            if (en.getKey().startsWith(K) && en.getValue() instanceof Integer) used.add((Integer) en.getValue());
        if (used.size() == 1) { p.edit().putInt(K + proj, main).apply(); return main; }   // first project: your main pet
        for (int x : POOL) if (!used.contains(x)) { p.edit().putInt(K + proj, x).apply(); return x; }
        return main;
    }

    static List<String[]> members(Context c) {
        List<String[]> out = new ArrayList<>();
        for (Map.Entry<String, ?> en : Prefs.get(c).getAll().entrySet())
            if (en.getKey().startsWith(K) && en.getValue() instanceof Integer)
                out.add(new String[]{en.getKey().substring(K.length()), String.valueOf(en.getValue())});
        out.sort((a, b) -> a[0].compareToIgnoreCase(b[0]));
        return out;
    }

    static void set(Context c, String project, int dex) { Prefs.get(c).edit().putInt(K + project, dex).apply(); }

    private Team() {}
}
