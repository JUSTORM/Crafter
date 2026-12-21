package com.justorm.crafter.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CrafterEventBusTest {
    @Test
    void deliversEventsToSubscribers() {
        CrafterEventBus bus = new CrafterEventBus();
        List<String> received = new ArrayList<>();
        bus.subscribe(String.class, received::add);

        bus.post("hello");

        assertEquals(List.of("hello"), received);
    }

    @Test
    void closingSubscriptionStopsDelivery() {
        CrafterEventBus bus = new CrafterEventBus();
        List<String> received = new ArrayList<>();
        CrafterEventBus.Subscription subscription = bus.subscribe(String.class, received::add);

        subscription.close();
        bus.post("ignored");

        assertEquals(List.of(), received);
    }

    @Test
    void supportsSuperclassSubscriptionsAndKeepsRegistrationOrder() {
        CrafterEventBus bus = new CrafterEventBus();
        List<String> received = new ArrayList<>();
        bus.subscribe(Object.class, ignored -> received.add("object"));
        bus.subscribe(Number.class, ignored -> received.add("number"));
        bus.subscribe(Integer.class, ignored -> received.add("integer"));

        bus.post(42);

        assertEquals(List.of("object", "number", "integer"), received);
    }

    @Test
    void postingWithoutListenersDoesNotThrow() {
        CrafterEventBus bus = new CrafterEventBus();
        assertDoesNotThrow(() -> bus.post("hello"));
    }

    @Test
    void closingBusRemovesListenersAndStopsFutureDelivery() {
        CrafterEventBus bus = new CrafterEventBus();
        List<String> received = new ArrayList<>();
        bus.subscribe(String.class, received::add);

        bus.close();
        bus.close();
        bus.post("ignored");

        assertEquals(List.of(), received);
    }

    @Test
    void closedBusRejectsNewSubscriptions() {
        CrafterEventBus bus = new CrafterEventBus();
        bus.close();

        assertThrows(IllegalStateException.class,
                () -> bus.subscribe(String.class, ignored -> { }));
    }
}
