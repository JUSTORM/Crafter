package com.justorm.crafter.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class CrafterEventBusTest {
    private record TestEvent(String value) {
    }

    @Test
    void deliversEventsToSubscribers() {
        CrafterEventBus bus = new CrafterEventBus();
        AtomicInteger received = new AtomicInteger();

        bus.subscribe(TestEvent.class, event -> {
            assertEquals("hello", event.value());
            received.incrementAndGet();
        });

        bus.post(new TestEvent("hello"));

        assertEquals(1, received.get());
    }

    @Test
    void closingSubscriptionStopsFutureEvents() {
        CrafterEventBus bus = new CrafterEventBus();
        AtomicInteger received = new AtomicInteger();
        CrafterEventBus.Subscription subscription =
                bus.subscribe(TestEvent.class, event -> received.incrementAndGet());

        bus.post(new TestEvent("first"));
        subscription.close();
        bus.post(new TestEvent("second"));

        assertEquals(1, received.get());
    }

    @Test
    void postingUnobservedEventIsSafe() {
        CrafterEventBus bus = new CrafterEventBus();
        assertFalse(bus.getClass().getName().isBlank());
        bus.post(new TestEvent("no listeners"));
    }
}
