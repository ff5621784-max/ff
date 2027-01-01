package com.sponge.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** One panel per category. Left click toggles a module, right click opens its settings underneath. */
public final class ClickGuiScreen extends Screen {
    private static final int ROW = 14;
    private static final int GAP = 4;

    /** A clickable rectangle, rebuilt every frame so drawing and input always agree. */
    private interface Action { void run(int button); }
    private record Hit(int x1, int y1, int x2, int y2, Action action) {
        boolean contains(double x, double y) { return x >= x1 && x < x2 && y >= y1 && y < y2; }
    }
    private interface Row { void draw(DrawContext context, int x, int y, int w); }

    // Remembered between openings of the menu.
    private static final Map<Category, Integer> SCROLL = new EnumMap<>(Category.class);
    private static final Map<Category, Boolean> COLLAPSED = new EnumMap<>(Category.class);
    private static Module expanded;

    private final List<Hit> hits = new ArrayList<>();
    private final long opened = System.currentTimeMillis();
    private int mouseX, mouseY;
    private int columnWidth, startX, panelTop;
    private Module binding;
    private Setting<?> sliding;
    private int sliderX, sliderWidth;
    private HudModule dragging;
    private int dragOffsetX, dragOffsetY;
    private String status = "";
    private String tooltip = "";

    public ClickGuiScreen() { super(Text.literal("SPIRAL CLIENT")); }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void removed() { Config.save(); }

    // Blur only, without the usual dark overlay, so the panels read as glass.
    @Override
    public void renderBackground(DrawContext context, int mx, int my, float delta) {
        applyBlur(context);
    }

    @Override
    public void render(DrawContext context, int mx, int my, float delta) {
        mouseX = mx;
        mouseY = my;
        hits.clear();
        tooltip = "";

        // Enabled HUD widgets are shown behind the panels so they can be dragged.
        if (client.player != null && Theme.SHOW_HUD.value()) {
            for (Module m : SpongeClient.MODULES.all()) {
                if (m instanceof HudModule hud && m.enabled()) hud.render(client, context);
            }
        }

        int count = Category.values().length;
        columnWidth = Math.min(110, (width - GAP) / count - GAP);
        startX = (width - count * (columnWidth + GAP) + GAP) / 2;
        panelTop = 20;
        if (Theme.ANIMATIONS.value()) {
            double t = Math.min(1, (System.currentTimeMillis() - opened) / 200.0);
            panelTop -= (int) ((1 - t) * (1 - t) * 30);
        }

        context.drawTextWithShadow(textRenderer, "SPIRAL CLIENT", startX, 6, Theme.accent());
        int x = startX;
        for (Category category : Category.values()) {
            drawPanel(context, category, x);
            x += columnWidth + GAP;
        }

        String footer = !status.isEmpty() ? status : !tooltip.isEmpty() ? tooltip
                : "Left click: toggle. Right click: settings. Drag HUD boxes to move them.";
        context.fill(0, height - 14, width, height, 0x60000000);
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(footer, width - 8), 4, height - 11, 0xFFDDDDDD);
    }

    private void drawPanel(DrawContext context, Category category, int x) {
        boolean collapsed = COLLAPSED.getOrDefault(category, false);
        List<Row> rows = collapsed ? List.of() : rows(category);
        int maxRows = Math.max(1, (height - panelTop - ROW - 20) / ROW);
        int scroll = Math.max(0, Math.min(SCROLL.getOrDefault(category, 0), rows.size() - maxRows));
        SCROLL.put(category, scroll);
        int shown = Math.min(maxRows, rows.size() - scroll);

        Theme.glass(context, x, panelTop, x + columnWidth, panelTop + ROW + shown * ROW + 2);
        context.fill(x, panelTop, x + columnWidth, panelTop + ROW, Theme.tint(60));
        context.fill(x, panelTop + ROW - 1, x + columnWidth, panelTop + ROW, Theme.accent());
        context.drawTextWithShadow(textRenderer, category.title, x + 4, panelTop + 3, 0xFFFFFFFF);
        context.drawTextWithShadow(textRenderer, collapsed ? "+" : "-", x + columnWidth - 10, panelTop + 3, 0xFFFFFFFF);
        hits.add(new Hit(x, panelTop, x + columnWidth, panelTop + ROW, b -> COLLAPSED.put(category, !collapsed)));

        for (int i = 0; i < shown; i++) {
            rows.get(scroll + i).draw(context, x, panelTop + ROW + 1 + i * ROW, columnWidth);
        }
    }

    private List<Row> rows(Category category) {
        List<Row> rows = new ArrayList<>();
        if (category == Category.THEME) {
            for (Setting<?> s : Theme.ALL) rows.add(settingRow(s));
        } else if (category == Category.CONFIGS) {
            rows.add(button("Save now", () -> {
                Config.save();
                status = "Saved.";
            }));
            rows.add(button("Copy config", () -> {
                client.keyboard.setClipboard(Config.toJson(false));
                status = "Copied to clipboard (waypoints not included).";
            }));
            rows.add(button("Paste config", () -> status = Config.fromJson(client.keyboard.getClipboard())
                    ? "Imported." : "Clipboard does not hold a SPIRAL config."));
            rows.add(button("Reset all", () -> {
                SpongeClient.MODULES.all().forEach(Module::reset);
                Theme.ALL.forEach(Setting::reset);
                status = "Reset to defaults.";
            }));
        } else {
            for (Module m : SpongeClient.MODULES.byCategory(category)) {
                rows.add(moduleRow(m));
                if (m == expanded) {
                    rows.add(keyRow(m));
                    for (Setting<?> s : m.settings()) rows.add(settingRow(s));
                }
            }
        }
        return rows;
    }

    private Hit hover(DrawContext context, int x, int y, int w, Action action) {
        Hit hit = new Hit(x, y, x + w, y + ROW, action);
        if (hit.contains(mouseX, mouseY)) context.fill(x, y, x + w, y + ROW, 0x30FFFFFF);
        hits.add(hit);
        return hit;
    }

    private void label(DrawContext context, String text, int x, int y, int maxWidth, int color) {
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(text, maxWidth), x, y + 3, color);
    }

    private Row button(String text, Runnable action) {
        return (context, x, y, w) -> {
            hover(context, x, y, w, b -> action.run());
            label(context, text, x + 4, y, w - 8, 0xFFEEEEEE);
        };
    }

    private Row moduleRow(Module m) {
        return (context, x, y, w) -> {
            if (m.enabled()) {
                context.fill(x, y, x + w, y + ROW, Theme.tint(48));
                context.fill(x, y, x + 2, y + ROW, Theme.accent());
            }
            Hit hit = hover(context, x, y, w, b -> {
                if (b == 0) m.setEnabled(!m.enabled());
                else expanded = expanded == m ? null : m;
                binding = null;
            });
            if (hit.contains(mouseX, mouseY)) tooltip = m.name() + ": " + m.description();
            label(context, m.name(), x + 5, y, w - 8, m.enabled() ? Theme.accent() : 0xFFCCCCCC);
        };
    }

    private Row keyRow(Module m) {
        return (context, x, y, w) -> {
            context.fill(x, y, x + w, y + ROW, 0x28000000);
            hover(context, x, y, w, b -> binding = m);
            String key = m.keyCode() < 0 ? "none"
                    : InputUtil.Type.KEYSYM.createFromCode(m.keyCode()).getLocalizedText().getString();
            label(context, binding == m ? "Press a key..." : "Key: " + key, x + 8, y, w - 12, 0xFFAAAAAA);
        };
    }

    private Row settingRow(Setting<?> s) {
        return (context, x, y, w) -> {
            context.fill(x, y, x + w, y + ROW, 0x28000000);
            boolean slider = s.type() == Setting.Type.INTEGER || s.type() == Setting.Type.DECIMAL;
            if (slider) {
                context.fill(x + 4, y + ROW - 2, x + w - 4, y + ROW - 1, 0x60FFFFFF);
                context.fill(x + 4, y + ROW - 2, x + 4 + (int) ((w - 8) * s.fraction()), y + ROW - 1, Theme.accent());
            }
            Hit hit = hover(context, x, y, w, b -> {
                if (slider) {
                    sliding = s;
                    sliderX = x + 4;
                    sliderWidth = w - 8;
                    s.setFraction((mouseX - sliderX) / (double) sliderWidth);
                } else {
                    s.cycle(b == 1 ? -1 : 1);
                }
            });
            String value = s.type() == Setting.Type.BOOLEAN ? ((Boolean) s.value() ? "ON" : "OFF") : String.valueOf(s.value());
            int valueWidth = textRenderer.getWidth(value);
            if (hit.contains(mouseX, mouseY)) tooltip = s.name() + ": " + value;
            label(context, s.name(), x + 5, y, w - valueWidth - 12, 0xFFDDDDDD);
            context.drawTextWithShadow(textRenderer, value, x + w - valueWidth - 3, y + 3, Theme.accent());
        };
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
        if (Theme.SHOW_HUD.value()) {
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
        int column = (int) Math.floor((x - startX) / (columnWidth + GAP));
        if (column >= 0 && column < Category.values().length) {
            SCROLL.merge(Category.values()[column], vertical > 0 ? -1 : 1, Integer::sum);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.getKeycode();
        if (binding != null) {
            boolean clear = key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_DELETE;
            if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) status = "Right Shift is reserved for the menu.";
            else if (key == Modules.Waypoints.ADD_KEY) status = "J is reserved for waypoints.";
            else if (key == Modules.Zoom.HOLD_KEY) status = "C is reserved for zoom.";
            else binding.setKeyCode(clear ? -1 : key);
            binding = null;
            return true;
        }
        return super.keyPressed(input);
    }
}
