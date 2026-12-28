package com.justorm.crafter.api;

import java.util.EnumMap;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Crafter-owned runtime extension points.
 * These hooks describe the standalone loader lifecycle; game-specific hooks
 * are supplied by a future Minecraft bridge and are deliberately not faked here.
 */
public final class CrafterHooks implements AutoCloseable {
    public enum Point {
        DISCOVERY_STARTED,
        MODS_DISCOVERED,
        BEFORE_MOD_INITIALIZATION,
        AFTER_MOD_INITIALIZATION,
        BEFORE_GAME_START,
        GAME_READY,
        GAME_STOPPING,
        SHUTDOWN_COMPLETED
    }

    public record Event(Point point, String modId, String detail) {
        public Event {
            Objects.requireNonNull(point, "point");
            detail = detail == null ? "" : detail;
        }
    }

    private final EnumMap<Point, CopyOnWriteArrayList<Consumer<Event>>> listeners =
            new EnumMap<>(Point.class);
    private volatile boolean closed;

    public CrafterHooks() {
        for (Point point : Point.values()) {
            listeners.put(point, new CopyOnWriteArrayList<>());
        }
    }

    public AutoCloseable register(Point point, Consumer<Event> listener) {
        if (closed) {
            throw new IllegalStateException("Crafter hooks are closed");
        }
        Objects.requireNonNull(point, "point");
        Objects.requireNonNull(listener, "listener");
        CopyOnWriteArrayList<Consumer<Event>> pointListeners = listeners.get(point);
        pointListeners.add(listener);
        return () -> pointListeners.remove(listener);
    }

    public void fire(Event event) {
        if (closed) {
            return;
        }
        for (Consumer<Event> listener : listeners.get(event.point())) {
            try {
                listener.accept(event);
            } catch (RuntimeException | LinkageError ignored) {
                listeners.get(event.point()).remove(listener);
            }
        }
    }

    @Override
    public void close() {
        closed = true;
        listeners.values().forEach(CopyOnWriteArrayList::clear);
    }
}
