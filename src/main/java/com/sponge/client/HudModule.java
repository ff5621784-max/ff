package com.sponge.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.List;
import java.util.function.Function;

/** A draggable on-screen widget. Position is stored as a fraction of the screen. */
public class HudModule extends Module {
    private final Function<MinecraftClient, List<String>> lines;
    public double x;
    public double y;
    private final double defaultX;
    private final double defaultY;
    private int width = 40;
    private int height = 12;

    public HudModule(String name, String description, boolean on, double x, double y,
                     Function<MinecraftClient, List<String>> lines) {
        this(name, Category.HUD, description, on, x, y, lines);
    }

    public HudModule(String name, Category category, String description, boolean on, double x, double y,
                     Function<MinecraftClient, List<String>> lines) {
        super(name, category, description, on);
        this.x = this.defaultX = x;
        this.y = this.defaultY = y;
        this.lines = lines;
    }

    public int width() { return width; }
    public int height() { return height; }
    public int left(int screenWidth) { return (int) (x * Math.max(0, screenWidth - width)); }
    public int top(int screenHeight) { return (int) (y * Math.max(0, screenHeight - height)); }

    @Override
    public void reset() {
        super.reset();
        x = defaultX;
        y = defaultY;
    }

    public void render(MinecraftClient client, DrawContext context) {
        draw(client, context, lines.apply(client));
    }

    protected void draw(MinecraftClient client, DrawContext context, List<String> text) {
        draw(client, context, text, 10);
    }

    protected void draw(MinecraftClient client, DrawContext context, List<String> text, int rowHeight) {
        if (text.isEmpty()) return;
        width = 8;
        for (String line : text) width = Math.max(width, client.textRenderer.getWidth(line) + 8);
        height = text.size() * rowHeight + 4;
        int left = left(context.getScaledWindowWidth());
        int top = top(context.getScaledWindowHeight());
        Theme.glass(context, left, top, left + width, top + height);
        context.fill(left, top, left + 2, top + height, Theme.accent());
        for (int i = 0; i < text.size(); i++) {
            int textY = top + 3 + i * rowHeight + (rowHeight - 10) / 2;
            context.drawTextWithShadow(client.textRenderer, text.get(i), left + 5, textY, 0xFFFFFFFF);
        }
    }
}
