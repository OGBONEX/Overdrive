package com.overdrive.client.module;

public enum ModuleCategory {
    HUD("HUD"),
    VISUAL("Visual"),
    UTILITY("Utility"),
    PERFORMANCE("Performance"),
    INTERFACE("Interface");

    private final String displayName;

    ModuleCategory(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
