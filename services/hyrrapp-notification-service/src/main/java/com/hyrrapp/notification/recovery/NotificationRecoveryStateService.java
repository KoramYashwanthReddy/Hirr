package com.hyrrapp.notification.recovery;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Module 38: Service managing disaster recovery state, operational modes, and transition audits.
 */
@Slf4j
@Service
public class NotificationRecoveryStateService {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecoveryModeAuditEntry {
        private Instant timestamp;
        private String actor;
        private NotificationRecoveryMode previousMode;
        private NotificationRecoveryMode newMode;
        private String reason;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecoveryStatusSummary {
        private NotificationRecoveryMode currentMode;
        private boolean dispatchAllowed;
        private boolean workerProcessingAllowed;
        private Instant lastModeChangedAt;
        private String lastActor;
        private String lastReason;
        private int totalTransitions;
    }

    private final AtomicReference<NotificationRecoveryMode> currentMode =
            new AtomicReference<>(NotificationRecoveryMode.NORMAL);

    private final List<RecoveryModeAuditEntry> auditLog = Collections.synchronizedList(new ArrayList<>());
    private volatile Instant lastModeChangedAt = Instant.now();
    private volatile String lastActor = "SYSTEM_INITIALIZER";
    private volatile String lastReason = "Normal application startup";

    public NotificationRecoveryMode getRecoveryMode() {
        return currentMode.get();
    }

    public synchronized RecoveryModeAuditEntry setRecoveryMode(NotificationRecoveryMode newMode, String actor, String reason) {
        if (newMode == null) {
            throw new IllegalArgumentException("Target recovery mode cannot be null");
        }
        String effectiveActor = (actor != null && !actor.isBlank()) ? actor : "OPERATOR_ADMIN";
        String effectiveReason = (reason != null && !reason.isBlank()) ? reason : "Operational maintenance";

        NotificationRecoveryMode previous = currentMode.getAndSet(newMode);
        Instant now = Instant.now();
        this.lastModeChangedAt = now;
        this.lastActor = effectiveActor;
        this.lastReason = effectiveReason;

        RecoveryModeAuditEntry entry = RecoveryModeAuditEntry.builder()
                .timestamp(now)
                .actor(effectiveActor)
                .previousMode(previous)
                .newMode(newMode)
                .reason(effectiveReason)
                .build();

        auditLog.add(entry);
        if (auditLog.size() > 500) {
            auditLog.removeFirst();
        }

        log.warn("Operational recovery mode transitioned: {} -> {} by [{}] (Reason: {})",
                previous, newMode, effectiveActor, effectiveReason);

        return entry;
    }

    public boolean isDispatchAllowed() {
        return currentMode.get().isDispatchAllowed();
    }

    public boolean isWorkerProcessingAllowed() {
        return currentMode.get().isWorkerProcessingAllowed();
    }

    public List<RecoveryModeAuditEntry> getAuditHistory() {
        return List.copyOf(auditLog);
    }

    public RecoveryStatusSummary getStatusSummary() {
        return RecoveryStatusSummary.builder()
                .currentMode(currentMode.get())
                .dispatchAllowed(isDispatchAllowed())
                .workerProcessingAllowed(isWorkerProcessingAllowed())
                .lastModeChangedAt(lastModeChangedAt)
                .lastActor(lastActor)
                .lastReason(lastReason)
                .totalTransitions(auditLog.size())
                .build();
    }
}

