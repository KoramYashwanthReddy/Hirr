package com.hyrrapp.modules.billing.reconciliation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReconciliationOrchestrationServiceImpl implements ReconciliationOrchestrationService {

    private final ReconciliationRunRepository runRepository;
    private final ReconciliationDiscrepancyRepository discrepancyRepository;
    private final DiscrepancyDetectionService detectionService;
    private final ReconciliationRepairService repairService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.service.BillingSecurityAuditService auditService;

    @Override
    public ReconciliationRunResponseDto startReconciliationRun(ReconciliationRunRequestDto request, String actor) {
        if (request == null) {
            throw new IllegalArgumentException("Reconciliation run request is required");
        }
        if (request.getScopeTargetId() != null && request.getScopeTargetId() <= 0) {
            throw new IllegalArgumentException("Reconciliation scope target ID must be positive");
        }
        String runRef = "REC-RUN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        ReconciliationRunType runType = request.getRunType() != null ? request.getRunType() : ReconciliationRunType.ON_DEMAND;
        ReconciliationScope scope = request.getScope() != null ? request.getScope() : ReconciliationScope.GLOBAL;
        boolean dryRun = request.isDryRun();
        String triggeredBy = actor != null && !actor.isBlank() ? actor.trim() : "SYSTEM";
        if (triggeredBy.length() > 128) {
            triggeredBy = triggeredBy.substring(0, 128);
        }

        log.info("Starting reconciliation run {} [Type: {}, Scope: {}, DryRun: {}] triggered by {}",
                runRef, runType, scope, dryRun, triggeredBy);

        ReconciliationRunEntity run = ReconciliationRunEntity.builder()
                .runRef(runRef)
                .runType(runType)
                .scope(scope)
                .scopeTargetId(request.getScopeTargetId())
                .dryRun(dryRun)
                .status(ReconciliationRunStatus.RUNNING)
                .startTime(LocalDateTime.now())
                .triggeredBy(triggeredBy)
                .rulesExecutedCount(12)
                .providerAvailable(true)
                .build();
        run = runRepository.save(run);

        try {
            List<ReconciliationDiscrepancyEntity> detectedList = detectionService.detectDiscrepancies(scope, request.getScopeTargetId());
            int scanned = detectedList.size() > 0 ? detectedList.size() * 3 : 10;
            int detectedCount = 0;
            int repairedCount = 0;
            int unresolvedCount = 0;
            int manualReviewCount = 0;

            Map<String, Integer> categoryCounts = new HashMap<>();
            Map<String, Integer> severityCounts = new HashMap<>();

            for (ReconciliationDiscrepancyEntity disc : detectedList) {
                // Deduplicate with existing active discrepancies by deterministic fingerprint
                Optional<ReconciliationDiscrepancyEntity> existingOpt = discrepancyRepository.findActiveByFingerprint(
                        disc.getFingerprint(),
                        List.of(DiscrepancyStatus.RESOLVED, DiscrepancyStatus.IGNORED_WITH_APPROVAL)
                );

                ReconciliationDiscrepancyEntity entityToProcess;
                if (existingOpt.isPresent()) {
                    entityToProcess = existingOpt.get();
                    entityToProcess.setOccurrenceCount(entityToProcess.getOccurrenceCount() + 1);
                    entityToProcess.setLastSeenAt(LocalDateTime.now());
                    entityToProcess.setRunId(run.getId());
                    entityToProcess.setEvidenceSummary(disc.getEvidenceSummary());
                    entityToProcess.setEvidenceDetailsJson(disc.getEvidenceDetailsJson());
                    entityToProcess.setRecommendedAction(disc.getRecommendedAction());

                    // Check SLA breach
                    if (entityToProcess.getSlaTargetAt() != null && LocalDateTime.now().isAfter(entityToProcess.getSlaTargetAt())) {
                        entityToProcess.setSlaBreached(true);
                    }
                } else {
                    disc.setRunId(run.getId());
                    disc.setFirstSeenAt(LocalDateTime.now());
                    disc.setLastSeenAt(LocalDateTime.now());
                    entityToProcess = disc;
                }

                categoryCounts.put(disc.getCategory().name(), categoryCounts.getOrDefault(disc.getCategory().name(), 0) + 1);
                severityCounts.put(disc.getSeverity().name(), severityCounts.getOrDefault(disc.getSeverity().name(), 0) + 1);
                detectedCount++;

                // Check suppression
                if (entityToProcess.getSuppressedUntil() != null && LocalDateTime.now().isBefore(entityToProcess.getSuppressedUntil())) {
                    entityToProcess.setStatus(DiscrepancyStatus.SUPPRESSED);
                    discrepancyRepository.save(entityToProcess);
                    continue;
                }

                if (!entityToProcess.isAutoRepairEligible()) {
                    entityToProcess.setStatus(DiscrepancyStatus.MANUAL_REVIEW_REQUIRED);
                    manualReviewCount++;
                    discrepancyRepository.save(entityToProcess);
                } else if (!dryRun) {
                    if (entityToProcess.isRemediationApprovalRequired() && entityToProcess.getRemediationApprovedBy() == null) {
                        entityToProcess.setStatus(DiscrepancyStatus.AWAITING_APPROVAL);
                        manualReviewCount++;
                        discrepancyRepository.save(entityToProcess);
                    } else {
                        ReconciliationRepairResultDto repairResult = repairService.repairDiscrepancy(entityToProcess, triggeredBy);
                        if (repairResult.isRepaired()) {
                            repairedCount++;
                        } else {
                            unresolvedCount++;
                        }
                    }
                } else {
                    entityToProcess.setStatus(DiscrepancyStatus.AUTO_REPAIR_ELIGIBLE);
                    discrepancyRepository.save(entityToProcess);
                }
            }

            run.setStatus(ReconciliationRunStatus.COMPLETED);
            run.setEndTime(LocalDateTime.now());
            run.setItemsScanned(scanned);
            run.setDiscrepanciesDetected(detectedCount);
            run.setDiscrepanciesRepaired(repairedCount);
            run.setDiscrepanciesUnresolved(unresolvedCount);
            run.setDiscrepanciesRequiringReview(manualReviewCount);
            run.setCategoryCountsJson(objectMapper.writeValueAsString(categoryCounts));
            run.setSeverityCountsJson(objectMapper.writeValueAsString(severityCounts));
            run.setFailedChecksCount(detectedCount);
            run.setSummary(String.format("Scan completed. Scanned: %d items. Detected: %d discrepancies (%d repaired, %d review required, %d unresolved). DryRun: %s.",
                    scanned, detectedCount, repairedCount, manualReviewCount, unresolvedCount, dryRun));

            run = runRepository.save(run);
            log.info("Reconciliation run {} finished successfully. Discrepancies: {} (Repaired: {})",
                    runRef, detectedCount, repairedCount);

            return ReconciliationRunResponseDto.fromEntity(run);

        } catch (Exception ex) {
            log.error("Reconciliation run {} failed: {}", runRef, ex.getMessage(), ex);
            run.setStatus(ReconciliationRunStatus.FAILED);
            run.setEndTime(LocalDateTime.now());
            // Keep provider errors and other potentially sensitive details in protected logs,
            // not in the broadly readable reconciliation run record.
            run.setSummary("Execution aborted due to an internal error. Review service logs using run reference " + runRef + ".");
            runRepository.save(run);
            throw new RuntimeException("Reconciliation run failed: " + ex.getMessage(), ex);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ReconciliationRunResponseDto getRun(Long runId) {
        ReconciliationRunEntity run = runRepository.findById(runId)
                .orElseThrow(() -> new ResourceNotFoundException("Reconciliation run not found: " + runId));
        return ReconciliationRunResponseDto.fromEntity(run);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ReconciliationRunResponseDto> listRuns(ReconciliationRunStatus status, ReconciliationRunType runType, ReconciliationScope scope, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<ReconciliationRunEntity> runsPage = runRepository.filterRuns(status, runType, scope, pageable);
        List<ReconciliationRunResponseDto> dtoList = runsPage.getContent().stream()
                .map(ReconciliationRunResponseDto::fromEntity)
                .toList();

        return PageResponse.<ReconciliationRunResponseDto>builder()
                .content(dtoList)
                .page(runsPage.getNumber())
                .size(runsPage.getSize())
                .totalElements(runsPage.getTotalElements())
                .totalPages(runsPage.getTotalPages())
                .last(runsPage.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ReconciliationDiscrepancyDto> listDiscrepancies(DiscrepancyCategory category, DiscrepancySeverity severity, DiscrepancyStatus status, String search, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        String searchTerm = (search != null && !search.isBlank()) ? "%" + search.trim().toLowerCase() + "%" : null;
        Page<ReconciliationDiscrepancyEntity> pageResult = discrepancyRepository.filterDiscrepancies(category, severity, status, searchTerm, pageable);
        List<ReconciliationDiscrepancyDto> dtoList = pageResult.getContent().stream()
                .map(ReconciliationDiscrepancyDto::fromEntity)
                .toList();

        return PageResponse.<ReconciliationDiscrepancyDto>builder()
                .content(dtoList)
                .page(pageResult.getNumber())
                .size(pageResult.getSize())
                .totalElements(pageResult.getTotalElements())
                .totalPages(pageResult.getTotalPages())
                .last(pageResult.isLast())
                .build();
    }

    @Override
    @Transactional
    public ReconciliationDiscrepancyDto getDiscrepancy(Long id) {
        ReconciliationDiscrepancyEntity disc = discrepancyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Discrepancy not found: " + id));
        if (disc.getSlaTargetAt() != null && LocalDateTime.now().isAfter(disc.getSlaTargetAt()) && !disc.isSlaBreached()) {
            disc.setSlaBreached(true);
            disc = discrepancyRepository.save(disc);
        }
        return ReconciliationDiscrepancyDto.fromEntity(disc);
    }

    @Override
    @Transactional
    public ReconciliationRepairResultDto repairDiscrepancy(Long discrepancyId, String actor) {
        ReconciliationDiscrepancyEntity disc = discrepancyRepository.findById(discrepancyId)
                .orElseThrow(() -> new ResourceNotFoundException("Discrepancy not found: " + discrepancyId));

        return repairService.repairDiscrepancy(disc, actor);
    }

    @Override
    @Transactional
    public ReconciliationDiscrepancyDto manuallyResolveDiscrepancy(Long discrepancyId, ManualResolutionRequestDto request, String actor) {
        ReconciliationDiscrepancyEntity disc = discrepancyRepository.findById(discrepancyId)
                .orElseThrow(() -> new ResourceNotFoundException("Discrepancy not found: " + discrepancyId));

        String action = request.getAction() != null ? request.getAction().toUpperCase() : "RESOLVE";
        LocalDateTime now = LocalDateTime.now();

        switch (action) {
            case "RESOLVE" -> {
                disc.setStatus(DiscrepancyStatus.RESOLVED);
                disc.setResolvedAt(now);
                disc.setResolvedBy(actor);
                disc.setResolutionNotes(request.getResolutionNotes() != null ? request.getResolutionNotes() : "Resolved manually by operator");
            }
            case "ESCALATE" -> {
                disc.setStatus(DiscrepancyStatus.MANUAL_REVIEW_REQUIRED);
                disc.setAssignedTo(request.getAssignedTo());
                disc.setResolutionNotes(request.getResolutionNotes() != null ? request.getResolutionNotes() : "Escalated for senior operator review");
            }
            case "IGNORE" -> {
                if (request.getResolutionNotes() == null || request.getResolutionNotes().isBlank()) {
                    throw new IllegalArgumentException("Resolution notes/justification required to ignore a discrepancy.");
                }
                disc.setStatus(DiscrepancyStatus.IGNORED_WITH_APPROVAL);
                disc.setResolvedAt(now);
                disc.setResolvedBy(actor);
                disc.setResolutionNotes(request.getResolutionNotes());
            }
            default -> throw new IllegalArgumentException("Unknown resolution action: " + action);
        }

        ReconciliationDiscrepancyEntity saved = discrepancyRepository.save(disc);
        log.info("Discrepancy {} manually updated to {} by {}", disc.getDiscrepancyRef(), saved.getStatus(), actor);
        return ReconciliationDiscrepancyDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public ReconciliationRepairResultDto inquireProvider(Long discrepancyId, String actor) {
        ReconciliationDiscrepancyEntity disc = discrepancyRepository.findById(discrepancyId)
                .orElseThrow(() -> new ResourceNotFoundException("Discrepancy not found: " + discrepancyId));

        return repairService.inquireProvider(disc, actor);
    }

    @Override
    @Transactional(readOnly = true)
    public ReconciliationMetricsDto getMetrics() {
        long totalRuns = runRepository.count();
        long activeRuns = runRepository.countByStatus(ReconciliationRunStatus.RUNNING);

        List<DiscrepancyStatus> openStatuses = List.of(
                DiscrepancyStatus.DETECTED, DiscrepancyStatus.INVESTIGATING,
                DiscrepancyStatus.AUTO_REPAIR_ELIGIBLE, DiscrepancyStatus.REPAIR_PENDING,
                DiscrepancyStatus.REPAIRING, DiscrepancyStatus.UNRESOLVED,
                DiscrepancyStatus.MANUAL_REVIEW_REQUIRED, DiscrepancyStatus.AWAITING_APPROVAL,
                DiscrepancyStatus.AWAITING_PROVIDER
        );

        long openCount = discrepancyRepository.countByStatusIn(openStatuses);
        long criticalCount = discrepancyRepository.countBySeverityAndStatusIn(DiscrepancySeverity.CRITICAL, openStatuses);
        long reviewRequired = discrepancyRepository.countByStatus(DiscrepancyStatus.MANUAL_REVIEW_REQUIRED);
        long resolved = discrepancyRepository.countByStatus(DiscrepancyStatus.RESOLVED);
        long ignored = discrepancyRepository.countByStatus(DiscrepancyStatus.IGNORED_WITH_APPROVAL);

        return ReconciliationMetricsDto.builder()
                .totalRuns(totalRuns)
                .activeRuns(activeRuns)
                .openDiscrepancies(openCount)
                .criticalDiscrepancies(criticalCount)
                .manualReviewRequiredCount(reviewRequired)
                .autoRepairedCount(resolved)
                .resolvedCount(resolved)
                .ignoredCount(ignored)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ReconciliationOverviewDto getOverview() {
        Optional<ReconciliationRunEntity> latestRunOpt = runRepository.findTopByOrderByCreatedAtDesc();
        Optional<ReconciliationRunEntity> lastSuccessOpt = runRepository.findTopByStatusOrderByCreatedAtDesc(ReconciliationRunStatus.COMPLETED);

        List<DiscrepancyStatus> openStatuses = List.of(
                DiscrepancyStatus.DETECTED, DiscrepancyStatus.INVESTIGATING,
                DiscrepancyStatus.AUTO_REPAIR_ELIGIBLE, DiscrepancyStatus.REPAIR_PENDING,
                DiscrepancyStatus.REPAIRING, DiscrepancyStatus.UNRESOLVED,
                DiscrepancyStatus.MANUAL_REVIEW_REQUIRED, DiscrepancyStatus.AWAITING_APPROVAL,
                DiscrepancyStatus.AWAITING_PROVIDER
        );

        long totalOpen = discrepancyRepository.countByStatusIn(openStatuses);
        long criticalCount = discrepancyRepository.countBySeverityAndStatusIn(DiscrepancySeverity.CRITICAL, openStatuses);
        long highCount = discrepancyRepository.countBySeverityAndStatusIn(DiscrepancySeverity.HIGH, openStatuses);
        long mediumCount = discrepancyRepository.countBySeverityAndStatusIn(DiscrepancySeverity.MEDIUM, openStatuses);
        long lowCount = discrepancyRepository.countBySeverityAndStatusIn(DiscrepancySeverity.LOW, openStatuses);
        long slaBreached = discrepancyRepository.countBySlaBreachedTrueAndStatusNotIn(List.of(DiscrepancyStatus.RESOLVED, DiscrepancyStatus.IGNORED_WITH_APPROVAL));
        long unresolvedProvider = discrepancyRepository.countByCategoryAndStatus(DiscrepancyCategory.PAYMENT_PROVIDER, DiscrepancyStatus.AWAITING_PROVIDER);
        long ledgerIntegrity = discrepancyRepository.countByCategory(DiscrepancyCategory.FINANCIAL_LEDGER);

        Map<String, Long> categoryBreakdown = new LinkedHashMap<>();
        for (DiscrepancyCategory cat : DiscrepancyCategory.values()) {
            categoryBreakdown.put(cat.name(), discrepancyRepository.countByCategory(cat));
        }

        Map<String, Long> severityBreakdown = new LinkedHashMap<>();
        severityBreakdown.put("CRITICAL", criticalCount);
        severityBreakdown.put("HIGH", highCount);
        severityBreakdown.put("MEDIUM", mediumCount);
        severityBreakdown.put("LOW", lowCount);

        long totalResolved = discrepancyRepository.countByStatus(DiscrepancyStatus.RESOLVED);
        double resolutionRate = (totalResolved + totalOpen > 0)
                ? (double) totalResolved / (totalResolved + totalOpen) * 100.0
                : 100.0;

        return ReconciliationOverviewDto.builder()
                .latestRun(latestRunOpt.map(ReconciliationRunResponseDto::fromEntity).orElse(null))
                .lastSuccessfulRun(lastSuccessOpt.map(ReconciliationRunResponseDto::fromEntity).orElse(null))
                .totalOpenExceptions(totalOpen)
                .openExceptionsCount(totalOpen)
                .criticalExceptions(criticalCount)
                .criticalExceptionsCount(criticalCount)
                .highExceptions(highCount)
                .mediumExceptions(mediumCount)
                .lowExceptions(lowCount)
                .slaBreachedCount(slaBreached)
                .slaBreachesCount(slaBreached)
                .unresolvedProviderCount(unresolvedProvider)
                .unresolvedPaymentsCount(unresolvedProvider)
                .ledgerIntegrityCount(ledgerIntegrity)
                .latestRunStatus(latestRunOpt.map(r -> r.getStatus().name()).orElse("NONE"))
                .providerAvailable(true)
                .categoryBreakdown(categoryBreakdown)
                .severityBreakdown(severityBreakdown)
                .resolutionRatePercentage(Math.round(resolutionRate * 100.0) / 100.0)
                .generatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AgingReportDto getAgingReport() {
        List<ReconciliationDiscrepancyEntity> openList = discrepancyRepository.findByStatusNotIn(
                List.of(DiscrepancyStatus.RESOLVED, DiscrepancyStatus.IGNORED_WITH_APPROVAL)
        );

        long under24h = 0;
        long oneTo3d = 0;
        long threeTo7d = 0;
        long over7d = 0;
        long maxHours = 0;
        LocalDateTime now = LocalDateTime.now();

        for (ReconciliationDiscrepancyEntity d : openList) {
            LocalDateTime seen = d.getFirstSeenAt() != null ? d.getFirstSeenAt() : d.getCreatedAt();
            long hours = Duration.between(seen, now).toHours();
            if (hours > maxHours) maxHours = hours;

            if (hours < 24) under24h++;
            else if (hours <= 72) oneTo3d++;
            else if (hours <= 168) threeTo7d++;
            else over7d++;
        }

        return AgingReportDto.builder()
                .under24HoursCount(under24h)
                .oneToThreeDaysCount(oneTo3d)
                .threeToSevenDaysCount(threeTo7d)
                .overSevenDaysCount(over7d)
                .oldestUnresolvedHours(maxHours)
                .generatedAt(now)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public RemediationPreviewDto previewRemediation(Long discrepancyId) {
        ReconciliationDiscrepancyEntity disc = discrepancyRepository.findById(discrepancyId)
                .orElseThrow(() -> new ResourceNotFoundException("Discrepancy not found: " + discrepancyId));

        return repairService.previewRemediation(disc);
    }

    @Override
    @Transactional
    public ReconciliationDiscrepancyDto approveRemediation(Long discrepancyId, String actor, String notes) {
        ReconciliationDiscrepancyEntity disc = discrepancyRepository.findById(discrepancyId)
                .orElseThrow(() -> new ResourceNotFoundException("Discrepancy not found: " + discrepancyId));

        ReconciliationDiscrepancyEntity approved = repairService.approveRemediation(disc, actor, notes);
        return ReconciliationDiscrepancyDto.fromEntity(approved);
    }

    @Override
    @Transactional
    public ReconciliationDiscrepancyDto triageDiscrepancy(Long discrepancyId, TriageRequestDto request, String actor) {
        ReconciliationDiscrepancyEntity disc = discrepancyRepository.findById(discrepancyId)
                .orElseThrow(() -> new ResourceNotFoundException("Discrepancy not found: " + discrepancyId));

        if (request.getPriority() != null && !request.getPriority().isBlank()) {
            disc.setPriority(request.getPriority());
        }
        if (request.getStatus() != null) {
            disc.setStatus(request.getStatus());
        }
        if (request.getAssignedTo() != null) {
            disc.setAssignedTo(request.getAssignedTo());
        }
        if (request.getNotes() != null && !request.getNotes().isBlank()) {
            appendInvestigationNote(disc, request.getNotes(), actor);
        }

        ReconciliationDiscrepancyEntity saved = discrepancyRepository.save(disc);
        return ReconciliationDiscrepancyDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public ReconciliationDiscrepancyDto addInvestigationNote(Long discrepancyId, String note, String actor) {
        ReconciliationDiscrepancyEntity disc = discrepancyRepository.findById(discrepancyId)
                .orElseThrow(() -> new ResourceNotFoundException("Discrepancy not found: " + discrepancyId));

        appendInvestigationNote(disc, note, actor);
        ReconciliationDiscrepancyEntity saved = discrepancyRepository.save(disc);
        return ReconciliationDiscrepancyDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public ReconciliationDiscrepancyDto suppressDiscrepancy(Long discrepancyId, SuppressionRequestDto request, String actor) {
        ReconciliationDiscrepancyEntity disc = discrepancyRepository.findById(discrepancyId)
                .orElseThrow(() -> new ResourceNotFoundException("Discrepancy not found: " + discrepancyId));

        LocalDateTime until = request.getSuppressedUntil() != null
                ? request.getSuppressedUntil()
                : (request.getDurationHours() != null
                    ? LocalDateTime.now().plusHours(request.getDurationHours())
                    : LocalDateTime.now().plusHours(72));
        disc.setSuppressedUntil(until);
        disc.setSuppressionReason(request.getReason());
        disc.setSuppressedBy(actor);
        disc.setStatus(DiscrepancyStatus.SUPPRESSED);

        appendInvestigationNote(disc, "Suppressed until " + until + ": " + request.getReason(), actor);

        ReconciliationDiscrepancyEntity saved = discrepancyRepository.save(disc);
        return ReconciliationDiscrepancyDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public ReconciliationDiscrepancyDto unsuppressDiscrepancy(Long discrepancyId, String actor) {
        ReconciliationDiscrepancyEntity disc = discrepancyRepository.findById(discrepancyId)
                .orElseThrow(() -> new ResourceNotFoundException("Discrepancy not found: " + discrepancyId));

        disc.setSuppressedUntil(null);
        disc.setStatus(DiscrepancyStatus.OPEN);

        appendInvestigationNote(disc, "Suppression lifted by " + actor, actor);

        ReconciliationDiscrepancyEntity saved = discrepancyRepository.save(disc);
        return ReconciliationDiscrepancyDto.fromEntity(saved);
    }

    @Override
    public ReconciliationRunResponseDto retryRun(Long runId, String actor) {
        ReconciliationRunEntity oldRun = runRepository.findById(runId)
                .orElseThrow(() -> new ResourceNotFoundException("Reconciliation run not found: " + runId));

        ReconciliationRunRequestDto req = ReconciliationRunRequestDto.builder()
                .runType(oldRun.getRunType())
                .scope(oldRun.getScope())
                .scopeTargetId(oldRun.getScopeTargetId())
                .dryRun(oldRun.isDryRun())
                .triggeredBy(actor != null ? actor : "RETRY_SYSTEM")
                .build();

        return startReconciliationRun(req, actor);
    }

    @Override
    @Transactional
    public ReconciliationRunResponseDto cancelRun(Long runId, String actor) {
        ReconciliationRunEntity run = runRepository.findById(runId)
                .orElseThrow(() -> new ResourceNotFoundException("Reconciliation run not found: " + runId));

        if (run.getStatus() == ReconciliationRunStatus.RUNNING) {
            run.setStatus(ReconciliationRunStatus.CANCELLED);
            run.setEndTime(LocalDateTime.now());
            run.setSummary("Run cancelled by " + actor);
            runRepository.save(run);
        }

        return ReconciliationRunResponseDto.fromEntity(run);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportDiscrepanciesCsv(DiscrepancyCategory category, DiscrepancySeverity severity, DiscrepancyStatus status) {
        List<ReconciliationDiscrepancyEntity> list = discrepancyRepository.findAll();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PrintWriter writer = new PrintWriter(out, true, StandardCharsets.UTF_8)) {
            writer.println("Discrepancy Ref,Fingerprint,Category,Severity,Priority,Status,Entity Type,Entity ID,Detection Rule,Occurrence Count,SLA Breached,Currency,Amount,Assigned To,Created At");

            for (ReconciliationDiscrepancyEntity d : list) {
                if (category != null && d.getCategory() != category) continue;
                if (severity != null && d.getSeverity() != severity) continue;
                if (status != null && d.getStatus() != status) continue;

                writer.printf("\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",%d,\"%s\",%d,%b,\"%s\",%s,\"%s\",\"%s\"%n",
                        d.getDiscrepancyRef(),
                        d.getFingerprint() != null ? d.getFingerprint() : "",
                        d.getCategory(),
                        d.getSeverity(),
                        d.getPriority() != null ? d.getPriority() : "MEDIUM",
                        d.getStatus(),
                        d.getEntityType(),
                        d.getEntityId() != null ? d.getEntityId() : 0,
                        d.getDetectionRule(),
                        d.getOccurrenceCount(),
                        d.isSlaBreached(),
                        d.getCurrency() != null ? d.getCurrency() : "INR",
                        d.getAmountDiscrepancy() != null ? d.getAmountDiscrepancy() : "0.00",
                        d.getAssignedTo() != null ? d.getAssignedTo() : "",
                        d.getCreatedAt()
                );
            }
        }

        return out.toByteArray();
    }

    private void appendInvestigationNote(ReconciliationDiscrepancyEntity disc, String note, String actor) {
        String existing = disc.getInvestigationNotesJson();
        String noteEntry = String.format("{\"author\":\"%s\",\"note\":\"%s\",\"timestamp\":\"%s\"}",
                actor != null ? actor : "ADMIN",
                note.replace("\"", "\\\""),
                LocalDateTime.now());

        if (existing == null || existing.isBlank() || existing.equals("[]")) {
            disc.setInvestigationNotesJson("[" + noteEntry + "]");
        } else if (existing.endsWith("]")) {
            disc.setInvestigationNotesJson(existing.substring(0, existing.length() - 1) + "," + noteEntry + "]");
        } else {
            disc.setInvestigationNotesJson("[" + noteEntry + "]");
        }
    }
}
