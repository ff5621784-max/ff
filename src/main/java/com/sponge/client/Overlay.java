package com.sponge.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** A module that draws at a fixed place on the HUD. */
public interface Overlay {
    void overlay(MinecraftClient client, DrawContext context);
}
