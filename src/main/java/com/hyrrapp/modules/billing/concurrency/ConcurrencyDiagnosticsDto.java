package com.hyrrapp.modules.billing.concurrency;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Diagnostic payload reporting system-wide database integrity, concurrency conflicts,
 * and lock contention metrics for Super Admin observability.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConcurrencyDiagnosticsDto {

    private long optimisticConflictsCount;
    private long pessimisticLockTimeoutsCount;
    private long duplicateRenewalsSuppressedCount;
    private long doubleRefundsPreventedCount;
    private long seatAllocationConflictsCount;
    private long idempotencyReplaysCount;
    private long totalConflictsTracked;

    private List<ConcurrencyConflictRegistry.ConcurrencyConflictEvent> recentEvents;
}
