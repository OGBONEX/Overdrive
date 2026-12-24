package dev.astrax.core;

public final class Module {
    public final String id, name, category, description;
    public final boolean hud;
    private boolean enabled;
    private final Layout layout;

    public Module(String id, String name, String category, String description, boolean hud, boolean enabled) {
        this.id = id; this.name = name; this.category = category;
        this.description = description; this.hud = hud; this.enabled = enabled;
        this.layout = new Layout();
    }
    public boolean enabled() { return enabled; }
    public void setEnabled(boolean value) { enabled = value; }
    public Layout layout() { return layout; }
}
