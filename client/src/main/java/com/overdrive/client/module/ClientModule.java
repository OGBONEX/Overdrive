package com.overdrive.client.module;

import java.util.Objects;
import java.util.regex.Pattern;

public abstract class ClientModule {
    private static final Pattern VALID_ID = Pattern.compile("[a-z0-9_.-]+");

    private final String id;
    private final String name;
    private final String description;
    private final ModuleCategory category;
    private boolean enabled;

    protected ClientModule(String id, String name, String description, ModuleCategory category) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.description = Objects.requireNonNull(description, "description");
        this.category = Objects.requireNonNull(category, "category");

        if (!VALID_ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Invalid module id: " + id);
        }
    }

    public final void setEnabled(boolean enabled) {
        if (this.enabled == enabled) {
            return;
        }

        boolean previous = this.enabled;
        this.enabled = enabled;
        try {
            if (enabled) {
                onEnable();
            } else {
                onDisable();
            }
        } catch (RuntimeException exception) {
            this.enabled = previous;
            throw exception;
        }
    }

    public final void toggle() {
        setEnabled(!enabled);
    }

    protected void onEnable() {
    }

    protected void onDisable() {
    }

    public final String getId() {
        return id;
    }

    public final String getName() {
        return name;
    }

    public final String getDescription() {
        return description;
    }

    public final ModuleCategory getCategory() {
        return category;
    }

    public final boolean isEnabled() {
        return enabled;
    }
}
