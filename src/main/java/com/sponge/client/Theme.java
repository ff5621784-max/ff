package com.sponge.client;

import net.minecraft.client.gui.DrawContext;

import java.util.List;

public final class Theme {
    /** A named pair of colours: the accent, and the colour it fades into. */
    public record Preset(String name, int primary, int secondary) {}

    public static final List<Preset> PRESETS = List.of(
            new Preset("Spiral", 0xFFD83D, 0xA970FF),
            new Preset("Lagoon", 0x2EE6C9, 0x3A7BFF),
            new Preset("Campfire", 0xFF8A2A, 0xE8344E),
            new Preset("Orchid", 0xE26BFF, 0x6A4CFF),
            new Preset("Meadow", 0x9BE84F, 0x22B573),
            new Preset("Frost", 0xC9F3FF, 0x5AA9E6),
            new Preset("Rosewater", 0xFF9EBB, 0xFF5C8A),
            new Preset("Deep Sea", 0x4D8DFF, 0x2B2F9E),
            new Preset("Lollipop", 0xFF5FD2, 0x4FE3FF),
            new Preset("Ruby", 0xFF4D5E, 0x8E1438),
            new Preset("Honey", 0xFFE08A, 0xE89A1C),
            new Preset("Moonlight", 0xF0F0F5, 0x8C93A8));

    public static final Setting<String> PRESET = Setting.choice("Theme", "Spiral",
            PRESETS.stream().map(Preset::name).toArray(String[]::new));
    public static final Setting<Integer> OPACITY = Setting.integer("Glass fill %", 18, 0, 90);
    public static final Setting<Boolean> SHOW_HUD = Setting.bool("Show HUD", true);
    public static final Setting<Boolean> ANIMATIONS = Setting.bool("Animations", true);
    public static final List<Setting<?>> ALL = List.of(PRESET, OPACITY, SHOW_HUD, ANIMATIONS);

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

    public static Preset preset() {
        for (Preset p : PRESETS) if (p.name().equals(PRESET.value())) return p;
        return PRESETS.get(0);
    }

    public static int accent() { return 0xFF000000 | preset().primary(); }

    public static int tint(int alpha) { return (alpha << 24) | preset().primary(); }

    /** Blend from the accent (t = 0) to the second theme colour (t = 1). */
    public static int blend(double t, int alpha) {
        int a = preset().primary(), b = preset().secondary(), out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = (a >> shift) & 0xFF, to = (b >> shift) & 0xFF;
            out |= (int) Math.round(from + (to - from) * t) << shift;
        }
        return (alpha << 24) | out;
    }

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
