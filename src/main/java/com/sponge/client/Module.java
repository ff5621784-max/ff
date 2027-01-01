package com.sponge.client;

import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Module {
    private final String name;
    private final Category category;
    private final String description;
    private final List<Setting<?>> settings = new ArrayList<>();
    private final boolean enabledByDefault;
    private boolean enabled;
    private int keyCode = -1;

    public Module(String name, Category category, String description) {
        this(name, category, description, false);
    }

    public Module(String name, Category category, String description, boolean enabledByDefault) {
        this.name = name;
        this.category = category;
        this.description = description;
        this.enabledByDefault = enabledByDefault;
        this.enabled = enabledByDefault;
    }

    public String name() { return name; }
    public Category category() { return category; }
    public String description() { return description; }
    public boolean enabled() { return enabled; }
    public int keyCode() { return keyCode; }
    public void setKeyCode(int keyCode) { this.keyCode = keyCode; }
    public List<Setting<?>> settings() { return Collections.unmodifiableList(settings); }

    protected <T> Setting<T> add(Setting<T> setting) {
        settings.add(setting);
        return setting;
    }

    public void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        MinecraftClient client = MinecraftClient.getInstance();
        if (value) onEnable(client); else onDisable(client);
    }

    public void reset() {
        setEnabled(enabledByDefault);
        keyCode = -1;
        settings.forEach(Setting::reset);
    }

    protected void onEnable(MinecraftClient client) {}
    protected void onDisable(MinecraftClient client) {}
    /** Called every client tick while enabled and in a world. */
    public void tick(MinecraftClient client) {}
}
