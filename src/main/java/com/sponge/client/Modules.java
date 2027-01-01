package com.sponge.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class Modules {
    private Modules() {}

    public static void register(ModuleManager m) {
        // HUD
        m.register(new HudModule("Watermark", "Client name in the corner.", true, 0, 0,
                c -> List.of("SPIRAL CLIENT")));
        m.register(new HudModule("Module List", "Lists your enabled non-HUD modules.", true, 1, 0,
                c -> SpongeClient.MODULES.all().stream()
                        .filter(x -> x.enabled() && !(x instanceof HudModule))
                        .map(Module::name)
                        .sorted(Comparator.comparingInt(String::length).reversed())
                        .toList()));
        m.register(new HudModule("Coordinates", "Position, facing and dimension.", true, 0, 0.12, c -> {
            String[] facing = {"South (+Z)", "West (-X)", "North (-Z)", "East (+X)"};
            int quarter = Math.floorMod(Math.round(c.player.getYaw() / 90f), 4);
            return List.of(
                    String.format("XYZ %.1f %.1f %.1f", c.player.getX(), c.player.getY(), c.player.getZ()),
                    facing[quarter] + "  " + c.world.getRegistryKey().getValue().getPath());
        }));
        m.register(new HudModule("FPS", "Frames per second.", true, 0, 0.24,
                c -> List.of(c.getCurrentFps() + " FPS")));
        m.register(new HudModule("Ping", "Latency reported by the server.", false, 0, 0.31, c -> {
            PlayerListEntry entry = c.getNetworkHandler() == null ? null
                    : c.getNetworkHandler().getPlayerListEntry(c.player.getUuid());
            return List.of(entry == null ? "Ping -" : "Ping " + entry.getLatency() + " ms");
        }));
        m.register(new HudModule("Clock", "Your real-world time.", false, 0, 0.38,
                c -> List.of(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")))));
        m.register(new Cps());
        m.register(new Keystrokes());
        m.register(new Armor());
        m.register(new HudModule("Totem Counter", "Totems of undying you are carrying.", false, 0.5, 0.75, c -> {
            int count = 0;
            for (int i = 0; i < c.player.getInventory().size(); i++) {
                ItemStack stack = c.player.getInventory().getStack(i);
                if (stack.isOf(Items.TOTEM_OF_UNDYING)) count += stack.getCount();
            }
            return List.of("Totems " + count);
        }));
        m.register(new Waypoints());
        m.register(new Speed());
        m.register(new HudModule("Potion Effects", "Your active effects and time left.", true, 1, 0.6, c -> {
            List<String> text = new ArrayList<>();
            for (StatusEffectInstance e : c.player.getStatusEffects()) {
                if (!e.shouldShowIcon()) continue; // skips the hidden Fullbright effect
                int seconds = e.getDuration() / 20;
                String time = e.isInfinite() ? "-" : String.format("%d:%02d", seconds / 60, seconds % 60);
                String level = e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "";
                text.add(e.getEffectType().value().getName().getString() + level + "  " + time);
            }
            return text;
        }));
        m.register(new HudModule("Durability Warning", "Warns when armor or your held item is nearly broken.", true, 0.5, 0.3, c -> {
            List<String> text = new ArrayList<>();
            List<ItemStack> worn = new ArrayList<>();
            worn.add(c.player.getMainHandStack());
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                worn.add(c.player.getEquippedStack(slot));
            }
            for (ItemStack stack : worn) {
                if (stack.isEmpty() || !stack.isDamageable()) continue;
                int remaining = stack.getMaxDamage() - stack.getDamage();
                if (remaining * 10 < stack.getMaxDamage()) text.add("Low: " + stack.getName().getString() + " (" + remaining + ")");
            }
            return text;
        }));
        long started = System.currentTimeMillis();
        m.register(new HudModule("Session Time", "How long the game has been open.", false, 0, 0.52, c -> {
            long minutes = (System.currentTimeMillis() - started) / 60000;
            return List.of("Played " + minutes / 60 + "h " + minutes % 60 + "m");
        }));
        m.register(new HudModule("Day Counter", "The current in-game day.", false, 0, 0.59,
                c -> List.of("Day " + (c.world.getTimeOfDay() / 24000 + 1))));
        m.register(new HudModule("Memory", "Java memory in use.", false, 0, 0.66, c -> {
            Runtime r = Runtime.getRuntime();
            return List.of("RAM " + (r.totalMemory() - r.freeMemory()) / 1048576 + " / " + r.maxMemory() / 1048576 + " MB");
        }));

        // PvP: information only, nothing here aims, clicks or attacks.
        m.register(new HudModule("Attack Cooldown", Category.PVP, "How charged your next hit is.", false, 0.5, 0.62, c -> {
            int percent = Math.round(c.player.getAttackCooldownProgress(0) * 100);
            return List.of(percent >= 100 ? "Attack READY" : "Attack " + percent + "%");
        }));
        m.register(new HudModule("PvP Items", Category.PVP, "Counts your pearls, gapples, crystals and arrows.", false, 1, 0.25, c -> List.of(
                "Pearls " + count(c, Items.ENDER_PEARL),
                "Gapples " + (count(c, Items.GOLDEN_APPLE) + count(c, Items.ENCHANTED_GOLDEN_APPLE)),
                "Crystals " + count(c, Items.END_CRYSTAL),
                "Arrows " + count(c, Items.ARROW))));
        m.register(new HudModule("Cooldowns", Category.PVP, "Shows pearl and shield cooldowns.", false, 0.5, 0.68, c -> {
            List<String> text = new ArrayList<>();
            float pearl = c.player.getItemCooldownManager().getCooldownProgress(new ItemStack(Items.ENDER_PEARL), 0);
            float shield = c.player.getItemCooldownManager().getCooldownProgress(new ItemStack(Items.SHIELD), 0);
            if (pearl > 0) text.add("Pearl " + Math.round(pearl * 100) + "%");
            if (shield > 0) text.add("Shield " + Math.round(shield * 100) + "%");
            return text;
        }));
        m.register(new HudModule("Low Health", Category.PVP, "Warns when you are under four hearts.", false, 0.5, 0.38, c -> {
            float health = c.player.getHealth() + c.player.getAbsorptionAmount();
            return health <= 8 ? List.of(String.format("LOW HEALTH %.1f hearts", health / 2)) : List.of();
        }));

        m.register(new Combo());
        m.register(new HudModule("Direction", "Compass heading and degrees.", false, 0.5, 0, c -> {
            String[] names = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
            float yaw = (c.player.getYaw() % 360 + 360) % 360;
            return List.of(names[Math.round(yaw / 45) % 8] + "  " + Math.round(yaw) % 360);
        }));
        m.register(new HudModule("Server Address", "The server you are on.", false, 0, 0.8, c ->
                List.of(c.getCurrentServerEntry() == null ? "Singleplayer" : c.getCurrentServerEntry().address)));

        // Visuals
        m.register(new NoHurtShake());
        m.register(new Fullbright());
        m.register(new Trails());
        m.register(new JumpCircles());
        m.register(new Ambient("FireFly", "Glowing motes drifting around you.", ParticleTypes.END_ROD));
        m.register(new Ambient("Atmospheric Particles", "Soft particles in the air around you.", ParticleTypes.HAPPY_VILLAGER));

        m.register(new Crosshair());
        m.register(new ClearWeather());

        // Movement
        m.register(new AutoWalk());
        m.register(new ToggleSneak());
        m.register(new Sprint());
        m.register(new Zoom());
    }

    private static int count(MinecraftClient c, Item item) {
        int total = 0;
        for (int i = 0; i < c.player.getInventory().size(); i++) {
            ItemStack stack = c.player.getInventory().getStack(i);
            if (stack.isOf(item)) total += stack.getCount();
        }
        return total;
    }

    private static ParticleEffect dust(Setting<String> colour) {
        return new DustParticleEffect(Theme.rgb(colour.value()), 1.0f);
    }

    private static Setting<String> colourSetting() {
        return Setting.choice("Colour", "Yellow", "Yellow", "Orange", "Red", "Pink", "Purple", "Blue", "Cyan", "Green", "White");
    }

    /** Reach and combo readout, fed by your own attacks. It only observes them. */
    public static final class Combo extends HudModule {
        private int combo;
        private double reach;
        private long lastHit;

        Combo() { super("Combo and Reach", Category.PVP, "Your hit streak and the distance of your last hit.", false, 0.5, 0.56, c -> List.of()); }

        public void attacked(double distance) {
            combo++;
            reach = distance;
            lastHit = System.currentTimeMillis();
        }

        @Override public void tick(MinecraftClient c) {
            if (c.player.hurtTime > 0 || System.currentTimeMillis() - lastHit > 3000) combo = 0;
        }

        @Override public void render(MinecraftClient c, DrawContext context) {
            draw(c, context, List.of("Combo " + combo, String.format("Reach %.2f", reach)));
        }
    }

    private static final class NoHurtShake extends Module {
        private Double previous;

        NoHurtShake() { super("No Hurt Shake", Category.VISUALS, "Turns off the camera tilt when you take damage."); }

        @Override public void tick(MinecraftClient c) {
            if (previous == null) previous = c.options.getDamageTiltStrength().getValue();
            c.options.getDamageTiltStrength().setValue(0.0);
        }

        @Override protected void onDisable(MinecraftClient c) {
            if (previous != null) c.options.getDamageTiltStrength().setValue(previous > 0 ? previous : 1.0);
            previous = null;
        }
    }

    private static final class ToggleSneak extends Module {
        ToggleSneak() { super("Toggle Sneak", Category.MOVEMENT, "Keeps you sneaking. Set Sneak to 'Hold' in Controls."); }

        @Override public void tick(MinecraftClient c) {
            if (!c.options.getSneakToggled().getValue()) c.options.sneakKey.setPressed(true);
        }

        @Override protected void onDisable(MinecraftClient c) {
            if (!c.options.getSneakToggled().getValue()) c.options.sneakKey.setPressed(false);
        }
    }

    private static final class Crosshair extends Module implements Overlay {
        private final Setting<String> colour = add(colourSetting());
        private final Setting<Integer> size = add(Setting.integer("Size", 4, 1, 12));
        private final Setting<Integer> gap = add(Setting.integer("Gap", 2, 0, 10));

        Crosshair() { super("Custom Crosshair", Category.VISUALS, "Coloured crosshair drawn over the normal one."); }

        @Override public void overlay(MinecraftClient c, DrawContext context) {
            if (!c.options.getPerspective().isFirstPerson()) return;
            int x = context.getScaledWindowWidth() / 2, y = context.getScaledWindowHeight() / 2;
            int color = 0xFF000000 | Theme.rgb(colour.value());
            int s = size.value(), g = gap.value();
            context.fill(x - g - s, y, x - g, y + 1, color);
            context.fill(x + g + 1, y, x + g + 1 + s, y + 1, color);
            context.fill(x, y - g - s, x + 1, y - g, color);
            context.fill(x, y + g + 1, x + 1, y + g + 1 + s, color);
        }
    }

    private static final class ClearWeather extends Module {
        ClearWeather() { super("Clear Weather", Category.VISUALS, "Hides rain and thunder on your screen only."); }

        @Override public void tick(MinecraftClient c) {
            c.world.setRainGradient(0);
            c.world.setThunderGradient(0);
        }
    }

    private static final class AutoWalk extends Module {
        AutoWalk() { super("Auto Walk", Category.MOVEMENT, "Holds forward. Check your server allows it."); }

        @Override public void tick(MinecraftClient c) { c.options.forwardKey.setPressed(true); }
        @Override protected void onDisable(MinecraftClient c) { c.options.forwardKey.setPressed(false); }
    }

    private static final class Speed extends HudModule {
        private double lastX, lastZ, speed;

        Speed() { super("Speed Meter", "Horizontal speed in blocks per second.", false, 0, 0.73, c -> List.of()); }

        @Override public void tick(MinecraftClient c) {
            speed = Math.hypot(c.player.getX() - lastX, c.player.getZ() - lastZ) * 20;
            lastX = c.player.getX();
            lastZ = c.player.getZ();
        }

        @Override public void render(MinecraftClient c, DrawContext context) {
            draw(c, context, List.of(String.format("%.1f b/s", speed)));
        }
    }

    public static final class Zoom extends Module {
        public static final int HOLD_KEY = 67; // C
        private final Setting<Integer> fov = add(Setting.integer("Zoom FOV", 30, 30, 60));
        private Integer normalFov;

        Zoom() { super("Zoom", Category.VISUALS, "Hold C to zoom in.", true); }

        /** Applies or undoes the zoom; safe to call every tick. */
        public void hold(MinecraftClient c, boolean held) {
            if (held && enabled()) {
                if (normalFov == null) normalFov = c.options.getFov().getValue();
                c.options.getFov().setValue(Math.min(fov.value(), normalFov));
            } else if (normalFov != null) {
                c.options.getFov().setValue(normalFov);
                normalFov = null;
            }
        }

        @Override protected void onDisable(MinecraftClient c) { hold(c, false); }
    }

    private static final class Sprint extends Module {
        Sprint() { super("Sprint", Category.MOVEMENT, "Holds the sprint key. Set Sprint to 'Hold' in Controls."); }

        @Override public void tick(MinecraftClient c) {
            // In toggle mode, pressing repeatedly would flip sprint on and off.
            if (!c.options.getSprintToggled().getValue()) c.options.sprintKey.setPressed(true);
        }

        @Override protected void onDisable(MinecraftClient c) {
            if (!c.options.getSprintToggled().getValue()) c.options.sprintKey.setPressed(false);
        }
    }

    private static final class Fullbright extends Module {
        private boolean applied;

        Fullbright() { super("Fullbright", Category.VISUALS, "Client-side night vision. Check your server allows it."); }

        private static boolean ours(StatusEffectInstance e) {
            return !e.shouldShowParticles() && !e.shouldShowIcon();
        }

        @Override public void tick(MinecraftClient c) {
            StatusEffectInstance current = c.player.getStatusEffect(StatusEffects.NIGHT_VISION);
            if (current == null || (ours(current) && current.getDuration() < 300)) {
                c.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 600, 0, false, false, false));
                applied = true;
            }
        }

        @Override protected void onDisable(MinecraftClient c) {
            if (applied && c.player != null) {
                StatusEffectInstance current = c.player.getStatusEffect(StatusEffects.NIGHT_VISION);
                if (current != null && ours(current)) c.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
            }
            applied = false;
        }
    }

    private static final class Trails extends Module {
        private final Setting<String> colour = add(colourSetting());
        private double lastX, lastZ;

        Trails() { super("Trails", Category.VISUALS, "Coloured trail behind you while moving."); }

        @Override public void tick(MinecraftClient c) {
            double x = c.player.getX(), z = c.player.getZ();
            if (Math.abs(x - lastX) + Math.abs(z - lastZ) > 0.05) {
                c.world.addParticleClient(dust(colour), x, c.player.getY() + 0.1, z, 0, 0, 0);
            }
            lastX = x;
            lastZ = z;
        }
    }

    private static final class JumpCircles extends Module {
        private final Setting<String> colour = add(colourSetting());
        private final Setting<Double> radius = add(Setting.decimal("Radius", 0.8, 0.3, 2.0));
        private boolean wasOnGround = true;

        JumpCircles() { super("Jump Circles", Category.VISUALS, "A ring where you jump."); }

        @Override public void tick(MinecraftClient c) {
            boolean onGround = c.player.isOnGround();
            if (wasOnGround && !onGround && c.player.getVelocity().y > 0.2) {
                for (int i = 0; i < 32; i++) {
                    double a = Math.PI * 2 * i / 32;
                    c.world.addParticleClient(dust(colour), c.player.getX() + Math.cos(a) * radius.value(),
                            c.player.getY() + 0.05, c.player.getZ() + Math.sin(a) * radius.value(), 0, 0, 0);
                }
            }
            wasOnGround = onGround;
        }
    }

    private static final class Ambient extends Module {
        private final Setting<Integer> amount = add(Setting.integer("Amount", 2, 1, 10));
        private final ParticleEffect particle;

        Ambient(String name, String description, ParticleEffect particle) {
            super(name, Category.VISUALS, description);
            this.particle = particle;
        }

        @Override public void tick(MinecraftClient c) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            for (int i = 0; i < amount.value(); i++) {
                c.world.addParticleClient(particle,
                        c.player.getX() + r.nextDouble(-8, 8),
                        c.player.getY() + r.nextDouble(0, 5),
                        c.player.getZ() + r.nextDouble(-8, 8), 0, 0.005, 0);
            }
        }
    }

    private static final class Cps extends HudModule {
        private final long[] clicks = new long[64];
        private int next;
        private boolean down;

        Cps() {
            super("CPS", "Your attack clicks per second.", false, 0, 0.45, c -> List.of());
        }

        @Override public void tick(MinecraftClient c) {
            boolean now = c.options.attackKey.isPressed();
            if (now && !down) clicks[next++ % clicks.length] = System.currentTimeMillis();
            down = now;
        }

        @Override public void render(MinecraftClient c, DrawContext context) {
            long since = System.currentTimeMillis() - 1000;
            int count = 0;
            for (long t : clicks) if (t > since) count++;
            draw(c, context, List.of(count + " CPS"));
        }
    }

    private static final class Keystrokes extends HudModule {
        Keystrokes() {
            super("Keystrokes", "Shows your movement keys and mouse buttons.", false, 0, 0.6, c -> {
                String w = c.options.forwardKey.isPressed() ? "[W]" : " W ";
                String a = c.options.leftKey.isPressed() ? "[A]" : " A ";
                String s = c.options.backKey.isPressed() ? "[S]" : " S ";
                String d = c.options.rightKey.isPressed() ? "[D]" : " D ";
                String jump = c.options.jumpKey.isPressed() ? "[SPACE]" : " SPACE ";
                String lmb = c.options.attackKey.isPressed() ? "[LMB]" : " LMB ";
                String rmb = c.options.useKey.isPressed() ? "[RMB]" : " RMB ";
                return List.of("    " + w, a + s + d, jump, lmb + rmb);
            });
        }
    }

    private static final class Armor extends HudModule {
        Armor() { super("Armor", "Worn armor and its remaining durability.", false, 1, 0.8, c -> List.of()); }

        @Override public void render(MinecraftClient c, DrawContext context) {
            List<ItemStack> items = new ArrayList<>();
            List<String> text = new ArrayList<>();
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack stack = c.player.getEquippedStack(slot);
                if (stack.isEmpty()) continue;
                items.add(stack);
                // Leading spaces leave room for the item icon.
                text.add("      " + (stack.isDamageable() ? String.valueOf(stack.getMaxDamage() - stack.getDamage()) : "-"));
            }
            if (items.isEmpty()) return;
            draw(c, context, text, 18);
            int left = left(context.getScaledWindowWidth());
            int top = top(context.getScaledWindowHeight());
            for (int i = 0; i < items.size(); i++) context.drawItem(items.get(i), left + 4, top + 2 + i * 18);
        }
    }

    public static final class Waypoints extends HudModule {
        public static final int ADD_KEY = 74; // J
        public record Point(String world, String dimension, double x, double y, double z) {}
        public final List<Point> points = new ArrayList<>();
        private final Setting<Boolean> clearHere = add(Setting.bool("Clear this world", false));

        Waypoints() { super("Waypoints", "Press J to mark where you stand. Shows distance.", false, 1, 0.4, c -> List.of()); }

        private static String world(MinecraftClient c) {
            if (c.isInSingleplayer() && c.getServer() != null) return "sp:" + c.getServer().getSaveProperties().getLevelName();
            return c.getCurrentServerEntry() == null ? "server" : c.getCurrentServerEntry().address;
        }

        public void addHere(MinecraftClient c) {
            points.add(new Point(world(c), c.world.getRegistryKey().getValue().toString(),
                    c.player.getX(), c.player.getY(), c.player.getZ()));
        }

        @Override public void tick(MinecraftClient c) {
            if (clearHere.value()) {
                points.removeIf(p -> p.world().equals(world(c)));
                clearHere.reset();
            }
        }

        @Override public void render(MinecraftClient c, DrawContext context) {
            List<String> text = new ArrayList<>();
            String dimension = c.world.getRegistryKey().getValue().toString();
            int n = 0;
            for (Point p : points) {
                if (!p.world().equals(world(c)) || !p.dimension().equals(dimension)) continue;
                double dx = p.x() - c.player.getX(), dy = p.y() - c.player.getY(), dz = p.z() - c.player.getZ();
                text.add(String.format("#%d  %d %d %d  (%.0fm)", ++n, (int) p.x(), (int) p.y(), (int) p.z(),
                        Math.sqrt(dx * dx + dy * dy + dz * dz)));
                if (n == 8) break;
            }
            if (text.isEmpty()) text.add("No waypoints (press J)");
            draw(c, context, text);
        }
    }
}
