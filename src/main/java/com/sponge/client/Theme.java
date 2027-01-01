package com.sponge.client;

import java.util.List;

public final class Theme {
    public static final Setting<String> ACCENT =
            Setting.choice("Accent", "Yellow", "Yellow", "Orange", "Red", "Pink", "Purple", "Blue", "Cyan", "Green", "White");
    public static final Setting<Integer> OPACITY = Setting.integer("Panel opacity %", 55, 15, 95);
    public static final Setting<Boolean> SHOW_HUD = Setting.bool("Show HUD", true);
    public static final Setting<Boolean> ANIMATIONS = Setting.bool("Animations", true);
    public static final List<Setting<?>> ALL = List.of(ACCENT, OPACITY, SHOW_HUD, ANIMATIONS);

    private Theme() {}

    public static int rgb(String name) {
        return switch (name) {
            case "Orange" -> 0xFF9F1C;
            case "Red" -> 0xFF4D4D;
            case "Pink" -> 0xFF6FB5;
            case "Purple" -> 0xA970FF;
            case "Blue" -> 0x4D8DFF;
            case "Cyan" -> 0x3DE0E0;
            case "Green" -> 0x5BE36A;
            case "White" -> 0xF0F0F0;
            default -> 0xFFD83D;
        };
    }

    public static int accent() { return 0xFF000000 | rgb(ACCENT.value()); }

    public static int tint(int alpha) { return (alpha << 24) | rgb(ACCENT.value()); }

    /** Dark translucent backing, so white text stays readable on any accent. */
    public static int panel() { return ((OPACITY.value() * 255 / 100) << 24) | 0x14120A; }
}
