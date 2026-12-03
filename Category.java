package com.nightfall.core;

public enum Category {
    COMBAT("Combat"),
    MOVEMENT("Movement"),
    RENDER("Render"),
    PLAYER("Player"),
    MISC("Misc"),
    DONUT("Donut SMP");

    public final String label;

    Category(String label) {
        this.label = label;
    }
}
