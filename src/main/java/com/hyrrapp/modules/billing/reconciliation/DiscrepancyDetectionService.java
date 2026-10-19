package com.hyrrapp.modules.billing.reconciliation;

import java.util.List;

public interface DiscrepancyDetectionService {

    List<ReconciliationDiscrepancyEntity> detectDiscrepancies(ReconciliationScope scope, Long scopeTargetId);
}
