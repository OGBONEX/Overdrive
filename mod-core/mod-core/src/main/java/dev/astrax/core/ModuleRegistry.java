package dev.astrax.core;

import java.util.*;

public final class ModuleRegistry {
    private final Map<String, Module> modules = new LinkedHashMap<>();
    public void register(Module module) {
        if (modules.putIfAbsent(module.id, module) != null)
            throw new IllegalArgumentException("Duplicate module: " + module.id);
    }
    public Collection<Module> all() { return Collections.unmodifiableCollection(modules.values()); }
    public List<Module> search(String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<Module> result = new ArrayList<>();
        for (Module m : modules.values())
            if ((m.name + " " + m.category + " " + m.description).toLowerCase(Locale.ROOT).contains(q))
                result.add(m);
        return result;
    }
    public void resetHud() { for (Module m : modules.values()) if (m.hud) m.layout().reset(); }
    public static ModuleRegistry defaults() {
        ModuleRegistry r = new ModuleRegistry();
        r.register(new Module("fps", "FPS", "HUD", "Frames per second", true, true));
        r.register(new Module("keystrokes", "Keystrokes", "HUD", "Movement key display", true, false));
        r.register(new Module("cps", "CPS", "HUD", "Mouse clicks per second", true, false));
        r.register(new Module("coordinates", "Coordinates", "HUD", "Player position", true, false));
        r.register(new Module("shulker_tooltip", "Shulker Tooltip", "Quality of Life", "Preview shulker contents", false, false));
        return r;
    }
}
