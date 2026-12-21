package com.justorm.crafter.api;

import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.function.Consumer;

/**
 * Thread-safe event bus exposed to Crafter mods.
 * Events are delivered synchronously in subscription order. Listeners registered
 * for a superclass or interface also receive matching subtype events.
 */
public final class CrafterEventBus implements AutoCloseable {
    private static final Logger LOGGER = Logger.getLogger(CrafterEventBus.class.getName());
    private final CopyOnWriteArrayList<Registration> listeners = new CopyOnWriteArrayList<>();
    private volatile boolean closed;

    public synchronized <E> Subscription subscribe(Class<E> eventType, Consumer<? super E> listener) {
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(listener, "listener");
        if (closed) {
            throw new IllegalStateException("This Crafter event bus is closed");
        }

        Registration registration = new Registration(
                eventType,
                event -> listener.accept(eventType.cast(event)));
        listeners.add(registration);
        return () -> listeners.remove(registration);
    }

    public void post(Object event) {
        Objects.requireNonNull(event, "event");
        if (closed) {
            return;
        }
        for (Registration registration : listeners) {
            if (!registration.eventType().isInstance(event)) {
                continue;
            }
            try {
                registration.listener().accept(event);
            } catch (RuntimeException | LinkageError exception) {
                // A broken mod listener must not prevent other mods from receiving
                // the event or interrupt Crafter's lifecycle.
                listeners.remove(registration);
                LOGGER.log(Level.SEVERE,
                        "Removed a Crafter event listener after it threw an exception", exception);
            }
        }
    }

    /**
     * Removes every listener and permanently closes this event bus.
     * Closing is idempotent.
     */
    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        listeners.clear();
    }

    private record Registration(Class<?> eventType, Consumer<Object> listener) {
    }

    @FunctionalInterface
    public interface Subscription extends AutoCloseable {
        @Override
        void close();
    }
}
