package com.sponge.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final class ModuleData {
        boolean enabled;
        int key = -1;
        Double x, y;
        Map<String, String> settings = new LinkedHashMap<>();
    }

    private static final class Data {
        Map<String, ModuleData> modules = new LinkedHashMap<>();
        Map<String, String> theme = new LinkedHashMap<>();
        List<Modules.Waypoints.Point> waypoints;
    }

    private Config() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("spiral-client.json");
    }

    /** @param includeWaypoints false for shared exports, so coordinates are never copied out. */
    public static String toJson(boolean includeWaypoints) {
        Data data = new Data();
        for (Module m : SpongeClient.MODULES.all()) {
            ModuleData d = new ModuleData();
            d.enabled = m.enabled();
            d.key = m.keyCode();
            if (m instanceof HudModule hud) { d.x = hud.x; d.y = hud.y; }
            for (Setting<?> s : m.settings()) d.settings.put(s.name(), String.valueOf(s.value()));
            data.modules.put(m.name(), d);
            if (includeWaypoints && m instanceof Modules.Waypoints w) data.waypoints = w.points;
        }
        for (Setting<?> s : Theme.ALL) data.theme.put(s.name(), String.valueOf(s.value()));
        return GSON.toJson(data);
    }

    /** @return false if the text is not a SPIRAL config. */
    public static boolean fromJson(String json) {
        try {
            Data data = GSON.fromJson(json, Data.class);
            if (data == null || data.modules == null || data.modules.isEmpty()) return false;
            for (Module m : SpongeClient.MODULES.all()) {
                ModuleData d = data.modules.get(m.name());
                if (d != null) {
                    m.setKeyCode(d.key);
                    if (d.settings != null) {
                        for (Setting<?> s : m.settings()) {
                            String v = d.settings.get(s.name());
                            if (v != null) s.load(v);
                        }
                    }
                    if (m instanceof HudModule hud && d.x != null && d.y != null) {
                        hud.x = Math.max(0, Math.min(1, d.x));
                        hud.y = Math.max(0, Math.min(1, d.y));
                    }
                    m.setEnabled(d.enabled);
                }
                if (m instanceof Modules.Waypoints w && data.waypoints != null) {
                    w.points.clear();
                    data.waypoints.stream()
                            .filter(p -> p != null && p.world() != null && p.dimension() != null)
                            .forEach(w.points::add);
                }
            }
            if (data.theme != null) {
                for (Setting<?> s : Theme.ALL) {
                    String v = data.theme.get(s.name());
                    if (v != null) s.load(v);
                }
            }
            return true;
        } catch (RuntimeException e) {
            SpongeClient.LOGGER.warn("Could not read config", e);
            return false;
        }
    }

    public static void save() {
        try {
            Path temp = file().resolveSibling("spiral-client.json.tmp");
            Files.writeString(temp, toJson(true));
            Files.move(temp, file(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            SpongeClient.LOGGER.warn("Could not save config", e);
        }
    }

    public static void load() {
        try {
            // Carry over keybinds and waypoints saved under the old name.
            Path old = file().resolveSibling("sponge-client.json");
            if (!Files.exists(file()) && Files.exists(old)) Files.copy(old, file());
            if (Files.exists(file()) && !fromJson(Files.readString(file()))) {
                // Keep the unreadable file instead of overwriting it on the next save.
                Files.copy(file(), file().resolveSibling("spiral-client.json.bad"), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            SpongeClient.LOGGER.warn("Could not load config", e);
        }
    }
}
