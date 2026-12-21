package com.justorm.crafter.api;

import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Thread-safe event bus exposed to Crafter mods.
 * Events are delivered synchronously in subscription order. Listeners registered
 * for a superclass or interface also receive matching subtype events.
 */
public final class CrafterEventBus {
    private final CopyOnWriteArrayList<Registration> listeners = new CopyOnWriteArrayList<>();

    public <E> Subscription subscribe(Class<E> eventType, Consumer<? super E> listener) {
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(listener, "listener");

        Registration registration = new Registration(
                eventType,
                event -> listener.accept(eventType.cast(event)));
        listeners.add(registration);
        return () -> listeners.remove(registration);
    }

    public <E> void post(E event) {
        Objects.requireNonNull(event, "event");
        for (Registration registration : listeners) {
            if (registration.eventType().isInstance(event)) {
                registration.listener().accept(event);
            }
        }
    }

    private record Registration(Class<?> eventType, Consumer<Object> listener) {
    }

    @FunctionalInterface
    public interface Subscription extends AutoCloseable {
        @Override
        void close();
    }
}
