package com.sponge.client;

public enum Category {
    HUD("HUD"), VISUALS("Visuals"), MOVEMENT("Movement"), THEME("Theme"), CONFIGS("Configs");

    public final String title;
    Category(String title) { this.title = title; }
}
