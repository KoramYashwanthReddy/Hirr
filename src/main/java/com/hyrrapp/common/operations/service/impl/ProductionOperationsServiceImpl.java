package com.hyrrapp.common.operations.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.operations.dto.*;
import com.hyrrapp.common.operations.entity.*;
import com.hyrrapp.common.operations.repository.*;
import com.hyrrapp.common.operations.service.ProductionOperationsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductionOperationsServiceImpl implements ProductionOperationsService {

    private final OpsChecklistItemRepository checklistItemRepository;
    private final OpsReadinessAssessmentRepository assessmentRepository;
    private final OpsReadinessItemResultRepository itemResultRepository;
    private final OpsRunbookRepository runbookRepository;
    private final OpsRunbookVersionRepository runbookVersionRepository;
    private final OpsRunbookDrillRepository drillRepository;
    private final OpsExceptionRepository exceptionRepository;
    private final OpsRiskRepository riskRepository;
    private final ObjectMapper objectMapper;

    @Override
    public OpsCatalogDto getCatalog() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/production-operations-governance-runbooks-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    return objectMapper.readValue(is, OpsCatalogDto.class);
                }
            }
        } catch (Exception e) {
            log.warn("Could not read production operations architecture catalog: {}", e.getMessage());
        }
        return OpsCatalogDto.builder()
                .system("HirrApp Ultimate Enterprise Support Platform")
                .phase(31)
                .module(Map.of(
                        "id", 135,
                        "code", "MODULE-135",
                        "name", "Production Operations Governance, Incident Runbooks & Operational Readiness",
                        "status", "ACTIVE"
                ))
                .governance(Map.of("invariants", List.of()))
                .build();
    }

    @Override
    public OpsSummaryDto getSummary() {
        long totalItems = checklistItemRepository.count();
        Map<String, Long> itemsByDimension = new HashMap<>();
        for (String dim : List.of("APPLICATION", "DATABASE", "SECURITY", "OBSERVABILITY", "RECOVERY", "OPERATIONAL")) {
            itemsByDimension.put(dim, (long) checklistItemRepository.findByCategory(dim).size());
        }

        List<OpsReadinessAssessmentEntity> allAssessments = assessmentRepository.findAllByOrderByCreatedAtDesc();
        long totalAssessments = allAssessments.size();
        long activeAssessments = allAssessments.stream().filter(a -> "IN_REVIEW".equalsIgnoreCase(a.getLifecycleStatus()) || "DRAFT".equalsIgnoreCase(a.getLifecycleStatus())).count();
        long blockedAssessments = allAssessments.stream().filter(a -> "BLOCKED".equalsIgnoreCase(a.getLifecycleStatus())).count();
        long approvedAssessments = allAssessments.stream().filter(a -> "APPROVED".equalsIgnoreCase(a.getLifecycleStatus()) || "EXCEPTION_APPROVED".equalsIgnoreCase(a.getLifecycleStatus())).count();

        long totalRunbooks = runbookRepository.count();
        long activeRunbooks = runbookRepository.findByStatus("ACTIVE").size();

        long totalDrills = drillRepository.count();
        long drillsSuccessful = drillRepository.findAll().stream().filter(d -> "SUCCESS".equalsIgnoreCase(d.getOutcome())).count();

        long activeExceptions = exceptionRepository.findByStatus("APPROVED").size() + exceptionRepository.findByStatus("ACTIVE").size();
        long totalRisks = riskRepository.count();
        long openRisks = riskRepository.findByStatus("OPEN").size() + riskRepository.findByStatus("MITIGATING").size();

        double avgScore = allAssessments.isEmpty() ? 0.0 :
                allAssessments.stream().mapToDouble(a -> a.getReadinessScore() != null ? a.getReadinessScore().doubleValue() : 0.0).average().orElse(0.0);

        return OpsSummaryDto.builder()
                .totalChecklistItems(totalItems)
                .itemsByDimension(itemsByDimension)
                .itemsByCategory(itemsByDimension)
                .totalAssessments(totalAssessments)
                .activeAssessments(activeAssessments)
                .blockedAssessments(blockedAssessments)
                .approvedAssessments(approvedAssessments)
                .totalApprovedAssessments(approvedAssessments)
                .totalRunbooks(totalRunbooks)
                .activeRunbooks(activeRunbooks)
                .totalActiveRunbooks(activeRunbooks)
                .totalDrillsExecuted(totalDrills)
                .totalDrillsConducted(totalDrills)
                .drillsSuccessful(drillsSuccessful)
                .activeExceptions(activeExceptions)
                .totalActiveExceptions(activeExceptions)
                .totalRisks(totalRisks)
                .openRisks(openRisks)
                .totalOpenRisks(openRisks)
                .averageReadinessScore(Math.round(avgScore * 10.0) / 10.0)
                .latestReadinessScore(BigDecimal.valueOf(avgScore).setScale(2, RoundingMode.HALF_UP))
                .latestAssessmentStatus(allAssessments.isEmpty() ? "NONE" : allAssessments.get(0).getLifecycleStatus())
                .latestReleaseVersion(allAssessments.isEmpty() ? "NONE" : allAssessments.get(0).getReleaseVersion())
                .generatedAt(Instant.now())
                .build();
    }

    @Override
    public List<OpsChecklistItemDto> getChecklistItems(String category, String verificationMethod, Boolean isRequired) {
        List<OpsChecklistItemEntity> list;
        if (category != null && !category.isBlank()) {
            list = checklistItemRepository.findByCategory(category.toUpperCase());
        } else {
            list = checklistItemRepository.findByStatusOrderByCategoryAsc("ACTIVE");
            if (list.isEmpty()) {
                list = checklistItemRepository.findAll();
            }
        }

        if (verificationMethod != null && !verificationMethod.isBlank()) {
            list = list.stream().filter(i -> verificationMethod.equalsIgnoreCase(i.getVerificationMethod())).collect(Collectors.toList());
        }
        if (isRequired != null) {
            list = list.stream().filter(i -> isRequired.equals(i.isRequired())).collect(Collectors.toList());
        }

        return list.stream().map(OpsChecklistItemDto::fromEntity).collect(Collectors.toList());
    }

    @Override
    public OpsChecklistItemDto getChecklistItem(String itemId) {
        OpsChecklistItemEntity entity = checklistItemRepository.findByItemId(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Checklist item not found: " + itemId));
        return OpsChecklistItemDto.fromEntity(entity);
    }

    @Override
    public List<OpsReadinessAssessmentDto> listAssessments(String lifecycleStatus) {
        List<OpsReadinessAssessmentEntity> list;
        if (lifecycleStatus != null && !lifecycleStatus.isBlank()) {
            list = assessmentRepository.findByLifecycleStatus(lifecycleStatus.toUpperCase());
        } else {
            list = assessmentRepository.findAllByOrderByCreatedAtDesc();
        }
        return list.stream().map(OpsReadinessAssessmentDto::fromEntity).collect(Collectors.toList());
    }

    @Override
    public OpsReadinessAssessmentDto getAssessment(String assessmentId) {
        OpsReadinessAssessmentEntity entity = assessmentRepository.findByAssessmentId(assessmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment not found: " + assessmentId));
        return OpsReadinessAssessmentDto.fromEntity(entity);
    }

    @Override
    @Transactional
    public OpsReadinessAssessmentDto createAssessment(CreateAssessmentRequest request, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "createAssessment");

        String assessmentId = "ASSESS-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String title = request.resolveTitle();
        String release = request.resolveReleaseVersion();
        String env = request.getEnvironment() != null && !request.getEnvironment().isBlank() ? request.getEnvironment().toUpperCase() : "PRODUCTION";

        OpsReadinessAssessmentEntity assessment = OpsReadinessAssessmentEntity.builder()
                .assessmentId(assessmentId)
                .title(title)
                .releaseVersion(release)
                .environment(env)
                .lifecycleStatus("IN_REVIEW")
                .readinessScore(BigDecimal.ZERO)
                .totalItems(0)
                .passedItems(0)
                .failedItems(0)
                .blockingFailures(0)
                .pendingReviews(0)
                .assessedBy(actorEmail)
                .notes(request.resolveNotes())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        assessment = assessmentRepository.save(assessment);

        // Seed item results for all active checklist items
        List<OpsChecklistItemEntity> checklistItems = checklistItemRepository.findByStatus("ACTIVE");
        if (checklistItems.isEmpty()) {
            checklistItems = checklistItemRepository.findAll();
        }

        List<OpsReadinessItemResultEntity> results = new ArrayList<>();
        for (OpsChecklistItemEntity item : checklistItems) {
            OpsReadinessItemResultEntity result = OpsReadinessItemResultEntity.builder()
                    .resultId("RES-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .assessment(assessment)
                    .itemId(item.getItemId())
                    .outcome("NOT_STARTED")
                    .createdAt(Instant.now())
                    .build();
            results.add(result);
        }
        itemResultRepository.saveAll(results);

        assessment.setResults(results);
        assessment.setTotalItems(results.size());
        assessment.setPendingReviews(results.size());
        assessment = assessmentRepository.save(assessment);

        return OpsReadinessAssessmentDto.fromEntity(assessment);
    }

    @Override
    @Transactional
    public OpsReadinessItemResultDto submitItemResult(String assessmentId, String itemId, SubmitItemResultRequest request, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "submitItemResult");

        OpsReadinessAssessmentEntity assessment = assessmentRepository.findByAssessmentId(assessmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment not found: " + assessmentId));

        if ("APPROVED".equalsIgnoreCase(assessment.getLifecycleStatus())) {
            throw new BusinessException("Cannot modify items of an approved assessment");
        }

        OpsReadinessItemResultEntity result = itemResultRepository.findByAssessmentAssessmentIdAndItemId(assessmentId, itemId)
                .orElseGet(() -> OpsReadinessItemResultEntity.builder()
                        .resultId("RES-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .assessment(assessment)
                        .itemId(itemId)
                        .createdAt(Instant.now())
                        .build());

        String outcome = request.resolveOutcome();
        result.setOutcome(outcome);
        result.setEvidenceReference(request.resolveEvidenceReference());

        String hash = request.resolveEvidenceHash();
        if (hash == null || hash.isBlank()) {
            hash = computeSha256(assessmentId + ":" + itemId + ":" + outcome + ":" + result.getEvidenceReference());
        }
        result.setEvidenceHash(hash);
        result.setVerifiedBy(actorEmail);
        result.setVerifiedAt(Instant.now());
        result.setNotes(request.resolveNotes());
        result.setJustification(request.getJustification());

        result = itemResultRepository.save(result);

        // Re-evaluate assessment
        evaluateAssessmentInternal(assessment);

        return OpsReadinessItemResultDto.fromEntity(result);
    }

    @Override
    public List<OpsReadinessItemResultDto> getAssessmentItemResults(String assessmentId) {
        return itemResultRepository.findByAssessmentAssessmentId(assessmentId).stream()
                .map(OpsReadinessItemResultDto::fromEntity)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public OpsReadinessAssessmentDto evaluateAssessment(String assessmentId, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "evaluateAssessment");

        OpsReadinessAssessmentEntity assessment = assessmentRepository.findByAssessmentId(assessmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment not found: " + assessmentId));

        evaluateAssessmentInternal(assessment);

        return OpsReadinessAssessmentDto.fromEntity(assessment);
    }

    private void evaluateAssessmentInternal(OpsReadinessAssessmentEntity assessment) {
        List<OpsReadinessItemResultEntity> results = itemResultRepository.findByAssessmentAssessmentId(assessment.getAssessmentId());
        int total = results.size();
        int passed = 0;
        int failed = 0;
        int pending = 0;
        int blockingFailures = 0;

        for (OpsReadinessItemResultEntity res : results) {
            String out = res.getOutcome() != null ? res.getOutcome().toUpperCase() : "NOT_STARTED";
            if ("PASS".equals(out) || "PASSED".equals(out)) {
                passed++;
            } else if ("FAIL".equals(out) || "FAILED".equals(out) || "BLOCKED".equals(out)) {
                failed++;
            } else {
                pending++;
            }

            // Check if item is blocking (INV-OPS-02)
            Optional<OpsChecklistItemEntity> itemOpt = checklistItemRepository.findByItemId(res.getItemId());
            if (itemOpt.isPresent()) {
                OpsChecklistItemEntity item = itemOpt.get();
                if (item.isBlocking() && ("FAIL".equals(out) || "FAILED".equals(out) || "BLOCKED".equals(out))) {
                    // Check for active unexpired exception (INV-OPS-07)
                    Optional<OpsExceptionEntity> excOpt = exceptionRepository.findByAssessmentIdAndItemIdAndStatus(
                            assessment.getAssessmentId(), item.getItemId(), "APPROVED");
                    if (excOpt.isEmpty()) {
                        excOpt = exceptionRepository.findByAssessmentIdAndItemIdAndStatus(
                                assessment.getAssessmentId(), item.getItemId(), "ACTIVE");
                    }

                    if (excOpt.isPresent()) {
                        OpsExceptionEntity exc = excOpt.get();
                        if (exc.getExpiresAt() != null && exc.getExpiresAt().isBefore(Instant.now())) {
                            exc.setStatus("EXPIRED");
                            exceptionRepository.save(exc);
                            blockingFailures++;
                        }
                        // Unexpired exception exempts item from blocking failure
                    } else {
                        blockingFailures++;
                    }
                }
            }
        }

        double scoreVal = total > 0 ? ((double) passed / total) * 100.0 : 0.0;
        BigDecimal score = BigDecimal.valueOf(scoreVal).setScale(2, RoundingMode.HALF_UP);

        assessment.setTotalItems(total);
        assessment.setPassedItems(passed);
        assessment.setFailedItems(failed);
        assessment.setPendingReviews(pending);
        assessment.setBlockingFailures(blockingFailures);
        assessment.setReadinessScore(score);

        // Invariant INV-OPS-02: Blocker Gate
        if (blockingFailures > 0) {
            assessment.setLifecycleStatus("BLOCKED");
        } else if ("BLOCKED".equalsIgnoreCase(assessment.getLifecycleStatus())) {
            assessment.setLifecycleStatus("IN_REVIEW");
        }

        assessment.setUpdatedAt(Instant.now());
        assessmentRepository.save(assessment);
    }

    @Override
    @Transactional
    public OpsReadinessAssessmentDto approveAssessment(String assessmentId, ApproveAssessmentRequest request, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "approveAssessment");

        OpsReadinessAssessmentEntity assessment = assessmentRepository.findByAssessmentId(assessmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment not found: " + assessmentId));

        String decision = request.getDecision().toUpperCase();
        if ("APPROVED".equals(decision) || "EXCEPTION_APPROVED".equals(decision)) {
            // Re-evaluate to verify blockers fresh
            evaluateAssessmentInternal(assessment);

            if (assessment.getBlockingFailures() > 0 || "BLOCKED".equalsIgnoreCase(assessment.getLifecycleStatus())) {
                throw new BusinessException("Cannot approve assessment: Blocker gate INV-OPS-02 violated. " +
                        assessment.getBlockingFailures() + " blocking item(s) failed without active unexpired exception.");
            }

            assessment.setLifecycleStatus(decision);
            assessment.setApprovedBy(actorEmail);
            assessment.setApprovedAt(Instant.now());
            if (request.resolveNotes() != null) {
                assessment.setNotes(request.resolveNotes());
            }
        } else if ("REJECTED".equals(decision)) {
            assessment.setLifecycleStatus("REJECTED");
            if (request.resolveNotes() != null) {
                assessment.setNotes(request.resolveNotes());
            }
        } else {
            throw new BusinessException("Invalid decision: " + request.getDecision() + ". Must be APPROVED or REJECTED.");
        }

        assessment.setUpdatedAt(Instant.now());
        assessment = assessmentRepository.save(assessment);
        return OpsReadinessAssessmentDto.fromEntity(assessment);
    }

    @Override
    public List<OpsRunbookDto> listRunbooks(String category, String severity, String status) {
        List<OpsRunbookEntity> list;
        if (status != null && !status.isBlank()) {
            list = runbookRepository.findByStatus(status.toUpperCase());
        } else {
            list = runbookRepository.findAllByOrderByCreatedAtDesc();
        }

        if (category != null && !category.isBlank()) {
            list = list.stream().filter(r -> category.equalsIgnoreCase(r.getCategory())).collect(Collectors.toList());
        }
        if (severity != null && !severity.isBlank()) {
            list = list.stream().filter(r -> severity.equalsIgnoreCase(r.getSeverity())).collect(Collectors.toList());
        }

        return list.stream().map(OpsRunbookDto::fromEntity).collect(Collectors.toList());
    }

    @Override
    public OpsRunbookDto getRunbook(String runbookId) {
        OpsRunbookEntity entity = runbookRepository.findByRunbookId(runbookId)
                .orElseThrow(() -> new ResourceNotFoundException("Runbook not found: " + runbookId));
        return OpsRunbookDto.fromEntity(entity);
    }

    @Override
    @Transactional
    public OpsRunbookDto createRunbook(CreateRunbookRequest request, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "createRunbook");

        String runbookId = request.resolveRunbookId();
        if (runbookId == null || runbookId.isBlank()) {
            runbookId = "RB-OPS-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        }

        if (runbookRepository.findByRunbookId(runbookId).isPresent()) {
            throw new BusinessException("Runbook with ID already exists: " + runbookId);
        }

        OpsRunbookEntity runbook = OpsRunbookEntity.builder()
                .runbookId(runbookId)
                .title(request.getTitle())
                .category(request.getCategory() != null ? request.getCategory().toUpperCase() : "APPLICATION")
                .severity(request.getSeverity() != null ? request.getSeverity().toUpperCase() : "HIGH")
                .currentVersion(1)
                .status("ACTIVE")
                .symptoms(request.resolveSymptoms())
                .diagnosticSteps(request.resolveDiagnosticSteps())
                .remediationSteps(request.resolveRemediationSteps())
                .rollbackSteps(request.resolveRollbackSteps())
                .verificationSteps(request.resolveVerificationSteps())
                .escalationCriteria(request.resolveEscalationCriteria())
                .ownerRole(request.getOwnerRole() != null ? request.getOwnerRole() : "ROLE_SUPPORT_LEAD")
                .authorEmail(actorEmail)
                .relatedAlertRule(request.getRelatedAlertRule())
                .relatedIncidentCategory(request.getRelatedIncidentCategory())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        runbook = runbookRepository.save(runbook);

        // Version 1 snapshot (INV-OPS-03)
        OpsRunbookVersionEntity versionEntity = OpsRunbookVersionEntity.builder()
                .versionId("VER-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .runbookId(runbook.getRunbookId())
                .version(1)
                .contentJson(writeJson(runbook))
                .changeSummary("Initial publication")
                .status("ACTIVE")
                .createdBy(actorEmail)
                .createdAt(Instant.now())
                .build();
        runbookVersionRepository.save(versionEntity);

        return OpsRunbookDto.fromEntity(runbook);
    }

    @Override
    @Transactional
    public OpsRunbookDto updateRunbook(String runbookId, UpdateRunbookRequest request, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "updateRunbook");

        OpsRunbookEntity runbook = runbookRepository.findByRunbookId(runbookId)
                .orElseThrow(() -> new ResourceNotFoundException("Runbook not found: " + runbookId));

        // Archive prior state (INV-OPS-03)
        OpsRunbookVersionEntity priorVersion = OpsRunbookVersionEntity.builder()
                .versionId("VER-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .runbookId(runbook.getRunbookId())
                .version(runbook.getCurrentVersion())
                .contentJson(writeJson(runbook))
                .changeSummary(request.getChangeSummary() != null ? request.getChangeSummary() : "Updated to version " + (runbook.getCurrentVersion() + 1))
                .status("SUPERSEDED")
                .createdBy(actorEmail)
                .createdAt(Instant.now())
                .build();
        runbookVersionRepository.save(priorVersion);

        int nextVersion = runbook.getCurrentVersion() + 1;
        runbook.setCurrentVersion(nextVersion);

        if (request.getTitle() != null && !request.getTitle().isBlank()) runbook.setTitle(request.getTitle());
        if (request.getCategory() != null && !request.getCategory().isBlank()) runbook.setCategory(request.getCategory().toUpperCase());
        if (request.getSeverity() != null && !request.getSeverity().isBlank()) runbook.setSeverity(request.getSeverity().toUpperCase());
        if (request.getStatus() != null && !request.getStatus().isBlank()) runbook.setStatus(request.getStatus().toUpperCase());
        if (request.resolveSymptoms() != null) runbook.setSymptoms(request.resolveSymptoms());
        if (request.resolveDiagnosticSteps() != null) runbook.setDiagnosticSteps(request.resolveDiagnosticSteps());
        if (request.resolveRemediationSteps() != null) runbook.setRemediationSteps(request.resolveRemediationSteps());
        if (request.resolveRollbackSteps() != null) runbook.setRollbackSteps(request.resolveRollbackSteps());
        if (request.resolveVerificationSteps() != null) runbook.setVerificationSteps(request.resolveVerificationSteps());
        if (request.resolveEscalationCriteria() != null) runbook.setEscalationCriteria(request.resolveEscalationCriteria());

        runbook.setUpdatedAt(Instant.now());
        runbook = runbookRepository.save(runbook);

        return OpsRunbookDto.fromEntity(runbook);
    }

    @Override
    @Transactional
    public OpsRunbookDto approveRunbook(String runbookId, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "approveRunbook");

        OpsRunbookEntity runbook = runbookRepository.findByRunbookId(runbookId)
                .orElseThrow(() -> new ResourceNotFoundException("Runbook not found: " + runbookId));

        runbook.setApprovedBy(actorEmail);
        runbook.setApprovedAt(Instant.now());
        runbook.setStatus("APPROVED");
        runbook.setUpdatedAt(Instant.now());

        runbook = runbookRepository.save(runbook);
        return OpsRunbookDto.fromEntity(runbook);
    }

    @Override
    public List<OpsRunbookDrillDto> listDrills(String runbookId, String drillType, String outcome) {
        List<OpsRunbookDrillEntity> list;
        if (runbookId != null && !runbookId.isBlank()) {
            list = drillRepository.findByRunbookIdOrderByExecutedAtDesc(runbookId);
        } else {
            list = drillRepository.findAllByOrderByExecutedAtDesc();
        }

        if (drillType != null && !drillType.isBlank()) {
            list = list.stream().filter(d -> drillType.equalsIgnoreCase(d.getDrillType())).collect(Collectors.toList());
        }
        if (outcome != null && !outcome.isBlank()) {
            list = list.stream().filter(d -> outcome.equalsIgnoreCase(d.getOutcome())).collect(Collectors.toList());
        }

        return list.stream().map(OpsRunbookDrillDto::fromEntity).collect(Collectors.toList());
    }

    @Override
    public OpsRunbookDrillDto getDrill(String drillId) {
        OpsRunbookDrillEntity entity = drillRepository.findByDrillId(drillId)
                .orElseThrow(() -> new ResourceNotFoundException("Drill not found: " + drillId));
        return OpsRunbookDrillDto.fromEntity(entity);
    }

    @Override
    @Transactional
    public OpsRunbookDrillDto executeDrill(ExecuteDrillRequest request, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "executeDrill");

        OpsRunbookEntity runbook = runbookRepository.findByRunbookId(request.getRunbookId())
                .orElseThrow(() -> new ResourceNotFoundException("Runbook not found: " + request.getRunbookId()));

        String drillId = "DRILL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String outcome = request.getOutcome() != null ? request.getOutcome().toUpperCase() : "SUCCESS";
        int duration = request.getDurationMinutes() != null ? request.getDurationMinutes() : 20;

        String findings = request.resolveFindings();
        String evidenceHash = computeSha256(drillId + ":" + runbook.getRunbookId() + ":" + outcome + ":" + System.currentTimeMillis());

        OpsRunbookDrillEntity drill = OpsRunbookDrillEntity.builder()
                .drillId(drillId)
                .runbookId(runbook.getRunbookId())
                .drillType(request.resolveDrillType())
                .environment(request.resolveEnvironment())
                .outcome(outcome)
                .executedBy(actorEmail)
                .durationMinutes(duration)
                .findings(findings)
                .evidenceHash(evidenceHash)
                .executedAt(Instant.now())
                .build();

        drill = drillRepository.save(drill);

        // Update runbook lastExercisedAt
        runbook.setLastExercisedAt(Instant.now());
        runbookRepository.save(runbook);

        return OpsRunbookDrillDto.fromEntity(drill);
    }

    @Override
    public List<OpsExceptionDto> listExceptions(String assessmentId, String status) {
        List<OpsExceptionEntity> list;
        if (assessmentId != null && !assessmentId.isBlank()) {
            list = exceptionRepository.findByAssessmentId(assessmentId);
        } else {
            list = exceptionRepository.findAllByOrderByCreatedAtDesc();
        }

        if (status != null && !status.isBlank()) {
            list = list.stream().filter(e -> status.equalsIgnoreCase(e.getStatus())).collect(Collectors.toList());
        }

        return list.stream().map(OpsExceptionDto::fromEntity).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public OpsExceptionDto createException(CreateExceptionRequest request, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "createException");

        if (request.getExpiresAt() == null || request.getExpiresAt().isBefore(Instant.now())) {
            throw new BusinessException("Exception expiration must be a future timestamp (INV-OPS-07)");
        }

        String exceptionId = "EXC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        OpsExceptionEntity exc = OpsExceptionEntity.builder()
                .exceptionId(exceptionId)
                .assessmentId(request.getAssessmentId() != null ? request.getAssessmentId() : "GLOBAL")
                .itemId(request.getItemId() != null ? request.getItemId() : "ALL")
                .reason(request.resolveReason())
                .compensatingControls(request.resolveCompensatingControls())
                .residualRisk(request.resolveResidualRisk())
                .approvedBy(actorEmail)
                .status("APPROVED")
                .expiresAt(request.getExpiresAt())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        exc = exceptionRepository.save(exc);

        // If tied to an assessment, re-evaluate to unblock if applicable
        if (request.getAssessmentId() != null) {
            assessmentRepository.findByAssessmentId(request.getAssessmentId()).ifPresent(this::evaluateAssessmentInternal);
        }

        return OpsExceptionDto.fromEntity(exc);
    }

    @Override
    @Transactional
    public OpsExceptionDto revokeException(String exceptionId, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "revokeException");

        OpsExceptionEntity exc = exceptionRepository.findByExceptionId(exceptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Exception not found: " + exceptionId));

        exc.setStatus("REVOKED");
        exc.setUpdatedAt(Instant.now());

        exc = exceptionRepository.save(exc);

        if (exc.getAssessmentId() != null) {
            assessmentRepository.findByAssessmentId(exc.getAssessmentId()).ifPresent(this::evaluateAssessmentInternal);
        }

        return OpsExceptionDto.fromEntity(exc);
    }

    @Override
    public List<OpsRiskDto> listRisks(String severity, String status) {
        List<OpsRiskEntity> list;
        if (severity != null && !severity.isBlank()) {
            list = riskRepository.findBySeverity(severity.toUpperCase());
        } else {
            list = riskRepository.findAllByOrderByCreatedAtDesc();
        }

        if (status != null && !status.isBlank()) {
            list = list.stream().filter(r -> status.equalsIgnoreCase(r.getStatus())).collect(Collectors.toList());
        }

        return list.stream().map(OpsRiskDto::fromEntity).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public OpsRiskDto createRisk(CreateRiskRequest request, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "createRisk");

        String riskId = "RISK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        OpsRiskEntity risk = OpsRiskEntity.builder()
                .riskId(riskId)
                .title(request.resolveTitle())
                .description(request.resolveDescription() != null ? request.resolveDescription() : request.resolveTitle())
                .severity(request.getSeverity() != null ? request.getSeverity().toUpperCase() : "MEDIUM")
                .status("OPEN")
                .ownerEmail(request.resolveOwnerEmail() != null ? request.resolveOwnerEmail() : actorEmail)
                .targetResolutionDate(request.getTargetResolutionDate())
                .mitigationPlan(request.getMitigationPlan())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        risk = riskRepository.save(risk);
        return OpsRiskDto.fromEntity(risk);
    }

    @Override
    @Transactional
    public OpsRiskDto updateRiskStatus(String riskId, String status, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "updateRiskStatus");

        OpsRiskEntity risk = riskRepository.findByRiskId(riskId)
                .orElseThrow(() -> new ResourceNotFoundException("Risk not found: " + riskId));

        risk.setStatus(status.toUpperCase());
        risk.setUpdatedAt(Instant.now());

        risk = riskRepository.save(risk);
        return OpsRiskDto.fromEntity(risk);
    }

    private void assertNotAuditor(String actorRole, String operation) {
        if (actorRole != null && (actorRole.contains("ROLE_SUPPORT_AUDITOR") || actorRole.contains("ROLE_SUPPORT_QUALITY_AUDITOR"))) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied mutation [{}]", actorRole, operation);
            throw new SecurityException("Auditor Zero-Mutation Guard: Role [" + actorRole + "] is read-only and prohibited from performing mutation [" + operation + "].");
        }
    }

    private String computeSha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedhash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : encodedhash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }

    private String writeJson(Object obj) {
        if (obj == null) return null;
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }
}
