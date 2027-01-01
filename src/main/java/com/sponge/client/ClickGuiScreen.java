package com.sponge.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public final class ClickGuiScreen extends Screen {
    private static final int ROW = 16;
    private static final int SIDE = 76;
    private static final int LIST = 130;

    /** A clickable rectangle, rebuilt every frame so drawing and input always agree. */
    private interface Action { void run(int button); }
    private record Hit(int x1, int y1, int x2, int y2, Action action) {
        boolean contains(double x, double y) { return x >= x1 && x < x2 && y >= y1 && y < y2; }
    }

    private static Category category = Category.HUD;
    private static Module selected;

    private final List<Hit> hits = new ArrayList<>();
    private final long opened = System.currentTimeMillis();
    private int mouseX, mouseY;
    private int left, top, boxWidth, boxHeight;
    private int listScroll, settingScroll;
    private boolean binding;
    private Setting<?> sliding;
    private int sliderX, sliderWidth;
    private HudModule dragging;
    private int dragOffsetX, dragOffsetY;
    private String status = "";

    public ClickGuiScreen() { super(Text.literal("SPONGE CLIENT")); }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void removed() { Config.save(); }

    // The default background (blur plus dim) is drawn before this, giving the frosted-glass look.
    @Override
    public void render(DrawContext context, int mx, int my, float delta) {
        mouseX = mx;
        mouseY = my;
        hits.clear();

        // Enabled HUD widgets are shown behind the window so they can be dragged.
        if (client.player != null && Theme.SHOW_HUD.value()) {
            for (Module m : SpongeClient.MODULES.all()) {
                if (m instanceof HudModule hud && m.enabled()) hud.render(client, context);
            }
        }

        boxWidth = Math.min(440, width - 16);
        boxHeight = Math.min(250, height - 16);
        left = (width - boxWidth) / 2;
        top = (height - boxHeight) / 2;
        if (Theme.ANIMATIONS.value()) {
            double t = Math.min(1, (System.currentTimeMillis() - opened) / 180.0);
            top += (int) ((1 - t) * (1 - t) * 20);
        }

        context.fill(left, top, left + boxWidth, top + boxHeight, Theme.panel());
        context.fill(left, top, left + boxWidth, top + boxHeight, Theme.tint(28));
        context.fill(left, top, left + boxWidth, top + 2, Theme.accent());
        context.drawTextWithShadow(textRenderer, "SPONGE CLIENT", left + 8, top + 8, Theme.accent());

        drawSidebar(context);
        int bodyTop = top + 24;
        int bodyBottom = top + boxHeight - 16;
        int x = left + SIDE;
        switch (category) {
            case THEME -> drawSettings(context, Theme.ALL, x + 6, bodyTop, left + boxWidth - 6, bodyBottom);
            case CONFIGS -> drawConfigs(context, x + 6, bodyTop);
            default -> {
                drawModules(context, x, bodyTop, x + LIST, bodyBottom);
                drawDetails(context, x + LIST + 8, bodyTop, left + boxWidth - 6, bodyBottom);
            }
        }

        String footer = status.isEmpty() ? "Right-click a module for settings. Drag HUD boxes to move them." : status;
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(footer, boxWidth - 16),
                left + 8, top + boxHeight - 12, 0xFFBBBBBB);
    }

    private void drawSidebar(DrawContext context) {
        int y = top + 24;
        for (Category c : Category.values()) {
            button(context, left + 4, y, left + SIDE - 4, c.title, c == category, b -> {
                category = c;
                selected = null;
                listScroll = 0;
                settingScroll = 0;
            });
            y += ROW + 2;
        }
    }

    private void button(DrawContext context, int x1, int y, int x2, String label, boolean active, Action action) {
        Hit hit = new Hit(x1, y, x2, y + ROW, action);
        if (active) context.fill(x1, y, x2, y + ROW, Theme.tint(90));
        else if (hit.contains(mouseX, mouseY)) context.fill(x1, y, x2, y + ROW, 0x30FFFFFF);
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(label, x2 - x1 - 8), x1 + 4, y + 4,
                active ? Theme.accent() : 0xFFEEEEEE);
        hits.add(hit);
    }

    private void drawModules(DrawContext context, int x1, int y1, int x2, int y2) {
        List<Module> modules = SpongeClient.MODULES.byCategory(category);
        listScroll = Math.max(0, Math.min(listScroll, modules.size() - (y2 - y1) / ROW));
        int y = y1;
        for (int i = listScroll; i < modules.size() && y + ROW <= y2; i++, y += ROW) {
            Module m = modules.get(i);
            button(context, x1, y, x2 - 20, m.name(), m == selected, b -> {
                if (b == 0) m.setEnabled(!m.enabled());
                select(m);
            });
            // On/off switch
            int sx = x2 - 18;
            context.fill(sx, y + 4, sx + 16, y + 12, m.enabled() ? Theme.accent() : 0xFF555555);
            int knob = m.enabled() ? sx + 9 : sx + 1;
            context.fill(knob, y + 5, knob + 6, y + 11, 0xFF111111);
            hits.add(new Hit(sx, y, x2, y + ROW, b -> {
                m.setEnabled(!m.enabled());
                select(m);
            }));
        }
    }

    private void select(Module m) {
        if (selected != m) settingScroll = 0;
        selected = m;
        binding = false;
    }

    private void drawDetails(DrawContext context, int x1, int y1, int x2, int y2) {
        if (selected == null || selected.category() != category) {
            context.drawTextWithShadow(textRenderer, "Select a module", x1, y1 + 4, 0xFF999999);
            return;
        }
        Module m = selected;
        context.drawTextWithShadow(textRenderer, m.name(), x1, y1 + 2, Theme.accent());
        int y = y1 + 14;
        for (var line : textRenderer.wrapLines(Text.literal(m.description()), x2 - x1)) {
            context.drawTextWithShadow(textRenderer, line, x1, y, 0xFFBBBBBB);
            y += 10;
        }
        y += 4;
        String key = m.keyCode() < 0 ? "none"
                : InputUtil.Type.KEYSYM.createFromCode(m.keyCode()).getLocalizedText().getString();
        button(context, x1, y, x2, binding ? "Press a key (Esc to clear)" : "Keybind: " + key, binding,
                b -> binding = true);
        drawSettings(context, m.settings(), x1, y + ROW + 2, x2, y2);
    }

    private void drawSettings(DrawContext context, List<Setting<?>> settings, int x1, int y1, int x2, int y2) {
        settingScroll = Math.max(0, Math.min(settingScroll, settings.size() - (y2 - y1) / ROW));
        int y = y1;
        for (int i = settingScroll; i < settings.size() && y + ROW <= y2; i++, y += ROW) {
            Setting<?> s = settings.get(i);
            boolean slider = s.type() == Setting.Type.INTEGER || s.type() == Setting.Type.DECIMAL;
            if (slider) {
                context.fill(x1, y + ROW - 3, x2, y + ROW - 1, 0x60FFFFFF);
                context.fill(x1, y + ROW - 3, x1 + (int) ((x2 - x1) * s.fraction()), y + ROW - 1, Theme.accent());
            }
            String value = s.type() == Setting.Type.BOOLEAN ? ((Boolean) s.value() ? "ON" : "OFF") : String.valueOf(s.value());
            context.drawTextWithShadow(textRenderer, s.name(), x1 + 2, y + 3, 0xFFEEEEEE);
            context.drawTextWithShadow(textRenderer, value, x2 - textRenderer.getWidth(value) - 2, y + 3, Theme.accent());
            hits.add(new Hit(x1, y, x2, y + ROW, b -> {
                if (slider) {
                    sliding = s;
                    sliderX = x1;
                    sliderWidth = x2 - x1;
                    s.setFraction((mouseX - x1) / (double) sliderWidth);
                } else {
                    s.cycle(b == 1 ? -1 : 1);
                }
            }));
        }
    }

    private void drawConfigs(DrawContext context, int x, int y) {
        int x2 = x + 180;
        button(context, x, y, x2, "Save now", false, b -> {
            Config.save();
            status = "Saved.";
        });
        button(context, x, y + 20, x2, "Copy config to clipboard", false, b -> {
            client.keyboard.setClipboard(Config.toJson(false));
            status = "Copied (waypoints not included).";
        });
        button(context, x, y + 40, x2, "Import from clipboard", false, b ->
                status = Config.fromJson(client.keyboard.getClipboard())
                        ? "Imported." : "Clipboard does not hold a SPONGE config.");
        button(context, x, y + 60, x2, "Reset modules and theme", false, b -> {
            SpongeClient.MODULES.all().forEach(Module::reset);
            Theme.ALL.forEach(Setting::reset);
            status = "Reset to defaults.";
        });
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        for (Hit hit : List.copyOf(hits)) {
            if (hit.contains(mouseX, mouseY)) {
                status = "";
                hit.action().run(click.button());
                return true;
            }
        }
        boolean inWindow = mouseX >= left && mouseX < left + boxWidth && mouseY >= top && mouseY < top + boxHeight;
        if (!inWindow && Theme.SHOW_HUD.value()) {
            for (Module m : SpongeClient.MODULES.all()) {
                if (!(m instanceof HudModule hud) || !m.enabled()) continue;
                int hx = hud.left(width), hy = hud.top(height);
                if (mouseX >= hx && mouseX < hx + hud.width() && mouseY >= hy && mouseY < hy + hud.height()) {
                    dragging = hud;
                    dragOffsetX = mouseX - hx;
                    dragOffsetY = mouseY - hy;
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        // Positions are refreshed in render(), so this trails the cursor by at most one frame.
        return sliding != null || dragging != null;
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (sliding != null) sliding.setFraction((x - sliderX) / sliderWidth);
        if (dragging != null) move(x, y);
    }

    private void move(double x, double y) {
        dragging.x = Math.max(0, Math.min(1, (x - dragOffsetX) / Math.max(1, width - dragging.width())));
        dragging.y = Math.max(0, Math.min(1, (y - dragOffsetY) / Math.max(1, height - dragging.height())));
    }

    @Override
    public void tick() {
        if (sliding != null) sliding.setFraction((mouseX - sliderX) / (double) sliderWidth);
        if (dragging != null) move(mouseX, mouseY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (sliding != null) sliding.setFraction((mouseX - sliderX) / (double) sliderWidth);
        if (dragging != null) move(mouseX, mouseY);
        sliding = null;
        dragging = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        int step = vertical > 0 ? -1 : 1;
        if (category != Category.THEME && x < left + SIDE + LIST) listScroll += step;
        else settingScroll += step;
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.getKeycode();
        if (binding && selected != null) {
            boolean clear = key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_DELETE;
            if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) status = "Right Shift is reserved for the menu.";
            else if (key == Modules.Waypoints.ADD_KEY) status = "J is reserved for waypoints.";
            else if (key == Modules.Zoom.HOLD_KEY) status = "C is reserved for zoom.";
            else selected.setKeyCode(clear ? -1 : key);
            binding = false;
            return true;
        }
        return super.keyPressed(input);
    }
}
