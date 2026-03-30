package com.ecommerce.engine;

import com.ecommerce.model.Event;
import com.ecommerce.util.AuditLogger;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

public class EventBus {
    private final Queue<Event> eventQueue = new ArrayDeque<>();
    private final List<Event> processedEvents = new ArrayList<>();
    private final AuditLogger auditLogger;

    public EventBus(AuditLogger auditLogger) {
        this.auditLogger = auditLogger;
    }

    public void publish(Event event) {
        eventQueue.offer(event);
        auditLogger.log("EVENT PUBLISHED: " + event.getType() + " | " + event.getPayload());
    }

    // Task 14: Events execute in order; failure stops next
    public boolean processAll() {
        while (!eventQueue.isEmpty()) {
            Event e = eventQueue.poll();
            boolean success = process(e);
            if (!success) {
                System.out.println("  [EVENT BUS] Processing stopped at: " + e.getType());
                eventQueue.clear();
                return false;
            }
            processedEvents.add(e);
        }
        return true;
    }

    private boolean process(Event e) {
        System.out.println("  [EVENT] Processing: " + e.getType() + " → " + e.getPayload());
        auditLogger.log("EVENT PROCESSED: " + e.getType() + " | " + e.getPayload());
        return true;
    }

    public List<Event> getProcessedEvents() { return processedEvents; }
}
