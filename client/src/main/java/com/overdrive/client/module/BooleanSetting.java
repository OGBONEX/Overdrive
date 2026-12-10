package com.overdrive.client.module;

import java.util.Objects;

public final class BooleanSetting {
    private final String id;
    private final String name;
    private final String description;
    private boolean value;

    public BooleanSetting(String id, String name, String description, boolean defaultValue) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.description = Objects.requireNonNull(description, "description");
        this.value = defaultValue;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public boolean getValue() {
        return value;
    }

    public void setValue(boolean value) {
        this.value = value;
    }

    public void toggle() {
        value = !value;
    }
}
