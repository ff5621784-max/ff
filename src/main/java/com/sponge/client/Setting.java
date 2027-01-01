package com.sponge.client;

import java.util.List;

public final class Setting<T> {
    public enum Type { BOOLEAN, INTEGER, DECIMAL, CHOICE }

    private final String name;
    private final Type type;
    private T value;
    private final T defaultValue;
    private final double min;
    private final double max;
    private final List<String> choices;

    private Setting(String name, Type type, T value, double min, double max, List<String> choices) {
        this.name = name;
        this.type = type;
        this.value = value;
        this.defaultValue = value;
        this.min = min;
        this.max = max;
        this.choices = choices;
    }

    public static Setting<Boolean> bool(String name, boolean value) {
        return new Setting<>(name, Type.BOOLEAN, value, 0, 1, List.of());
    }
    public static Setting<Integer> integer(String name, int value, int min, int max) {
        return new Setting<>(name, Type.INTEGER, value, min, max, List.of());
    }
    public static Setting<Double> decimal(String name, double value, double min, double max) {
        return new Setting<>(name, Type.DECIMAL, value, min, max, List.of());
    }
    public static Setting<String> choice(String name, String value, String... choices) {
        return new Setting<>(name, Type.CHOICE, value, 0, 0, List.of(choices));
    }

    public String name() { return name; }
    public Type type() { return type; }
    public T value() { return value; }
    public double min() { return min; }
    public double max() { return max; }
    public List<String> choices() { return choices; }

    @SuppressWarnings("unchecked")
    public void choose(String choice) {
        if (type == Type.CHOICE && choices.contains(choice)) value = (T) choice;
    }
    public void reset() { value = defaultValue; }

    /** Position of a numeric value between min and max, 0 to 1. */
    public double fraction() {
        return (((Number) value).doubleValue() - min) / (max - min);
    }

    @SuppressWarnings("unchecked")
    public void setFraction(double f) {
        double v = min + Math.max(0, Math.min(1, f)) * (max - min);
        if (type == Type.INTEGER) value = (T) Integer.valueOf((int) Math.round(v));
        else if (type == Type.DECIMAL) value = (T) Double.valueOf(Math.round(v * 100) / 100.0);
    }

    @SuppressWarnings("unchecked")
    public void cycle(int step) {
        if (type == Type.BOOLEAN) value = (T) Boolean.valueOf(!(Boolean) value);
        else if (type == Type.CHOICE) value = (T) choices.get(Math.floorMod(choices.indexOf(value) + step, choices.size()));
    }

    /** Loads a saved value; anything invalid is ignored. */
    @SuppressWarnings("unchecked")
    public void load(String text) {
        try {
            switch (type) {
                case BOOLEAN -> value = (T) Boolean.valueOf(text);
                case INTEGER -> value = (T) Integer.valueOf((int) Math.max(min, Math.min(max, Integer.parseInt(text))));
                case DECIMAL -> {
                    double d = Double.parseDouble(text);
                    if (Double.isFinite(d)) value = (T) Double.valueOf(Math.max(min, Math.min(max, d)));
                }
                case CHOICE -> { if (choices.contains(text)) value = (T) text; }
            }
        } catch (NumberFormatException ignored) {
            // keep the current value
        }
    }
}
