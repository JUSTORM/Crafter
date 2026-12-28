package com.justorm.crafter.api;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/** Central registry directory for native Crafter mods. */
public final class CrafterRegistryManager {
    private final Map<CrafterResourceId, CrafterRegistry<?>> registries = new ConcurrentHashMap<>();
    private volatile boolean frozen;

    public <T> CrafterRegistry<T> create(CrafterResourceId id, Class<T> valueType) {
        if (frozen) {
            throw new IllegalStateException("Registry manager is frozen");
        }
        Objects.requireNonNull(id, "id");
        CrafterRegistry<T> registry = new CrafterRegistry<>(valueType);
        CrafterRegistry<?> previous = registries.putIfAbsent(id, registry);
        if (previous != null) {
            throw new IllegalArgumentException("Registry already exists: " + id);
        }
        if (frozen) {
            registries.remove(id, registry);
            throw new IllegalStateException("Registry manager was frozen during registration");
        }
        return registry;
    }

    @SuppressWarnings("unchecked")
    public <T> CrafterRegistry<T> get(CrafterResourceId id, Class<T> valueType) {
        CrafterRegistry<?> registry = registries.get(Objects.requireNonNull(id, "id"));
        if (registry == null) {
            throw new IllegalArgumentException("Unknown registry: " + id);
        }
        if (!registry.valueType().equals(valueType)) {
            throw new IllegalArgumentException("Registry " + id + " stores "
                    + registry.valueType().getName() + ", not " + valueType.getName());
        }
        return (CrafterRegistry<T>) registry;
    }

    public void freezeAll() {
        frozen = true;
        registries.values().forEach(CrafterRegistry::freeze);
    }

    public boolean isFrozen() {
        return frozen;
    }
}
