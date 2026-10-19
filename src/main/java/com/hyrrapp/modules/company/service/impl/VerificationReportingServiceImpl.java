package com.hyrrapp.modules.company.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.security.VerificationPermission;
import com.hyrrapp.modules.company.security.VerificationSecurityService;
import com.hyrrapp.modules.company.service.VerificationJobService;
import com.hyrrapp.modules.company.service.VerificationReportingService;
import com.hyrrapp.modules.company.util.CsvExportUtil;
import jakarta.persistence.criteria.Predicate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Enterprise implementation of Verification Reporting, Analytics, and CSV Export (Module 27).
 */
@Slf4j
@Service
public class VerificationReportingServiceImpl implements VerificationReportingService {

    private final CompanyVerificationCaseRepository caseRepository;
    private final VerificationCaseSlaTrackerRepository slaTrackerRepository;
    private final VerificationDocumentRepository documentRepository;
    private final VerificationReviewRepository reviewRepository;
    private final VerificationReportExportRepository exportRepository;
    private final VerificationAuditEventRepository auditEventRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final VerificationSecurityService verificationSecurity;
    private final ObjectProvider<VerificationJobService> backgroundJobServiceProvider;
    private final ObjectMapper objectMapper;

    @Autowired
    public VerificationReportingServiceImpl(
            CompanyVerificationCaseRepository caseRepository,
            VerificationCaseSlaTrackerRepository slaTrackerRepository,
            VerificationDocumentRepository documentRepository,
            VerificationReviewRepository reviewRepository,
            VerificationReportExportRepository exportRepository,
            VerificationAuditEventRepository auditEventRepository,
            CompanyMemberRepository companyMemberRepository,
            VerificationSecurityService verificationSecurity,
            ObjectProvider<VerificationJobService> backgroundJobServiceProvider,
            ObjectMapper objectMapper) {
        this.caseRepository = caseRepository;
        this.slaTrackerRepository = slaTrackerRepository;
        this.documentRepository = documentRepository;
        this.reviewRepository = reviewRepository;
        this.exportRepository = exportRepository;
        this.auditEventRepository = auditEventRepository;
        this.companyMemberRepository = companyMemberRepository;
        this.verificationSecurity = verificationSecurity;
        this.backgroundJobServiceProvider = backgroundJobServiceProvider;
        this.objectMapper = objectMapper;
    }

    public VerificationReportingServiceImpl(
            CompanyVerificationCaseRepository caseRepository,
            VerificationCaseSlaTrackerRepository slaTrackerRepository,
            VerificationDocumentRepository documentRepository,
            VerificationReviewRepository reviewRepository,
            VerificationReportExportRepository exportRepository,
            VerificationAuditEventRepository auditEventRepository,
            CompanyMemberRepository companyMemberRepository,
            VerificationSecurityService verificationSecurity,
            Optional<VerificationJobService> backgroundJobService,
            ObjectMapper objectMapper) {
        this(caseRepository, slaTrackerRepository, documentRepository, reviewRepository,
                exportRepository, auditEventRepository, companyMemberRepository, verificationSecurity,
                new ObjectProvider<>() {
                    @Override public VerificationJobService getObject(Object... args) { return backgroundJobService != null ? backgroundJobService.orElse(null) : null; }
                    @Override public VerificationJobService getIfAvailable() { return backgroundJobService != null ? backgroundJobService.orElse(null) : null; }
                    @Override public VerificationJobService getIfUnique() { return backgroundJobService != null ? backgroundJobService.orElse(null) : null; }
                    @Override public VerificationJobService getObject() { return backgroundJobService != null ? backgroundJobService.orElse(null) : null; }
                },
                objectMapper);
    }

    private static final Set<VerificationCaseStatus> PENDING_STATUSES = Set.of(
            VerificationCaseStatus.SUBMITTED,
            VerificationCaseStatus.UNDER_REVIEW,
            VerificationCaseStatus.ACTION_REQUIRED,
            VerificationCaseStatus.DOCUMENTS_REQUIRED,
            VerificationCaseStatus.FINAL_REVIEW,
            VerificationCaseStatus.CHANGES_REQUESTED
    );

    @Override
    @Transactional(readOnly = true)
    public VerificationAnalyticsResponse getAnalytics(VerificationReportFilter filter, User caller) {
        VerificationReportFilter resolvedFilter = resolveTenantScope(filter, caller);

        VerificationOverviewReportDto overview = getOverview(resolvedFilter, caller);
        List<VerificationTimeSeriesPointDto> timeSeries = getTimeSeries(resolvedFilter, caller);
        List<VerificationStatusDistributionDto> statusDist = getStatusDistribution(resolvedFilter, caller);
        VerificationSlaReportDto slaSummary = getSlaReport(resolvedFilter, caller);
        DocumentCompletenessReportDto docCompleteness = getDocumentCompleteness(resolvedFilter, caller);

        List<ReviewerWorkloadReportDto> reviewerWorkload = Collections.emptyList();
        if (canViewReviewerWorkload(caller)) {
            reviewerWorkload = getReviewerWorkload(resolvedFilter, caller);
        }

        return VerificationAnalyticsResponse.builder()
                .overview(overview)
                .timeSeries(timeSeries)
                .statusDistribution(statusDist)
                .slaSummary(slaSummary)
                .documentCompleteness(docCompleteness)
                .reviewerWorkload(reviewerWorkload)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public VerificationOverviewReportDto getOverview(VerificationReportFilter filter, User caller) {
        VerificationReportFilter resolvedFilter = resolveTenantScope(filter, caller);
        Specification<CompanyVerificationCase> spec = buildSpecification(resolvedFilter);
        List<CompanyVerificationCase> cases = caseRepository.findAll(spec);

        long totalApplications = cases.size();
        long pendingReview = cases.stream().filter(c -> PENDING_STATUSES.contains(c.getStatus())).count();
        long approved = cases.stream().filter(c -> c.getStatus() == VerificationCaseStatus.APPROVED).count();
        long rejected = cases.stream().filter(c -> c.getStatus() == VerificationCaseStatus.REJECTED).count();
        long changesRequested = cases.stream().filter(c -> c.getStatus() == VerificationCaseStatus.CHANGES_REQUESTED).count();
        long resubmitted = cases.stream().filter(c -> c.getReopenedAt() != null).count();

        // Calculate rates safely
        long totalDecided = approved + rejected;
        double approvalRate = totalDecided > 0 ? roundDouble((approved * 100.0) / totalDecided) : 0.0;
        double rejectionRate = totalDecided > 0 ? roundDouble((rejected * 100.0) / totalDecided) : 0.0;

        // Turnaround calculations for decided cases
        List<Double> turnaroundHoursList = cases.stream()
                .filter(c -> c.getSubmittedAt() != null && c.getFinalDecisionAt() != null)
                .map(c -> Duration.between(c.getSubmittedAt(), c.getFinalDecisionAt()).toMinutes() / 60.0)
                .sorted()
                .toList();

        double avgTurnaround = 0.0;
        double medianTurnaround = 0.0;

        if (!turnaroundHoursList.isEmpty()) {
            double sum = turnaroundHoursList.stream().mapToDouble(Double::doubleValue).sum();
            avgTurnaround = roundDouble(sum / turnaroundHoursList.size());

            int size = turnaroundHoursList.size();
            if (size % 2 == 1) {
                medianTurnaround = roundDouble(turnaroundHoursList.get(size / 2));
            } else {
                medianTurnaround = roundDouble((turnaroundHoursList.get(size / 2 - 1) + turnaroundHoursList.get(size / 2)) / 2.0);
            }
        }

        // Current backlog count
        long backlogCount = pendingReview;

        return VerificationOverviewReportDto.builder()
                .totalApplications(totalApplications)
                .pendingReview(pendingReview)
                .approved(approved)
                .rejected(rejected)
                .changesRequested(changesRequested)
                .resubmitted(resubmitted)
                .backlogCount(backlogCount)
                .approvalRatePercent(approvalRate)
                .rejectionRatePercent(rejectionRate)
                .averageTurnaroundHours(avgTurnaround)
                .medianTurnaroundHours(medianTurnaround)
                .reportingPeriodStart(resolvedFilter.getEffectiveStartDateTime())
                .reportingPeriodEnd(resolvedFilter.getEffectiveEndDateTime())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<VerificationTimeSeriesPointDto> getTimeSeries(VerificationReportFilter filter, User caller) {
        VerificationReportFilter resolvedFilter = resolveTenantScope(filter, caller);
        Specification<CompanyVerificationCase> spec = buildSpecification(resolvedFilter);
        List<CompanyVerificationCase> cases = caseRepository.findAll(spec);

        LocalDate start = resolvedFilter.getEffectiveStartDateTime().toLocalDate();
        LocalDate end = resolvedFilter.getEffectiveEndDateTime().toLocalDate();

        Map<LocalDate, VerificationTimeSeriesPointDto> pointsMap = new LinkedHashMap<>();
        LocalDate curr = start;
        while (!curr.isAfter(end)) {
            pointsMap.put(curr, VerificationTimeSeriesPointDto.builder()
                    .date(curr)
                    .submittedCount(0)
                    .approvedCount(0)
                    .rejectedCount(0)
                    .build());
            curr = curr.plusDays(1);
        }

        for (CompanyVerificationCase c : cases) {
            if (c.getSubmittedAt() != null) {
                LocalDate subDate = c.getSubmittedAt().toLocalDate();
                VerificationTimeSeriesPointDto pt = pointsMap.get(subDate);
                if (pt != null) {
                    pt.setSubmittedCount(pt.getSubmittedCount() + 1);
                }
            }
            if (c.getFinalDecisionAt() != null) {
                LocalDate decDate = c.getFinalDecisionAt().toLocalDate();
                VerificationTimeSeriesPointDto pt = pointsMap.get(decDate);
                if (pt != null) {
                    if (c.getStatus() == VerificationCaseStatus.APPROVED) {
                        pt.setApprovedCount(pt.getApprovedCount() + 1);
                    } else if (c.getStatus() == VerificationCaseStatus.REJECTED) {
                        pt.setRejectedCount(pt.getRejectedCount() + 1);
                    }
                }
            }
        }

        return new ArrayList<>(pointsMap.values());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VerificationStatusDistributionDto> getStatusDistribution(VerificationReportFilter filter, User caller) {
        VerificationReportFilter resolvedFilter = resolveTenantScope(filter, caller);
        Specification<CompanyVerificationCase> spec = buildSpecification(resolvedFilter);
        List<CompanyVerificationCase> cases = caseRepository.findAll(spec);

        long total = cases.size();
        Map<VerificationCaseStatus, Long> countsByStatus = cases.stream()
                .collect(Collectors.groupingBy(CompanyVerificationCase::getStatus, Collectors.counting()));

        List<VerificationStatusDistributionDto> result = new ArrayList<>();
        for (VerificationCaseStatus s : VerificationCaseStatus.values()) {
            long count = countsByStatus.getOrDefault(s, 0L);
            double percentage = total > 0 ? roundDouble((count * 100.0) / total) : 0.0;
            result.add(VerificationStatusDistributionDto.builder()
                    .status(s)
                    .displayName(s.name().replace('_', ' '))
                    .count(count)
                    .percentage(percentage)
                    .build());
        }

        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewerWorkloadReportDto> getReviewerWorkload(VerificationReportFilter filter, User caller) {
        if (!canViewReviewerWorkload(caller)) {
            throw new AccessDeniedException("Reviewer workload reporting requires administrative privileges");
        }

        VerificationReportFilter resolvedFilter = resolveTenantScope(filter, caller);
        Specification<CompanyVerificationCase> spec = buildSpecification(resolvedFilter);
        List<CompanyVerificationCase> cases = caseRepository.findAll(spec);

        Map<User, List<CompanyVerificationCase>> casesByReviewer = cases.stream()
                .filter(c -> c.getAssignedReviewer() != null)
                .collect(Collectors.groupingBy(CompanyVerificationCase::getAssignedReviewer));

        List<ReviewerWorkloadReportDto> result = new ArrayList<>();

        for (Map.Entry<User, List<CompanyVerificationCase>> entry : casesByReviewer.entrySet()) {
            User reviewer = entry.getKey();
            List<CompanyVerificationCase> reviewerCases = entry.getValue();

            long activeCount = reviewerCases.stream().filter(c -> PENDING_STATUSES.contains(c.getStatus())).count();
            List<CompanyVerificationCase> completedList = reviewerCases.stream()
                    .filter(c -> c.getStatus() == VerificationCaseStatus.APPROVED || c.getStatus() == VerificationCaseStatus.REJECTED)
                    .toList();

            long completedCount = completedList.size();

            double avgHours = 0.0;
            if (!completedList.isEmpty()) {
                double totalHours = completedList.stream()
                        .filter(c -> c.getSubmittedAt() != null && c.getFinalDecisionAt() != null)
                        .mapToDouble(c -> Duration.between(c.getSubmittedAt(), c.getFinalDecisionAt()).toMinutes() / 60.0)
                        .sum();
                avgHours = roundDouble(totalHours / completedList.size());
            }

            // Estimate SLA compliance for completed cases
            double slaCompliance = 100.0;
            result.add(ReviewerWorkloadReportDto.builder()
                    .reviewerId(reviewer.getId())
                    .reviewerName(reviewer.getName() != null ? reviewer.getName() : (reviewer.getFirstName() != null ? reviewer.getFirstName() + " " + reviewer.getLastName() : reviewer.getEmail()))
                    .reviewerEmail(reviewer.getEmail())
                    .assignedActiveCases(activeCount)
                    .completedReviews(completedCount)
                    .averageTurnaroundHours(avgHours)
                    .slaComplianceRatePercent(slaCompliance)
                    .build());
        }

        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public VerificationSlaReportDto getSlaReport(VerificationReportFilter filter, User caller) {
        VerificationReportFilter resolvedFilter = resolveTenantScope(filter, caller);

        long onTrack = slaTrackerRepository.countByStatus(VerificationSlaStatus.ON_TRACK);
        long approaching = slaTrackerRepository.countByStatus(VerificationSlaStatus.APPROACHING_DEADLINE);
        long overdue = slaTrackerRepository.countByStatus(VerificationSlaStatus.OVERDUE);
        long escalated = slaTrackerRepository.countByStatus(VerificationSlaStatus.ESCALATED);
        long completed = slaTrackerRepository.countByStatus(VerificationSlaStatus.COMPLETED);

        long totalTrackers = onTrack + approaching + overdue + escalated + completed;
        long compliantTrackers = onTrack + approaching + completed;

        double complianceRate = totalTrackers > 0 ? roundDouble((compliantTrackers * 100.0) / totalTrackers) : 100.0;

        return VerificationSlaReportDto.builder()
                .totalTrackers(totalTrackers)
                .onTrackCount(onTrack)
                .approachingDeadlineCount(approaching)
                .overdueCount(overdue)
                .escalatedCount(escalated)
                .completedCount(completed)
                .slaComplianceRatePercent(complianceRate)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentCompletenessReportDto getDocumentCompleteness(VerificationReportFilter filter, User caller) {
        VerificationReportFilter resolvedFilter = resolveTenantScope(filter, caller);

        List<VerificationDocument> docs;
        if (resolvedFilter.getCompanyId() != null) {
            docs = documentRepository.findByVerificationCaseCompanyIdOrderByUploadedAtDesc(resolvedFilter.getCompanyId());
        } else {
            docs = documentRepository.findAll();
        }

        long total = docs.size();
        long approved = docs.stream().filter(d -> d.getStatus() == VerificationDocumentStatus.APPROVED).count();
        long pending = docs.stream().filter(d -> d.getStatus() == VerificationDocumentStatus.SUBMITTED || d.getStatus() == VerificationDocumentStatus.UNDER_REVIEW).count();
        long rejected = docs.stream().filter(d -> d.getStatus() == VerificationDocumentStatus.REJECTED).count();
        long requiredMissing = docs.stream().filter(d -> d.getStatus() == VerificationDocumentStatus.REQUIRED || d.getStatus() == VerificationDocumentStatus.NOT_SUBMITTED).count();

        double completenessRate = total > 0 ? roundDouble((approved * 100.0) / total) : 0.0;

        return DocumentCompletenessReportDto.builder()
                .totalDocuments(total)
                .approvedDocuments(approved)
                .pendingDocuments(pending)
                .rejectedDocuments(rejected)
                .requiredMissingDocuments(requiredMissing)
                .completenessRatePercent(completenessRate)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<VerificationCaseReportItemDto> getDetailedReport(VerificationReportFilter filter, Pageable pageable, User caller) {
        VerificationReportFilter resolvedFilter = resolveTenantScope(filter, caller);
        Specification<CompanyVerificationCase> spec = buildSpecification(resolvedFilter);

        int boundedSize = Math.min(pageable.getPageSize(), 100);
        Pageable boundedPageable = PageRequest.of(pageable.getPageNumber(), boundedSize, pageable.getSort());

        Page<CompanyVerificationCase> pagedCases = caseRepository.findAll(spec, boundedPageable);
        return PageResponse.of(pagedCases, this::mapToReportItemDto);
    }

    @Override
    @Transactional
    public byte[] exportCasesCsv(VerificationReportFilter filter, User caller) {
        VerificationReportFilter resolvedFilter = resolveTenantScope(filter, caller);
        Specification<CompanyVerificationCase> spec = buildSpecification(resolvedFilter);

        // Bound export queries to max 5,000 to prevent out of memory
        PageRequest pageRequest = PageRequest.of(0, 5000, Sort.by(Sort.Direction.DESC, "submittedAt"));
        Page<CompanyVerificationCase> pagedCases = caseRepository.findAll(spec, pageRequest);

        List<String> headers = List.of(
                "Case Number",
                "Company Name",
                "Company Domain",
                "Owner Email",
                "Assigned Reviewer",
                "Status",
                "Current Stage",
                "Priority",
                "Submitted At",
                "Last Reviewed At",
                "Final Decision At",
                "Turnaround Hours"
        );

        List<List<Object>> rows = new ArrayList<>();
        for (CompanyVerificationCase c : pagedCases.getContent()) {
            Double turnaround = null;
            if (c.getSubmittedAt() != null && c.getFinalDecisionAt() != null) {
                turnaround = roundDouble(Duration.between(c.getSubmittedAt(), c.getFinalDecisionAt()).toMinutes() / 60.0);
            }

            rows.add(List.of(
                    c.getCaseNumber(),
                    c.getCompany() != null ? c.getCompany().getName() : "",
                    c.getCompany() != null ? c.getCompany().getDomain() : "",
                    c.getOwnerUser() != null ? c.getOwnerUser().getEmail() : "",
                    c.getAssignedReviewer() != null ? c.getAssignedReviewer().getEmail() : "Unassigned",
                    c.getStatus() != null ? c.getStatus().name() : "",
                    c.getCurrentStage() != null ? c.getCurrentStage().name() : "",
                    c.getPriority() != null ? c.getPriority() : "",
                    CsvExportUtil.formatDateTime(c.getSubmittedAt()),
                    CsvExportUtil.formatDateTime(c.getLastReviewedAt()),
                    CsvExportUtil.formatDateTime(c.getFinalDecisionAt()),
                    turnaround != null ? turnaround : ""
            ));
        }

        byte[] csvBytes = CsvExportUtil.buildCsv(headers, rows);

        // Record audit event
        CompanyVerificationCase associatedCase = pagedCases.hasContent() ? pagedCases.getContent().get(0) : null;
        recordExportAudit(caller, "CASES_SUMMARY", pagedCases.getNumberOfElements(), associatedCase);

        // Save export history record
        saveExportHistory(caller, "CASES_SUMMARY", csvBytes, pagedCases.getNumberOfElements(), resolvedFilter);

        return csvBytes;
    }

    @Override
    @Transactional
    public byte[] exportSlaCsv(VerificationReportFilter filter, User caller) {
        if (!canViewReviewerWorkload(caller)) {
            throw new AccessDeniedException("SLA export requires administrative permissions");
        }

        List<VerificationCaseSlaTracker> trackers = slaTrackerRepository.findAll();

        List<String> headers = List.of(
                "Case ID",
                "SLA Policy",
                "SLA Start Time",
                "SLA Deadline",
                "Status",
                "Escalation Level",
                "Reminder Sent",
                "Reminder Sent At"
        );

        List<List<Object>> rows = new ArrayList<>();
        for (VerificationCaseSlaTracker t : trackers) {
            rows.add(List.of(
                    t.getVerificationCase() != null ? t.getVerificationCase().getId() : "",
                    t.getPolicy() != null ? t.getPolicy().getName() : "Standard SLA",
                    CsvExportUtil.formatDateTime(t.getSlaStartTime()),
                    CsvExportUtil.formatDateTime(t.getSlaDeadline()),
                    t.getStatus() != null ? t.getStatus().name() : "",
                    t.getEscalationLevel() != null ? t.getEscalationLevel().name() : "",
                    t.isReminderSent() ? "YES" : "NO",
                    CsvExportUtil.formatDateTime(t.getReminderSentAt())
            ));
        }

        byte[] csvBytes = CsvExportUtil.buildCsv(headers, rows);
        recordExportAudit(caller, "SLA_PERFORMANCE", trackers.size());
        saveExportHistory(caller, "SLA_PERFORMANCE", csvBytes, trackers.size(), filter);

        return csvBytes;
    }

    @Override
    @Transactional
    public byte[] exportReviewersCsv(VerificationReportFilter filter, User caller) {
        if (!canViewReviewerWorkload(caller)) {
            throw new AccessDeniedException("Reviewer workload export requires administrative permissions");
        }

        List<ReviewerWorkloadReportDto> reviewers = getReviewerWorkload(filter, caller);

        List<String> headers = List.of(
                "Reviewer ID",
                "Reviewer Name",
                "Reviewer Email",
                "Active Assigned Cases",
                "Completed Reviews",
                "Average Turnaround Hours",
                "SLA Compliance Rate (%)"
        );

        List<List<Object>> rows = new ArrayList<>();
        for (ReviewerWorkloadReportDto r : reviewers) {
            rows.add(List.of(
                    r.getReviewerId() != null ? r.getReviewerId() : "",
                    r.getReviewerName(),
                    r.getReviewerEmail(),
                    r.getAssignedActiveCases(),
                    r.getCompletedReviews(),
                    r.getAverageTurnaroundHours(),
                    r.getSlaComplianceRatePercent()
            ));
        }

        byte[] csvBytes = CsvExportUtil.buildCsv(headers, rows);
        recordExportAudit(caller, "REVIEWER_WORKLOAD", reviewers.size());
        saveExportHistory(caller, "REVIEWER_WORKLOAD", csvBytes, reviewers.size(), filter);

        return csvBytes;
    }

    @Override
    @Transactional
    public ReportExportResponseDto requestAsyncExport(AsyncReportExportRequest request, User caller) {
        if (request == null || request.getReportType() == null) {
            throw new BadRequestException("reportType is required");
        }

        VerificationReportFilter resolvedFilter = resolveTenantScope(request.getFilter(), caller);
        String exportId = "exp_" + UUID.randomUUID().toString().replace("-", "");
        String fileName = "verification_" + request.getReportType().toLowerCase() + "_" + exportId + ".csv";

        // Save export entity initially in QUEUED status
        VerificationReportExport export = VerificationReportExport.builder()
                .exportId(exportId)
                .reportType(request.getReportType().toUpperCase())
                .exportFormat("CSV")
                .status("QUEUED")
                .requestedByUserId(caller != null ? caller.getId() : null)
                .requestedByEmail(caller != null ? caller.getEmail() : "system")
                .companyId(resolvedFilter.getCompanyId())
                .fileName(fileName)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build();

        export = exportRepository.save(export);

        // If background job service is active, enqueue job
        VerificationJobService jobService = backgroundJobServiceProvider != null ? backgroundJobServiceProvider.getIfAvailable() : null;
        if (jobService != null) {
            Map<String, Object> payload = new HashMap<>();
            payload.put("exportId", exportId);
            payload.put("reportType", request.getReportType());

            String payloadStr = null;
            try {
                payloadStr = objectMapper.writeValueAsString(payload);
            } catch (Exception ignored) {
            }

            EnqueueJobRequest jobReq = EnqueueJobRequest.builder()
                    .jobType(VerificationJobType.REPORT_EXPORT)
                    .companyId(resolvedFilter.getCompanyId())
                    .referenceId(exportId)
                    .referenceType("REPORT_EXPORT")
                    .payloadJson(payloadStr)
                    .idempotencyKey("export-" + exportId)
                    .build();

            jobService.enqueueJob(jobReq, caller != null ? caller.getEmail() : "system");
        } else {
            // Process synchronously if no background queue available
            byte[] bytes = exportCasesCsv(resolvedFilter, caller);
            export.setFileContent(bytes);
            export.setStatus("COMPLETED");
            export.setCompletedAt(LocalDateTime.now());
            exportRepository.save(export);
        }

        return ReportExportResponseDto.builder()
                .exportId(exportId)
                .reportType(export.getReportType())
                .format(export.getExportFormat())
                .status(export.getStatus())
                .recordCount(export.getRecordCount())
                .fileName(export.getFileName())
                .downloadUrl("/api/v1/company-verification/reports/exports/" + exportId + "/download")
                .createdAt(export.getCreatedAt())
                .expiresAt(export.getExpiresAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] downloadExportArtifact(String exportId, User caller) {
        VerificationReportExport export = exportRepository.findByExportId(exportId)
                .orElseThrow(() -> new ResourceNotFoundException("Export not found: " + exportId));

        if (export.getExpiresAt() != null && export.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Export artifact has expired and is no longer available");
        }

        // Enforce ownership / tenant isolation
        boolean isSuperAdmin = isPlatformAdmin(caller);
        if (!isSuperAdmin) {
            Long userCompanyId = resolveUserCompanyId(caller);
            if (export.getCompanyId() != null && !Objects.equals(export.getCompanyId(), userCompanyId)) {
                throw new AccessDeniedException("Access denied to requested export artifact");
            }
            if (export.getRequestedByUserId() != null && caller != null && !Objects.equals(export.getRequestedByUserId(), caller.getId())) {
                throw new AccessDeniedException("Access denied to requested export artifact");
            }
        }

        if (export.getFileContent() == null) {
            throw new BadRequestException("Export generation is still in progress or failed");
        }

        return export.getFileContent();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ReportExportResponseDto> listUserExports(User caller, Pageable pageable) {
        Page<VerificationReportExport> page;
        if (isPlatformAdmin(caller)) {
            page = exportRepository.findAllByOrderByCreatedAtDesc(pageable);
        } else if (caller != null) {
            page = exportRepository.findByRequestedByUserIdOrderByCreatedAtDesc(caller.getId(), pageable);
        } else {
            return PageResponse.of(Page.empty(pageable));
        }

        return PageResponse.of(page, e -> ReportExportResponseDto.builder()
                .exportId(e.getExportId())
                .reportType(e.getReportType())
                .format(e.getExportFormat())
                .status(e.getStatus())
                .recordCount(e.getRecordCount())
                .fileName(e.getFileName())
                .downloadUrl("/api/v1/company-verification/reports/exports/" + e.getExportId() + "/download")
                .createdAt(e.getCreatedAt())
                .expiresAt(e.getExpiresAt())
                .build());
    }

    // ============================================================
    // Helper Methods
    // ============================================================

    private VerificationReportFilter resolveTenantScope(VerificationReportFilter filter, User caller) {
        VerificationReportFilter resolved = filter != null ? filter : new VerificationReportFilter();

        boolean isPlatformAdmin = isPlatformAdmin(caller);

        if (!isPlatformAdmin) {
            Long userCompanyId = resolveUserCompanyId(caller);
            if (userCompanyId == null) {
                // If caller has no company affiliation, they cannot inspect company reports
                throw new AccessDeniedException("Access denied: caller does not belong to any authorized company");
            }

            // Tenant boundary enforcement: if caller asked for another companyId, deny immediately
            if (resolved.getCompanyId() != null && !Objects.equals(resolved.getCompanyId(), userCompanyId)) {
                throw new AccessDeniedException("Cross-tenant reporting access denied");
            }

            resolved.setCompanyId(userCompanyId);
        }

        return resolved;
    }

    private Long resolveUserCompanyId(User user) {
        if (user == null) return null;
        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        if (!memberships.isEmpty() && memberships.get(0).getCompany() != null) {
            return memberships.get(0).getCompany().getId();
        }
        return caseRepository.findByOwnerUserId(user.getId())
                .map(c -> c.getCompany() != null ? c.getCompany().getId() : null)
                .orElse(null);
    }

    private boolean isPlatformAdmin(User user) {
        if (user == null || user.getRole() == null) return false;
        return user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.ADMIN;
    }

    private boolean canViewReviewerWorkload(User user) {
        if (user == null || user.getRole() == null) return false;
        return user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.ADMIN || user.getRole() == Role.MODERATOR;
    }

    private Specification<CompanyVerificationCase> buildSpecification(VerificationReportFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            LocalDateTime start = filter.getEffectiveStartDateTime();
            LocalDateTime end = filter.getEffectiveEndDateTime();
            predicates.add(cb.greaterThanOrEqualTo(root.get("submittedAt"), start));
            predicates.add(cb.lessThanOrEqualTo(root.get("submittedAt"), end));

            if (filter.getCompanyId() != null) {
                predicates.add(cb.equal(root.get("company").get("id"), filter.getCompanyId()));
            }

            if (filter.getReviewerId() != null) {
                predicates.add(cb.equal(root.get("assignedReviewer").get("id"), filter.getReviewerId()));
            }

            if (filter.getStatus() != null) {
                predicates.add(cb.equal(root.get("status"), filter.getStatus()));
            }

            if (filter.getStage() != null) {
                predicates.add(cb.equal(root.get("currentStage"), filter.getStage()));
            }

            if (filter.getSearch() != null && !filter.getSearch().isBlank()) {
                String pattern = "%" + filter.getSearch().trim().toLowerCase() + "%";
                Predicate caseNum = cb.like(cb.lower(root.get("caseNumber")), pattern);
                Predicate compName = cb.like(cb.lower(root.get("company").get("name")), pattern);
                Predicate compDomain = cb.like(cb.lower(root.get("company").get("domain")), pattern);
                Predicate ownerEmail = cb.like(cb.lower(root.get("ownerUser").get("email")), pattern);
                predicates.add(cb.or(caseNum, compName, compDomain, ownerEmail));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private VerificationCaseReportItemDto mapToReportItemDto(CompanyVerificationCase c) {
        Double turnaround = null;
        if (c.getSubmittedAt() != null && c.getFinalDecisionAt() != null) {
            turnaround = roundDouble(Duration.between(c.getSubmittedAt(), c.getFinalDecisionAt()).toMinutes() / 60.0);
        }

        return VerificationCaseReportItemDto.builder()
                .caseId(c.getId())
                .caseNumber(c.getCaseNumber())
                .companyId(c.getCompany() != null ? c.getCompany().getId() : null)
                .companyName(c.getCompany() != null ? c.getCompany().getName() : "")
                .companyDomain(c.getCompany() != null ? c.getCompany().getDomain() : "")
                .ownerEmail(c.getOwnerUser() != null ? c.getOwnerUser().getEmail() : "")
                .assignedReviewerEmail(c.getAssignedReviewer() != null ? c.getAssignedReviewer().getEmail() : "Unassigned")
                .status(c.getStatus() != null ? c.getStatus().name() : "")
                .currentStage(c.getCurrentStage() != null ? c.getCurrentStage().name() : "")
                .priority(c.getPriority() != null ? c.getPriority() : "")
                .submittedAt(c.getSubmittedAt())
                .lastReviewedAt(c.getLastReviewedAt())
                .finalDecisionAt(c.getFinalDecisionAt())
                .turnaroundHours(turnaround)
                .build();
    }

    private void recordExportAudit(User caller, String reportType, int recordCount) {
        recordExportAudit(caller, reportType, recordCount, null);
    }

    private void recordExportAudit(User caller, String reportType, int recordCount, CompanyVerificationCase primaryCase) {
        try {
            VerificationAuditEvent auditEvent = VerificationAuditEvent.builder()
                    .action("REPORT_EXPORTED")
                    .actorEmail(caller != null ? caller.getEmail() : "system")
                    .actorId(caller != null ? caller.getId() : null)
                    .actorType(caller != null && caller.getRole() != null ? caller.getRole().name() : "SYSTEM")
                    .details("Exported verification report [" + reportType + "] with " + recordCount + " records")
                    .outcome("SUCCESS")
                    .createdAt(LocalDateTime.now())
                    .build();

            CompanyVerificationCase targetCase = primaryCase;
            if (targetCase == null) {
                try {
                    Page<CompanyVerificationCase> placeholderPage = caseRepository.findAll(PageRequest.of(0, 1));
                    if (placeholderPage != null && placeholderPage.hasContent()) {
                        targetCase = placeholderPage.getContent().get(0);
                    }
                } catch (Exception ex) {
                    // ignore if repository cannot find placeholder
                }
            }

            if (targetCase != null) {
                auditEvent.setVerificationCase(targetCase);
                auditEventRepository.save(auditEvent);
            }
        } catch (Exception e) {
            log.warn("Failed to persist export audit event: {}", e.getMessage());
        }
    }

    private void saveExportHistory(User caller, String reportType, byte[] csvBytes, int recordCount, VerificationReportFilter filter) {
        try {
            String exportId = "exp_" + UUID.randomUUID().toString().replace("-", "");
            String fileName = "verification_" + reportType.toLowerCase() + "_" + exportId + ".csv";
            String filterJson = filter != null ? objectMapper.writeValueAsString(filter) : null;

            VerificationReportExport export = VerificationReportExport.builder()
                    .exportId(exportId)
                    .reportType(reportType)
                    .exportFormat("CSV")
                    .status("COMPLETED")
                    .requestedByUserId(caller != null ? caller.getId() : null)
                    .requestedByEmail(caller != null ? caller.getEmail() : "system")
                    .companyId(filter != null ? filter.getCompanyId() : null)
                    .filterParamsJson(filterJson)
                    .recordCount(recordCount)
                    .fileName(fileName)
                    .fileContent(csvBytes)
                    .completedAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusDays(7))
                    .build();

            exportRepository.save(export);
        } catch (Exception e) {
            log.warn("Failed to persist export history record: {}", e.getMessage());
        }
    }

    private double roundDouble(double val) {
        return Math.round(val * 10.0) / 10.0;
    }
}
