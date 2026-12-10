package com.overdrive.client.module;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class ModuleManager {
    private final Map<String, ClientModule> modules = new LinkedHashMap<>();

    public void register(ClientModule module) {
        Objects.requireNonNull(module, "module");
        ClientModule existing = modules.putIfAbsent(module.getId(), module);
        if (existing != null) {
            throw new IllegalArgumentException("A module with id '" + module.getId() + "' is already registered.");
        }
    }

    public Optional<ClientModule> find(String id) {
        return Optional.ofNullable(modules.get(id));
    }

    public List<ClientModule> getAll() {
        return List.copyOf(modules.values());
    }

    public List<ClientModule> getByCategory(ModuleCategory category) {
        Objects.requireNonNull(category, "category");
        List<ClientModule> matching = new ArrayList<>();
        for (ClientModule module : modules.values()) {
            if (module.getCategory() == category) {
                matching.add(module);
            }
        }
        return List.copyOf(matching);
    }
}
