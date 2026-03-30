package com.ecommerce.util;

import com.ecommerce.model.AuditLog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AuditLogger {
    // Immutable log list — only appendable
    private final List<AuditLog> logs = new ArrayList<>();

    public synchronized void log(String message) {
        logs.add(new AuditLog(message));
    }

    public List<AuditLog> getLogs() {
        return Collections.unmodifiableList(logs);
    }

    public void printAll() {
        if (logs.isEmpty()) { System.out.println("  No logs yet."); return; }
        System.out.println("\n  === Audit Logs ===");
        logs.forEach(l -> System.out.println("  " + l));
    }
}
