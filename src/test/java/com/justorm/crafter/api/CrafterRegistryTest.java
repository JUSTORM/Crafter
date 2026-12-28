package com.justorm.crafter.api;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class CrafterRegistryTest {
    @Test
    void registersAndLooksUpNamespacedEntries() {
        CrafterRegistryManager manager = new CrafterRegistryManager();
        CrafterRegistry<String> items = manager.create(
                CrafterResourceId.parse("crafter:items"), String.class);
        items.register(CrafterResourceId.of("example", "ruby"), "Ruby");

        assertEquals("Ruby", items.get(CrafterResourceId.parse("example:ruby")).orElseThrow());
        assertEquals(1, items.size());
    }

    @Test
    void rejectsDuplicateIdsAndWrongTypes() {
        CrafterRegistry<Integer> registry = new CrafterRegistryManager()
                .create(CrafterResourceId.of("crafter", "numbers"), Integer.class);
        registry.register(CrafterResourceId.of("test", "one"), 1);

        assertThrows(IllegalArgumentException.class,
                () -> registry.register(CrafterResourceId.of("test", "one"), 2));
        assertThrows(ClassCastException.class,
                () -> registry.register(CrafterResourceId.of("test", "two"), "not a number"));
    }

    @Test
    void freezesRegistriesAfterRegistrationPhase() {
        CrafterRegistryManager manager = new CrafterRegistryManager();
        CrafterRegistry<String> registry = manager.create(
                CrafterResourceId.of("crafter", "blocks"), String.class);
        manager.freezeAll();

        assertTrue(manager.isFrozen());
        assertTrue(registry.isFrozen());
        assertThrows(IllegalStateException.class,
                () -> registry.register(CrafterResourceId.of("test", "late"), "Late"));
        assertThrows(IllegalStateException.class,
                () -> manager.create(CrafterResourceId.of("test", "late"), String.class));
    }

    @Test
    void dispatchesOnlyMatchingHookPointsAndSupportsUnregistering() throws Exception {
        CrafterHooks hooks = new CrafterHooks();
        AtomicInteger calls = new AtomicInteger();
        AutoCloseable registration = hooks.register(
                CrafterHooks.Point.GAME_READY, event -> calls.incrementAndGet());

        hooks.fire(new CrafterHooks.Event(CrafterHooks.Point.DISCOVERY_STARTED, null, ""));
        hooks.fire(new CrafterHooks.Event(CrafterHooks.Point.GAME_READY, null, ""));
        assertEquals(1, calls.get());

        registration.close();
        hooks.fire(new CrafterHooks.Event(CrafterHooks.Point.GAME_READY, null, ""));
        assertEquals(1, calls.get());
    }

    @Test
    void validatesResourceIdFormat() {
        assertEquals("justorm:cool_mod/item", CrafterResourceId.parse("justorm:cool_mod/item").toString());
        assertThrows(IllegalArgumentException.class, () -> CrafterResourceId.parse("missingNamespace"));
        assertThrows(IllegalArgumentException.class, () -> CrafterResourceId.parse("bad namespace:item"));
    }
}
