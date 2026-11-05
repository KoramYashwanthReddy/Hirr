package com.hyrrapp.notification.governance.fitness;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class ArchitectureExceptionRegister {

    private final List<ArchitectureExceptionEntry> exceptions = new CopyOnWriteArrayList<>();

    public ArchitectureExceptionRegister() {
        initBaselineExceptions();
    }

    private void initBaselineExceptions() {
        // Seed documented transitional exception with explicit expiry date
        exceptions.add(ArchitectureExceptionEntry.builder()
                .exceptionId("WVR-2026-001")
                .ruleId("ARCH-DATA-002")
                .targetComponent("docker-compose.microservices.yml")
                .justification("Local microservices compose maps host port 5433 to container 5432 to avoid conflict with local postgres on 5432")
                .compensatingControls("Container internally binds to standard port 5432; production Kubernetes strictly uses 5432")
                .owner("DevOps / Platform Engineering")
                .approvedDate(LocalDate.of(2026, 10, 15))
                .expiryDate(LocalDate.of(2026, 12, 31))
                .active(true)
                .build());
    }

    public List<ArchitectureExceptionEntry> getExceptions() {
        return Collections.unmodifiableList(exceptions);
    }

    public ArchitectureExceptionEntry registerException(ArchitectureExceptionEntry entry) {
        if (entry != null) {
            String id = entry.exceptionId() != null && !entry.exceptionId().isBlank() 
                    ? entry.exceptionId() 
                    : "WVR-" + System.currentTimeMillis();
            ArchitectureExceptionEntry finalEntry = entry.exceptionId() == null || entry.exceptionId().isBlank()
                    ? ArchitectureExceptionEntry.builder()
                        .exceptionId(id)
                        .ruleId(entry.ruleId())
                        .targetComponent(entry.targetComponent())
                        .justification(entry.justification())
                        .compensatingControls(entry.compensatingControls())
                        .owner(entry.owner())
                        .approvedDate(entry.approvedDate() != null ? entry.approvedDate() : LocalDate.now())
                        .expiryDate(entry.expiryDate())
                        .active(entry.active())
                        .build()
                    : entry;

            exceptions.removeIf(e -> e.exceptionId().equalsIgnoreCase(finalEntry.exceptionId()));
            exceptions.add(finalEntry);
            return finalEntry;
        }
        return null;
    }

    public Optional<ArchitectureExceptionEntry> findActiveException(String ruleId, String target) {
        return exceptions.stream()
                .filter(ArchitectureExceptionEntry::active)
                .filter(e -> !e.isExpired())
                .filter(e -> e.ruleId().equalsIgnoreCase(ruleId))
                .filter(e -> target == null || e.targetComponent().equalsIgnoreCase(target) || target.contains(e.targetComponent()))
                .findFirst();
    }

    public List<ArchitectureExceptionEntry> getExpiredExceptions() {
        return exceptions.stream()
                .filter(ArchitectureExceptionEntry::isExpired)
                .toList();
    }

    public boolean removeException(String exceptionId) {
        return exceptions.removeIf(e -> e.exceptionId().equalsIgnoreCase(exceptionId));
    }
}
