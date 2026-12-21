package com.justorm.crafter.api;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Small thread-safe event bus exposed to Crafter mods.
 * Events are delivered synchronously in subscription order.
 */
public final class CrafterEventBus {
    private final ConcurrentHashMap<Class<?>, CopyOnWriteArrayList<Consumer<Object>>> listeners =
            new ConcurrentHashMap<>();

    public <E> Subscription subscribe(Class<E> eventType, Consumer<? super E> listener) {
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(listener, "listener");

        Consumer<Object> adapter = event -> listener.accept(eventType.cast(event));
        listeners.computeIfAbsent(eventType, ignored -> new CopyOnWriteArrayList<>()).add(adapter);
        return () -> {
            CopyOnWriteArrayList<Consumer<Object>> registered = listeners.get(eventType);
            if (registered != null) {
                registered.remove(adapter);
                if (registered.isEmpty()) {
                    listeners.remove(eventType, registered);
                }
            }
        };
    }

    public <E> void post(E event) {
        Objects.requireNonNull(event, "event");
        CopyOnWriteArrayList<Consumer<Object>> registered = listeners.get(event.getClass());
        if (registered == null) {
            return;
        }
        for (Consumer<Object> listener : registered) {
            listener.accept(event);
        }
    }

    @FunctionalInterface
    public interface Subscription extends AutoCloseable {
        @Override
        void close();
    }
}
