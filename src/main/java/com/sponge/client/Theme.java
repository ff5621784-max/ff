package com.sponge.client;

import net.minecraft.client.gui.DrawContext;

import java.util.List;

public final class Theme {
    public static final Setting<String> ACCENT =
            Setting.choice("Accent", "Yellow", "Yellow", "Orange", "Red", "Pink", "Purple", "Blue", "Cyan", "Green", "White");
    public static final Setting<Integer> OPACITY = Setting.integer("Glass fill %", 18, 0, 90);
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

    /** Faint smoked backing; the world stays visible and text has its own shadow. */
    public static int panel() { return ((OPACITY.value() * 255 / 100) << 24) | 0x10141C; }

    /** A see-through pane: light wash, accent tint, bright top edge and a thin rim. */
    public static void glass(DrawContext context, int x1, int y1, int x2, int y2) {
        context.fill(x1, y1, x2, y2, panel());
        context.fillGradient(x1, y1, x2, y2, tint(34), tint(8));
        context.fillGradient(x1, y1, x2, Math.min(y2, y1 + 12), 0x30FFFFFF, 0x00FFFFFF);
        context.fill(x1, y1, x2, y1 + 1, 0x70FFFFFF);
        context.fill(x1, y2 - 1, x2, y2, 0x28FFFFFF);
        context.fill(x1, y1 + 1, x1 + 1, y2 - 1, 0x38FFFFFF);
        context.fill(x2 - 1, y1 + 1, x2, y2 - 1, 0x38FFFFFF);
    }
}
