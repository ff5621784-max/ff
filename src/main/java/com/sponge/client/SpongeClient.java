package com.sponge.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.Set;

public final class SpongeClient implements ClientModInitializer {
    public static final String MOD_ID = "spiral";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final ModuleManager MODULES = new ModuleManager();

    private final Set<Integer> held = new HashSet<>();
    private boolean greeted;

    @Override
    public void onInitializeClient() {
        Modules.register(MODULES);
        // Loaded once the client exists, because enabling a module touches it.
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> Config.load());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            holdZoom(client, false);
            Config.save();
        });
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() && entity instanceof LivingEntity) {
                double distance = Math.sqrt(entity.getBoundingBox().squaredMagnitude(player.getEyePos()));
                for (Module m : MODULES.all()) {
                    if (m instanceof Modules.Combo combo && m.enabled()) combo.attacked(distance);
                }
            }
            return ActionResult.PASS;
        });
        HudElementRegistry.addLast(Identifier.of(MOD_ID, "hud"), (context, tickCounter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (!Theme.SHOW_HUD.value() || client.options.hudHidden || client.player == null
                    || client.currentScreen instanceof ClickGuiScreen) return;
            for (Module m : MODULES.all()) {
                if (!m.enabled()) continue;
                if (m instanceof HudModule hud) hud.render(client, context);
                if (m instanceof Overlay overlay) overlay.overlay(client, context);
            }
        });
        LOGGER.info("SPIRAL CLIENT ready. Press Right Shift in a world to open the menu.");
    }

    private void tick(MinecraftClient client) {
        boolean inWorld = client.player != null && client.world != null;
        boolean free = inWorld && client.currentScreen == null;

        // Open and close are both handled here, so one key press can't close and instantly reopen the menu.
        if (pressed(client, GLFW.GLFW_KEY_RIGHT_SHIFT)) {
            if (client.currentScreen instanceof ClickGuiScreen gui) gui.close();
            else if (free) client.setScreen(new ClickGuiScreen());
        }
        boolean addWaypoint = pressed(client, Modules.Waypoints.ADD_KEY) && free;

        for (Module m : MODULES.all()) {
            if (m.keyCode() >= 0 && pressed(client, m.keyCode()) && free) {
                m.setEnabled(!m.enabled());
                client.player.sendMessage(Text.literal(m.name() + (m.enabled() ? " enabled" : " disabled")), true);
                Config.save();
            }
        }
        held.removeIf(key -> !InputUtil.isKeyPressed(client.getWindow(), key));

        holdZoom(client, free && InputUtil.isKeyPressed(client.getWindow(), Modules.Zoom.HOLD_KEY));

        if (!inWorld) return;
        if (!greeted) {
            greeted = true;
            client.player.sendMessage(Text.literal("SPIRAL CLIENT loaded. Press Right Shift for the menu, hold C to zoom."), false);
        }
        for (Module m : MODULES.all()) {
            if (!m.enabled()) continue;
            if (addWaypoint && m instanceof Modules.Waypoints w) {
                w.addHere(client);
                Config.save();
            }
            m.tick(client);
        }
    }

    private static void holdZoom(MinecraftClient client, boolean held) {
        for (Module m : MODULES.all()) {
            if (m instanceof Modules.Zoom zoom) zoom.hold(client, held);
        }
    }

    /** True only on the first tick a key is down. Keys stay marked until released. */
    private boolean pressed(MinecraftClient client, int key) {
        if (!InputUtil.isKeyPressed(client.getWindow(), key)) return false;
        return held.add(key);
    }
}
