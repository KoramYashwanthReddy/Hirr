package com.hyrrapp.modules.billing.reconciliation;

import com.hyrrapp.common.api.PageResponse;

public interface ReconciliationOrchestrationService {

    ReconciliationRunResponseDto startReconciliationRun(ReconciliationRunRequestDto request, String actor);

    ReconciliationRunResponseDto getRun(Long runId);

    PageResponse<ReconciliationRunResponseDto> listRuns(ReconciliationRunStatus status, ReconciliationRunType runType, ReconciliationScope scope, int page, int size);

    PageResponse<ReconciliationDiscrepancyDto> listDiscrepancies(DiscrepancyCategory category, DiscrepancySeverity severity, DiscrepancyStatus status, String search, int page, int size);

    ReconciliationDiscrepancyDto getDiscrepancy(Long id);

    ReconciliationRepairResultDto repairDiscrepancy(Long discrepancyId, String actor);

    ReconciliationDiscrepancyDto manuallyResolveDiscrepancy(Long discrepancyId, ManualResolutionRequestDto request, String actor);

    ReconciliationRepairResultDto inquireProvider(Long discrepancyId, String actor);

    ReconciliationMetricsDto getMetrics();

    ReconciliationOverviewDto getOverview();

    AgingReportDto getAgingReport();

    RemediationPreviewDto previewRemediation(Long discrepancyId);

    ReconciliationDiscrepancyDto approveRemediation(Long discrepancyId, String actor, String notes);

    ReconciliationDiscrepancyDto triageDiscrepancy(Long discrepancyId, TriageRequestDto request, String actor);

    ReconciliationDiscrepancyDto addInvestigationNote(Long discrepancyId, String note, String actor);

    ReconciliationDiscrepancyDto suppressDiscrepancy(Long discrepancyId, SuppressionRequestDto request, String actor);

    ReconciliationDiscrepancyDto unsuppressDiscrepancy(Long discrepancyId, String actor);

    ReconciliationRunResponseDto retryRun(Long runId, String actor);

    ReconciliationRunResponseDto cancelRun(Long runId, String actor);

    byte[] exportDiscrepanciesCsv(DiscrepancyCategory category, DiscrepancySeverity severity, DiscrepancyStatus status);
}
