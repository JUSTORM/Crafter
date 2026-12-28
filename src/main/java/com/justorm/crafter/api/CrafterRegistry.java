package com.justorm.crafter.api;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/** Thread-safe registry owned by Crafter, with explicit freeze semantics. */
public final class CrafterRegistry<T> {
    private final Class<T> valueType;
    private final Map<CrafterResourceId, T> entries = new TreeMap<>();
    private boolean frozen;

    CrafterRegistry(Class<T> valueType) {
        this.valueType = Objects.requireNonNull(valueType, "valueType");
    }

    public synchronized T register(CrafterResourceId id, T value) {
        if (frozen) {
            throw new IllegalStateException("Registry is frozen");
        }
        Objects.requireNonNull(id, "id");
        T checked = valueType.cast(Objects.requireNonNull(value, "value"));
        if (entries.containsKey(id)) {
            throw new IllegalArgumentException("Duplicate registry id: " + id);
        }
        entries.put(id, checked);
        return checked;
    }

    public synchronized Optional<T> get(CrafterResourceId id) {
        return Optional.ofNullable(entries.get(Objects.requireNonNull(id, "id")));
    }

    public synchronized Collection<Map.Entry<CrafterResourceId, T>> entries() {
        return Collections.unmodifiableMap(new TreeMap<>(entries)).entrySet();
    }

    public synchronized int size() {
        return entries.size();
    }

    public synchronized boolean isFrozen() {
        return frozen;
    }

    public synchronized void freeze() {
        frozen = true;
    }

    public Class<T> valueType() {
        return valueType;
    }
}
