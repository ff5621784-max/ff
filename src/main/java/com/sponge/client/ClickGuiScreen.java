package com.sponge.client;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The spiral wheel: categories circle the logo and the chosen category's modules fan out on both sides.
 * Right click opens a settings card; typing searches every module.
 */
public final class ClickGuiScreen extends Screen {
    private static final Identifier LOGO = Identifier.of(SpongeClient.MOD_ID, "icon.png");
    private static final int ROW = 15;

    /** A clickable rectangle, rebuilt every frame so drawing and input always agree. */
    private interface Action { void run(int button); }
    private record Hit(int x1, int y1, int x2, int y2, Action action) {
        boolean contains(double x, double y) { return x >= x1 && x < x2 && y >= y1 && y < y2; }
    }
    /** One pill on the wheel. */
    private record Entry(String label, boolean active, Theme.Preset swatch, String tip, Action action) {}

    private static Category category = Category.HUD;

    private final List<Hit> hits = new ArrayList<>();
    private final long opened = System.currentTimeMillis();
    private long switched = System.currentTimeMillis();
    private int mouseX, mouseY;
    private int scroll, cardScroll;
    private String search = "";
    private Module editing;
    private boolean binding;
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

    // Blur only, without the usual dark overlay, so the pills read as glass.
    @Override
    public void renderBackground(DrawContext context, int mx, int my, float delta) {
        applyBlur(context);
    }

    private static double ease(long since, double millis) {
        if (!Theme.ANIMATIONS.value()) return 1;
        double t = Math.min(1, (System.currentTimeMillis() - since) / millis);
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    @Override
    public void render(DrawContext context, int mx, int my, float delta) {
        mouseX = mx;
        mouseY = my;
        hits.clear();
        tooltip = "";

        // Enabled HUD widgets are shown behind the wheel so they can be dragged.
        if (client.player != null && Theme.SHOW_HUD.value()) {
            for (Module m : SpongeClient.MODULES.all()) {
                if (m instanceof HudModule hud && m.enabled()) hud.render(client, context);
            }
        }

        if (editing != null) drawCard(context);
        else drawWheel(context);

        String footer = !status.isEmpty() ? status : !tooltip.isEmpty() ? tooltip
                : "Type to search. Left click: toggle. Right click: settings.";
        context.fill(0, height - 13, width, height, 0x60000000);
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(footer, width - 8), 4, height - 10, 0xFFDDDDDD);
    }

    private void drawWheel(DrawContext context) {
        int cx = width / 2, cy = (height - 12) / 2;
        double open = ease(opened, 320);

        // Slowly turning spiral of dots behind the categories.
        double turn = Theme.ANIMATIONS.value() ? (System.currentTimeMillis() % 24000) / 24000.0 * Math.PI * 2 : 0;
        for (int arm = 0; arm < 3; arm++) {
            for (int i = 0; i < 34; i++) {
                double t = i / 33.0;
                double angle = turn + arm * Math.PI * 2 / 3 + t * 3.6;
                double radius = (24 + t * 52) * open;
                int px = cx + (int) Math.round(Math.cos(angle) * radius);
                int py = cy + (int) Math.round(Math.sin(angle) * radius);
                context.fill(px, py, px + 2, py + 2, Theme.blend(t, (int) (210 * (1 - t * 0.7))));
            }
        }
        context.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO,
                cx - 20, cy - 20, 0, 0, 40, 40, 256, 256, 256, 256);

        Category[] categories = Category.values();
        for (int i = 0; i < categories.length; i++) {
            Category c = categories[i];
            double angle = -Math.PI / 2 + i * Math.PI * 2 / categories.length - (1 - open) * 1.6;
            int x = cx + (int) Math.round(Math.cos(angle) * 60 * open) - 28;
            int y = cy + (int) Math.round(Math.sin(angle) * 60 * open) - 7;
            boolean current = search.isEmpty() && c == category;
            pill(context, x, y, 56, new Entry(c.title, current, null, "", b -> {
                category = c;
                search = "";
                scroll = 0;
                switched = System.currentTimeMillis();
            }), i / 4.0, true);
        }

        drawEntries(context, entries(), cx, cy);

        if (!search.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, "Search: " + search, cx, Math.max(4, cy - 88), Theme.accent());
        }
    }

    private void drawEntries(DrawContext context, List<Entry> entries, int cx, int cy) {
        int pillWidth = Math.max(60, Math.min(92, width / 2 - 94));
        int inner = 90 + pillWidth / 2;
        int bulge = Math.max(0, Math.min(22, width / 2 - inner - pillWidth / 2 - 2));
        int maxRows = Math.max(1, (height - 34) / 16);
        int rows = (entries.size() + 1) / 2;
        scroll = Math.max(0, Math.min(scroll, rows - maxRows));
        int shown = Math.min(rows, maxRows);
        int spacing = shown == 0 ? 0 : Math.min(22, (height - 34) / shown);
        double out = ease(switched, 260);

        for (int side = 0; side < 2; side++) {
            for (int row = 0; row < shown; row++) {
                // The first half runs down the left side, the rest down the right.
                int index = side * rows + scroll + row;
                if (index >= entries.size() || scroll + row >= rows) continue;
                double offset = shown == 1 ? 0 : row / (double) (shown - 1) * 2 - 1;
                int reach = inner + (int) Math.round(bulge * (1 - offset * offset));
                int x = cx + (int) Math.round((side == 0 ? -reach : reach) * out) - pillWidth / 2;
                int y = cy + (int) Math.round((row - (shown - 1) / 2.0) * spacing) - 7;
                pill(context, x, y, pillWidth, entries.get(index), shown == 1 ? 0 : row / (double) (shown - 1), false);
            }
        }
        if (entries.isEmpty()) context.drawCenteredTextWithShadow(textRenderer, "No matches", cx, cy + 74, 0xFFBBBBBB);
    }

    private void pill(DrawContext context, int x, int y, int w, Entry entry, double shade, boolean centred) {
        Hit hit = new Hit(x, y, x + w, y + 14, entry.action());
        hits.add(hit);
        boolean hovered = hit.contains(mouseX, mouseY);
        Theme.glass(context, x, y, x + w, y + 14);
        if (entry.active()) context.fill(x + 1, y + 1, x + w - 1, y + 13, Theme.blend(shade, 90));
        if (hovered) {
            context.fill(x, y, x + w, y + 14, 0x30FFFFFF);
            tooltip = entry.tip();
        }
        context.fill(x, y + 13, x + w, y + 14, Theme.blend(shade, entry.active() ? 255 : 110));

        int room = w - 6 - (entry.swatch() == null ? 0 : 14);
        String label = textRenderer.trimToWidth(entry.label(), room);
        int textX = centred ? x + (w - textRenderer.getWidth(label)) / 2 : x + 4;
        context.drawTextWithShadow(textRenderer, label, textX, y + 3, entry.active() ? 0xFFFFFFFF : 0xFFD0D0D0);
        if (entry.swatch() != null) {
            context.fill(x + w - 13, y + 3, x + w - 8, y + 11, 0xFF000000 | entry.swatch().primary());
            context.fill(x + w - 8, y + 3, x + w - 3, y + 11, 0xFF000000 | entry.swatch().secondary());
        }
    }

    private List<Entry> entries() {
        List<Entry> entries = new ArrayList<>();
        if (!search.isEmpty()) {
            String wanted = search.toLowerCase(Locale.ROOT);
            for (Module m : SpongeClient.MODULES.all()) {
                if (m.name().toLowerCase(Locale.ROOT).contains(wanted)) entries.add(moduleEntry(m));
            }
        } else if (category == Category.THEME) {
            for (Theme.Preset p : Theme.PRESETS) {
                entries.add(new Entry(p.name(), p.name().equals(Theme.PRESET.value()), p, p.name() + " theme",
                        b -> Theme.PRESET.choose(p.name())));
            }
            entries.add(new Entry("Glass " + Theme.OPACITY.value() + "%", false, null,
                    "Glass fill. Left click: more. Right click: less.", b -> {
                int next = Theme.OPACITY.value() + (b == 1 ? -10 : 10);
                Theme.OPACITY.load(String.valueOf(next > 90 ? 0 : next < 0 ? 90 : next));
            }));
            entries.add(toggle(Theme.SHOW_HUD));
            entries.add(toggle(Theme.ANIMATIONS));
        } else if (category == Category.CONFIGS) {
            entries.add(action("Save now", () -> {
                Config.save();
                status = "Saved.";
            }));
            entries.add(action("Copy config", () -> {
                client.keyboard.setClipboard(Config.toJson(false));
                status = "Copied to clipboard (waypoints not included).";
            }));
            entries.add(action("Paste config", () -> status = Config.fromJson(client.keyboard.getClipboard())
                    ? "Imported." : "Clipboard does not hold a SPIRAL config."));
            entries.add(action("Reset all", () -> {
                SpongeClient.MODULES.all().forEach(Module::reset);
                Theme.ALL.forEach(Setting::reset);
                status = "Reset to defaults.";
            }));
        } else {
            for (Module m : SpongeClient.MODULES.byCategory(category)) entries.add(moduleEntry(m));
        }
        return entries;
    }

    private Entry moduleEntry(Module m) {
        return new Entry(m.name(), m.enabled(), null, m.name() + ": " + m.description(), b -> {
            if (b == 0) {
                m.setEnabled(!m.enabled());
            } else {
                editing = m;
                cardScroll = 0;
            }
        });
    }

    private Entry toggle(Setting<Boolean> s) {
        return new Entry(s.name(), s.value(), null, s.name() + (s.value() ? ": ON" : ": OFF"), b -> s.cycle(1));
    }

    private Entry action(String label, Runnable run) {
        return new Entry(label, false, null, label, b -> run.run());
    }

    private void drawCard(DrawContext context) {
        Module m = editing;
        int w = Math.min(200, width - 16);
        int maxRows = Math.max(1, (height - 80) / ROW);
        cardScroll = Math.max(0, Math.min(cardScroll, m.settings().size() - maxRows));
        int shown = Math.min(maxRows, m.settings().size() - cardScroll);
        int h = 22 + (shown + 2) * ROW + 4;
        int x = (width - w) / 2, y = (height - 13 - h) / 2;

        Theme.glass(context, x, y, x + w, y + h);
        context.fill(x, y, x + w, y + 2, Theme.accent());
        context.drawTextWithShadow(textRenderer, m.name(), x + 8, y + 8, Theme.accent());
        int row = y + 22;
        String key = m.keyCode() < 0 ? "none"
                : InputUtil.Type.KEYSYM.createFromCode(m.keyCode()).getLocalizedText().getString();
        cardRow(context, x, row, w, binding ? "Press a key (Esc clears)" : "Key: " + key, b -> binding = true);
        row += ROW;
        for (int i = 0; i < shown; i++, row += ROW) {
            drawSetting(context, m.settings().get(cardScroll + i), x + 4, row, w - 8);
        }
        cardRow(context, x, row, w, "< Back", b -> {
            editing = null;
            binding = false;
        });
    }

    private void cardRow(DrawContext context, int x, int y, int w, String text, Action action) {
        Hit hit = new Hit(x + 4, y, x + w - 4, y + ROW, action);
        hits.add(hit);
        if (hit.contains(mouseX, mouseY)) context.fill(x + 4, y, x + w - 4, y + ROW, 0x30FFFFFF);
        context.drawTextWithShadow(textRenderer, text, x + 8, y + 3, 0xFFEEEEEE);
    }

    private void drawSetting(DrawContext context, Setting<?> s, int x, int y, int w) {
        boolean slider = s.type() == Setting.Type.INTEGER || s.type() == Setting.Type.DECIMAL;
        if (slider) {
            context.fill(x + 4, y + ROW - 2, x + w - 4, y + ROW - 1, 0x60FFFFFF);
            context.fill(x + 4, y + ROW - 2, x + 4 + (int) ((w - 8) * s.fraction()), y + ROW - 1, Theme.accent());
        }
        Hit hit = new Hit(x, y, x + w, y + ROW, b -> {
            if (slider) {
                sliding = s;
                sliderX = x + 4;
                sliderWidth = w - 8;
                s.setFraction((mouseX - sliderX) / (double) sliderWidth);
            } else {
                s.cycle(b == 1 ? -1 : 1);
            }
        });
        hits.add(hit);
        if (hit.contains(mouseX, mouseY)) context.fill(x, y, x + w, y + ROW, 0x30FFFFFF);
        String value = s.type() == Setting.Type.BOOLEAN ? ((Boolean) s.value() ? "ON" : "OFF") : String.valueOf(s.value());
        context.drawTextWithShadow(textRenderer, s.name(), x + 4, y + 3, 0xFFDDDDDD);
        context.drawTextWithShadow(textRenderer, value, x + w - textRenderer.getWidth(value) - 4, y + 3, Theme.accent());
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
        int step = vertical > 0 ? -1 : 1;
        if (editing != null) cardScroll += step;
        else scroll += step;
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (editing != null || !input.isValidChar() || search.length() >= 24) return false;
        search += input.asString();
        scroll = 0;
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.getKeycode();
        if (binding && editing != null) {
            boolean clear = key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_DELETE;
            if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) status = "Right Shift is reserved for the menu.";
            else if (key == Modules.Waypoints.ADD_KEY) status = "J is reserved for waypoints.";
            else if (key == Modules.Zoom.HOLD_KEY) status = "C is reserved for zoom.";
            else editing.setKeyCode(clear ? -1 : key);
            binding = false;
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && editing != null) {
            editing = null;
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && !search.isEmpty()) {
            search = "";
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            return true;
        }
        return super.keyPressed(input);
    }
}
