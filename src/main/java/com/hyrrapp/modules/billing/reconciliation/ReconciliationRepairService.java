package com.hyrrapp.modules.billing.reconciliation;

public interface ReconciliationRepairService {

    ReconciliationRepairResultDto repairDiscrepancy(ReconciliationDiscrepancyEntity discrepancy, String actor);

    ReconciliationRepairResultDto inquireProvider(ReconciliationDiscrepancyEntity discrepancy, String actor);

    RemediationPreviewDto previewRemediation(ReconciliationDiscrepancyEntity discrepancy);

    ReconciliationDiscrepancyEntity approveRemediation(ReconciliationDiscrepancyEntity discrepancy, String actor, String notes);
}
