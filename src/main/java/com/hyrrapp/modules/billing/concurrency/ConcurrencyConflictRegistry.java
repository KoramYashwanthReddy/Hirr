package com.hyrrapp.modules.billing.concurrency;

import lombok.Builder;
import lombok.Getter;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class ConcurrencyConflictRegistry {

    private final AtomicLong optimisticConflicts = new AtomicLong(0);
    private final AtomicLong pessimisticLockTimeouts = new AtomicLong(0);
    private final AtomicLong duplicateRenewalsSuppressed = new AtomicLong(0);
    private final AtomicLong doubleRefundsPrevented = new AtomicLong(0);
    private final AtomicLong seatAllocationConflicts = new AtomicLong(0);
    private final AtomicLong idempotencyReplays = new AtomicLong(0);

    private static final int MAX_RECENT_EVENTS = 50;
    private final ConcurrentLinkedDeque<ConcurrencyConflictEvent> recentEvents = new ConcurrentLinkedDeque<>();

    public void recordOptimisticConflict(String resourceType, String resourceId, String details) {
        optimisticConflicts.incrementAndGet();
        addEvent("OPTIMISTIC_LOCK_CONFLICT", resourceType, resourceId, details);
    }

    public void recordLockTimeout(String resourceType, String resourceId, String details) {
        pessimisticLockTimeouts.incrementAndGet();
        addEvent("LOCK_ACQUISITION_TIMEOUT", resourceType, resourceId, details);
    }

    public void recordRenewalSuppressed(Long subscriptionId, String details) {
        duplicateRenewalsSuppressed.incrementAndGet();
        addEvent("DUPLICATE_RENEWAL_SUPPRESSED", "Subscription", String.valueOf(subscriptionId), details);
    }

    public void recordRefundPrevented(Long transactionId, String details) {
        doubleRefundsPrevented.incrementAndGet();
        addEvent("DOUBLE_REFUND_PREVENTED", "PaymentTransaction", String.valueOf(transactionId), details);
    }

    public void recordSeatConflict(Long companyId, String details) {
        seatAllocationConflicts.incrementAndGet();
        addEvent("SEAT_ALLOCATION_CONFLICT", "Company", String.valueOf(companyId), details);
    }

    public void recordIdempotencyReplay(String key, String details) {
        idempotencyReplays.incrementAndGet();
        addEvent("IDEMPOTENCY_REPLAY", "IdempotencyKey", key, details);
    }

    private void addEvent(String eventType, String resourceType, String resourceId, String details) {
        recentEvents.addFirst(ConcurrencyConflictEvent.builder()
                .eventType(eventType)
                .resourceType(resourceType)
                .resourceId(resourceId)
                .details(details)
                .timestamp(LocalDateTime.now())
                .build());
        while (recentEvents.size() > MAX_RECENT_EVENTS) {
            recentEvents.pollLast();
        }
    }

    public ConcurrencyDiagnosticsDto getSnapshot() {
        return ConcurrencyDiagnosticsDto.builder()
                .optimisticConflictsCount(optimisticConflicts.get())
                .pessimisticLockTimeoutsCount(pessimisticLockTimeouts.get())
                .duplicateRenewalsSuppressedCount(duplicateRenewalsSuppressed.get())
                .doubleRefundsPreventedCount(doubleRefundsPrevented.get())
                .seatAllocationConflictsCount(seatAllocationConflicts.get())
                .idempotencyReplaysCount(idempotencyReplays.get())
                .totalConflictsTracked(optimisticConflicts.get() + pessimisticLockTimeouts.get() +
                        duplicateRenewalsSuppressed.get() + doubleRefundsPrevented.get() +
                        seatAllocationConflicts.get() + idempotencyReplays.get())
                .recentEvents(new ArrayList<>(recentEvents))
                .build();
    }

    public void reset() {
        optimisticConflicts.set(0);
        pessimisticLockTimeouts.set(0);
        duplicateRenewalsSuppressed.set(0);
        doubleRefundsPrevented.set(0);
        seatAllocationConflicts.set(0);
        idempotencyReplays.set(0);
        recentEvents.clear();
    }

    @Getter
    @Builder
    public static class ConcurrencyConflictEvent {
        private String eventType;
        private String resourceType;
        private String resourceId;
        private String details;
        private LocalDateTime timestamp;
    }
}
