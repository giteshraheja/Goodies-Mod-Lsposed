package dev.gitesh.sbmods.pet;


import android.content.Context;
import android.graphics.ImageDecoder;
import android.graphics.drawable.Drawable;
import java.io.File;

/** Built-in avatars (sprites fetched into assets/sprites at build time) + any dex number downloaded at runtime. */
final class Pets {
    static final int[] DEX = {
        25, 150, 151, 493, 144, 145, 146, 243, 244, 245, 249, 250, 251, 382, 383, 384, 385, 386,
        483, 484, 487, 491, 643, 644, 646, 716, 717, 718, 791, 792, 800, 888, 889, 890, 1007, 1008,
        6, 94, 133, 143, 448, 658, 778, 1, 4, 7, 39, 54, 197,
        172, 26, 2, 3, 5, 8, 9, 40, 55, 92, 93, 447, 656, 657, 446, 789, 790
    };
    static final String[] NAME = {
        "Pikachu", "Mewtwo", "Mew", "Arceus", "Articuno", "Zapdos", "Moltres", "Raikou", "Entei", "Suicune", "Lugia", "Ho-Oh", "Celebi", "Kyogre", "Groudon", "Rayquaza", "Jirachi", "Deoxys",
        "Dialga", "Palkia", "Giratina", "Darkrai", "Reshiram", "Zekrom", "Kyurem", "Xerneas", "Yveltal", "Zygarde", "Solgaleo", "Lunala", "Necrozma", "Zacian", "Zamazenta", "Eternatus", "Koraidon", "Miraidon",
        "Charizard", "Gengar", "Eevee", "Snorlax", "Lucario", "Greninja", "Mimikyu", "Bulbasaur", "Charmander", "Squirtle", "Jigglypuff", "Psyduck", "Umbreon",
        "Pichu", "Raichu", "Ivysaur", "Venusaur", "Charmeleon", "Wartortle", "Blastoise", "Wigglytuff", "Golduck", "Gastly", "Haunter", "Riolu", "Froakie", "Frogadier", "Munchlax", "Cosmog", "Cosmoem"
    };

    /** Evolution with use: {from, to}. */
    private static final int[][] EVO = {
        {172, 25}, {25, 26}, {1, 2}, {2, 3}, {4, 5}, {5, 6}, {7, 8}, {8, 9}, {39, 40}, {54, 55}, {92, 93}, {93, 94},
        {447, 448}, {656, 657}, {657, 658}, {446, 143}, {133, 197}, {789, 790}, {790, 791}
    };
    static final int EVO_XP = 100;

    /** Type colour for the bubble accent. */
    static int accent(int dex) {
        int[][] t = {
            {0xFFF7D02C, 25, 26, 172, 145, 243, 644, 1008},                                   // electric
            {0xFFF95587, 150, 151, 385, 386, 791, 792, 800, 789, 790},                         // psychic
            {0xFFEE8130, 4, 5, 6, 146, 244, 250, 383, 643},                                     // fire
            {0xFF6390F0, 7, 8, 9, 54, 55, 245, 249, 382, 484, 656, 657, 658},                   // water
            {0xFF735797, 92, 93, 94, 487, 778},                                                 // ghost
            {0xFF6F35FC, 384, 483, 646, 718, 890, 1007},                                        // dragon
            {0xFF7AC74C, 1, 2, 3, 251},                                                         // grass
            {0xFF96D9D6, 144},                                                                  // ice
            {0xFFC22E28, 447, 448},                                                             // fighting
            {0xFFD685AD, 716, 39, 40},                                                          // fairy
            {0xFF705746, 491, 197, 717},                                                        // dark
            {0xFFB7B7CE, 888, 889},                                                             // steel
            {0xFFC6A86B, 493, 133, 143, 446}                                                    // normal (Arceus gold)
        };
        for (int[] g : t) for (int i = 1; i < g.length; i++) if (g[i] == dex) return g[0];
        return 0xFFFFCB05;
    }

    /** Next form, or 0 if this one does not evolve. */
    static int next(int dex) {
        for (int[] e : EVO) if (e[0] == dex) return e[1];
        return 0;
    }

    static int count() { return DEX.length; }

    static String name(int dex) {
        for (int i = 0; i < count(); i++) if (DEX[i] == dex) return NAME[i];
        return "#" + dex;
    }

    /** Short cry shown in the bubble: "Pika!" for Pikachu, first syllable otherwise. */
    static String cry(int dex) {
        String n = name(dex);
        if (dex == 25) return "Pika pika!";
        if (n.startsWith("#")) return "!";
        String s = n.replace("-", "");
        int cut = Math.min(s.length(), 4);
        return s.substring(0, cut) + "!";
    }

    static String file(int dex, boolean shiny) { return dex + (shiny ? "s" : "") + ".gif"; }

    static boolean bundled(Context c, int dex) {
        try { c.getAssets().open("pet/sprites/" + file(dex, false)).close(); return true; } catch (Exception e) { return false; }
    }

    static File downloaded(Context c, int dex, boolean shiny) {
        return new File(new File(c.getFilesDir(), "sprites"), file(dex, shiny));
    }

    /** Animated (AnimatedImageDrawable) for a GIF; null if missing. */
    static Drawable load(Context c, int dex, boolean shiny) {
        try {
            File f = downloaded(c, dex, shiny);
            ImageDecoder.Source src;
            if (f.length() > 0) src = ImageDecoder.createSource(f);
            else if (!shiny && bundled(c, dex)) src = ImageDecoder.createSource(c.getAssets(), "pet/sprites/" + file(dex, false));
            else return null;
            return ImageDecoder.decodeDrawable(src, (dec, info, s) -> dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE));
        } catch (Exception e) { return null; }
    }

    static String cryUrl(int dex) { return "https://raw.githubusercontent.com/PokeAPI/cries/main/cries/pokemon/latest/" + dex + ".ogg"; }

    static File cryFile(Context c, int dex) { return new File(new File(c.getFilesDir(), "cries"), dex + ".ogg"); }

    static boolean cryBundled(Context c, int dex) {
        try { c.getAssets().open("pet/cries/" + dex + ".ogg").close(); return true; } catch (Exception e) { return false; }
    }

    /** Download sprite (and cry) for a dex number not bundled; blocking, call off the main thread. */
    static boolean fetch(Context c, int dex, boolean shiny) {
        boolean ok = downloaded(c, dex, shiny).length() > 0 || (!shiny && bundled(c, dex));
        if (!ok) for (String u : urls(dex, shiny)) if (Net.get(u, downloaded(c, dex, shiny))) { ok = true; break; }
        if (!cryBundled(c, dex) && cryFile(c, dex).length() == 0) Net.get(cryUrl(dex), cryFile(c, dex));
        return ok;
    }

    /** Animated Showdown GIF first, still HOME render as fallback (newest Pokémon have no GIF). */
    static String[] urls(int dex, boolean shiny) {
        String b = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/";
        String s = shiny ? "shiny/" : "";
        return new String[]{b + "showdown/" + s + dex + ".gif", b + "home/" + s + dex + ".png"};
    }

    private Pets() {}
}
