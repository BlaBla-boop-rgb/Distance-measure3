package de.streckenmesser;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;

/** Speichert die Strecken in .minecraft/config/streckenmesser.json */
public final class Speicher {

    /** Eine gespeicherte Strecke */
    public static class Strecke {
        public String name;
        public int sx, sy, sz;
        public int ex, ey, ez;

        public Strecke() {}

        public Strecke(String name, BlockPos s, BlockPos e) {
            this.name = name;
            setze(s, e);
        }

        public void setze(BlockPos s, BlockPos e) {
            sx = s.getX(); sy = s.getY(); sz = s.getZ();
            ex = e.getX(); ey = e.getY(); ez = e.getZ();
        }

        public BlockPos start() { return new BlockPos(sx, sy, sz); }
        public BlockPos ende() { return new BlockPos(ex, ey, ez); }

        public int laenge() {
            return Math.max(Math.abs(ex - sx), Math.max(Math.abs(ey - sy), Math.abs(ez - sz))) + 1;
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static List<Strecke> strecken = null;

    private Speicher() {}

    private static Path datei() {
        return FabricLoader.getInstance().getConfigDir().resolve("streckenmesser.json");
    }

    public static List<Strecke> alle() {
        if (strecken == null) laden();
        return strecken;
    }

    private static void laden() {
        strecken = new ArrayList<>();
        Path p = datei();
        if (!Files.exists(p)) return;
        try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
            List<Strecke> geladen = GSON.fromJson(r, new TypeToken<List<Strecke>>() {}.getType());
            if (geladen != null) strecken.addAll(geladen);
        } catch (Exception e) {
            System.err.println("[Streckenmesser] Konnte Strecken nicht laden: " + e);
        }
    }

    public static void speichern() {
        try {
            Files.createDirectories(datei().getParent());
            try (Writer w = Files.newBufferedWriter(datei(), StandardCharsets.UTF_8)) {
                GSON.toJson(alle(), w);
            }
        } catch (Exception e) {
            System.err.println("[Streckenmesser] Konnte Strecken nicht speichern: " + e);
        }
    }

    public static void loeschen(int index) {
        if (index < 0 || index >= alle().size()) return;
        alle().remove(index);
        speichern();
        // Index der gerade bearbeiteten Strecke anpassen
        if (Messung.bearbeitet == index) {
            Messung.bearbeitet = -1;
        } else if (Messung.bearbeitet > index) {
            Messung.bearbeitet--;
        }
    }
}
