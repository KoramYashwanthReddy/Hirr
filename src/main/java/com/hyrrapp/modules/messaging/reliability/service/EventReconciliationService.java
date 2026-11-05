package com.hyrrapp.modules.messaging.reliability.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.messaging.reliability.dto.ReconciliationItemDto;
import com.hyrrapp.modules.messaging.reliability.dto.ReconciliationRunDto;
import com.hyrrapp.modules.messaging.reliability.dto.ReconciliationTriggerRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Service for event reconciliation, detecting state divergence across Outbox, Inbox, and DLQ,
 * and executing safe automated repairs.
 */
public interface EventReconciliationService {

    /**
     * Triggers an event reconciliation scan across Outbox, Inbox, and DLQ.
     */
    ReconciliationRunDto triggerReconciliation(ReconciliationTriggerRequest request, String actorEmail);

    /**
     * Gets details of a reconciliation run by runId.
     */
    ReconciliationRunDto getReconciliationRun(String runId);

    /**
     * Lists historical reconciliation runs.
     */
    PageResponse<ReconciliationRunDto> listReconciliationRuns(Pageable pageable);

    /**
     * Lists inconsistency items detected in a run.
     */
    List<ReconciliationItemDto> getRunItems(String runId);

    /**
     * Manually triggers repair for a specific inconsistency item.
     */
    ReconciliationItemDto repairItem(Long itemId, String actorEmail);
}

