package com.hyrrapp.modules.jobs.bulk.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.jobs.bulk.dto.*;
import com.hyrrapp.modules.jobs.bulk.entity.BulkJobBatch;
import com.hyrrapp.modules.jobs.bulk.entity.BulkJobRowResult;
import com.hyrrapp.modules.jobs.bulk.enums.*;
import com.hyrrapp.modules.jobs.bulk.repository.BulkJobBatchRepository;
import com.hyrrapp.modules.jobs.bulk.repository.BulkJobRowResultRepository;
import com.hyrrapp.modules.jobs.bulk.service.BulkJobService;
import com.hyrrapp.modules.jobs.bulk.service.JobDuplicateDetectionService;
import com.hyrrapp.modules.jobs.dto.JobCreateRequest;
import com.hyrrapp.modules.jobs.dto.JobPostingEntitlementDto;
import com.hyrrapp.modules.jobs.dto.JobResponse;
import com.hyrrapp.modules.jobs.service.JobEntitlementService;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class BulkJobServiceImpl implements BulkJobService {

    private final BulkJobBatchRepository batchRepository;
    private final BulkJobRowResultRepository rowResultRepository;
    private final JobManagementService jobManagementService;
    private final JobPostingRepository jobPostingRepository;
    private final JobDuplicateDetectionService duplicateDetectionService;
    private final Optional<JobEntitlementService> jobEntitlementService;
    private final Optional<SuperAdminAuditLogService> auditLogService;
    private final Optional<NotificationService> notificationService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final long MAX_FILE_SIZE_BYTES = 10 * 1024 * 1024; // 10 MB
    private static final int MAX_ROW_LIMIT = 1000;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@(.+)$");

    private static final Set<String> VALID_WORK_MODES = Set.of("On-site", "Remote", "Hybrid");
    private static final Set<String> VALID_EMPLOYMENT_TYPES = Set.of("Full-time", "Part-time", "Contract", "Internship", "Freelance");
    private static final Set<String> VALID_EXPERIENCE_LEVELS = Set.of("Entry-level", "Mid-level", "Senior", "Lead", "Executive");
    private static final Set<String> VALID_PAY_PERIODS = Set.of("ANNUAL", "MONTHLY", "HOURLY");

    @Override
    public byte[] generateTemplateCsv() {
        String csv = "Title,Department,Location,WorkMode,EmploymentType,ExperienceLevel,OpeningsCount,SalaryMin,SalaryMax,Currency,PayPeriod,Description,Requirements,Responsibilities,Skills,ContactEmail\n" +
                "\"Staff Distributed Systems Engineer\",\"Core Engineering\",\"Bangalore, India\",\"Hybrid\",\"Full-time\",\"Senior\",2,2500000,4000000,\"INR\",\"ANNUAL\",\"Design, build and optimize highly available distributed recruitment backend systems.\",\"Minimum 7+ years of Java/Spring Boot experience, Kafka, PostgreSQL\",\"Architect fault-tolerant microservices, mentor junior engineers\",\"Java, Spring Boot, PostgreSQL, Kafka, Redis, Docker\",\"recruiting@acme.com\"\n" +
                "\"Senior Frontend Engineer\",\"UI Platform\",\"Remote\",\"Remote\",\"Full-time\",\"Senior\",1,1800000,2800000,\"INR\",\"ANNUAL\",\"Build high performance Vanilla JS and HTML5 web applications for recruitment workflows.\",\"5+ years modern web development, DOM APIs, CSS Grid/Flexbox\",\"Design modular web components, optimize Core Web Vitals\",\"JavaScript, HTML5, CSS3, Web Components, REST APIs\",\"careers@acme.com\"\n" +
                "\"Product Designer\",\"Design & UX\",\"Remote\",\"Remote\",\"Full-time\",\"Mid-level\",1,1200000,1800000,\"INR\",\"ANNUAL\",\"Create intuitive, accessible recruitment journeys for candidates and recruiters.\",\"3+ years Figma experience, design systems, usability research\",\"Deliver interactive wireframes, conduct usability testing\",\"Figma, Design Systems, UX Research, Prototyping\",\"design-jobs@acme.com\"\n";
        return csv.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public List<BulkJobTemplateField> getTemplateFields() {
        return List.of(
                new BulkJobTemplateField("Title", true, "String", "2 - 255 characters", "The official job title for the requisition", "Staff Distributed Systems Engineer"),
                new BulkJobTemplateField("Department", false, "String", "Max 100 characters", "Organizational business unit or team", "Core Engineering"),
                new BulkJobTemplateField("Location", true, "String", "2 - 255 characters", "Primary work city and country or location", "Bangalore, India"),
                new BulkJobTemplateField("WorkMode", false, "String", "On-site, Remote, Hybrid", "Workplace arrangement classification", "Hybrid"),
                new BulkJobTemplateField("EmploymentType", false, "String", "Full-time, Part-time, Contract, Internship, Freelance", "Nature of employment contract", "Full-time"),
                new BulkJobTemplateField("ExperienceLevel", false, "String", "Entry-level, Mid-level, Senior, Lead, Executive", "Target seniority level for the role", "Senior"),
                new BulkJobTemplateField("OpeningsCount", false, "Integer", ">= 1", "Total number of open candidate slots", "2"),
                new BulkJobTemplateField("SalaryMin", false, "Numeric", ">= 0", "Minimum baseline compensation", "2500000"),
                new BulkJobTemplateField("SalaryMax", false, "Numeric", ">= SalaryMin", "Maximum baseline compensation", "4000000"),
                new BulkJobTemplateField("Currency", false, "String", "3-letter currency code (e.g. INR, USD, EUR)", "Compensation currency", "INR"),
                new BulkJobTemplateField("PayPeriod", false, "String", "ANNUAL, MONTHLY, HOURLY", "Frequency of compensation payment", "ANNUAL"),
                new BulkJobTemplateField("Description", false, "String", "Max 4000 characters", "Detailed role description and mission overview", "Design and build fault-tolerant backend systems..."),
                new BulkJobTemplateField("Requirements", false, "String", "Max 2000 characters", "Must-have candidate experience and qualifications", "Minimum 7+ years of Java experience..."),
                new BulkJobTemplateField("Responsibilities", false, "String", "Max 3000 characters", "Key day-to-day deliverables and ownership areas", "Architect scalable services, mentor engineers..."),
                new BulkJobTemplateField("Skills", false, "String", "Comma-separated skills", "Key competencies and technology tags", "Java, Spring Boot, PostgreSQL, Kafka"),
                new BulkJobTemplateField("ContactEmail", false, "String", "Valid email address", "Primary recruiter or HR inbox for inquiries", "recruiting@acme.com")
        );
    }

    @Override
    @Transactional(readOnly = true)
    public BulkJobValidationPreviewDto validateImport(
            MultipartFile file,
            Long companyId,
            Long userId,
            String actorUsername
    ) {
        validateFileConstraints(file);
        List<String[]> rawRows = parseCsv(file);
        if (rawRows.isEmpty()) {
            throw new BadRequestException("Uploaded CSV file has no data rows");
        }

        String[] headers = rawRows.get(0);
        Map<String, Integer> colMap = buildColumnMapping(headers);
        validateRequiredHeaders(colMap);

        List<BulkJobRowPreviewDto> sampleRows = new ArrayList<>();
        List<String> summaryErrors = new ArrayList<>();
        Map<String, Integer> seenFingerprints = new HashMap<>();

        int totalRows = rawRows.size() - 1;
        if (totalRows > MAX_ROW_LIMIT) {
            throw new BadRequestException("Import file exceeds maximum allowed limit of " + MAX_ROW_LIMIT + " rows");
        }

        int validCount = 0;
        int invalidCount = 0;
        int duplicateCount = 0;

        for (int i = 1; i < rawRows.size(); i++) {
            String[] row = rawRows.get(i);
            int rowNumber = i; // 1-based data row (row 1 is header)
            BulkJobRowPreviewDto preview = evaluateRow(rowNumber, row, colMap, companyId, userId, seenFingerprints);

            if (preview.getStatus() == BulkRowStatus.INVALID) {
                invalidCount++;
                if (summaryErrors.size() < 10) {
                    summaryErrors.add("Row " + rowNumber + ": " + String.join("; ", preview.getErrors()));
                }
            } else if (preview.getStatus() == BulkRowStatus.DUPLICATE_WARNING) {
                duplicateCount++;
                validCount++;
            } else {
                validCount++;
            }

            if (sampleRows.size() < 25) { // Preview first 25 rows
                sampleRows.add(preview);
            }
        }

        // Check Subscription Quotas & Remaining Entitlements
        Integer availableCredits = null;
        Integer maxActiveSlots = null;
        Integer currentActive = null;
        boolean quotaExceeded = false;
        String quotaMessage = "Entitlement verification passed";

        if (jobEntitlementService.isPresent()) {
            try {
                JobPostingEntitlementDto entitlement = jobEntitlementService.get()
                        .resolvePostingEntitlements(userId, companyId, actorUsername);
                if (entitlement != null) {
                    availableCredits = entitlement.getRemainingPosts() != null
                            ? entitlement.getRemainingPosts()
                            : (entitlement.getTotalPostsAllocated() != null ? Math.max(0, entitlement.getTotalPostsAllocated() - (entitlement.getPostsConsumed() != null ? entitlement.getPostsConsumed() : 0)) : 9999);
                    maxActiveSlots = entitlement.getMaxActiveJobs();
                    currentActive = entitlement.getActiveJobsCount();

                    if (availableCredits != null && validCount > availableCredits) {
                        quotaExceeded = true;
                        quotaMessage = String.format("Batch contains %d valid jobs which exceeds your remaining monthly posting credits (%d available). You may still import as DRAFTS without quota deduction.",
                                validCount, availableCredits);
                    }
                }
            } catch (Exception e) {
                log.warn("Advisory quota preflight resolution skipped: {}", e.getMessage());
            }
        }

        return BulkJobValidationPreviewDto.builder()
                .batchReference("PREVIEW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .totalRows(totalRows)
                .validRows(validCount)
                .invalidRows(invalidCount)
                .duplicateCandidates(duplicateCount)
                .estimatedQuotaImpact(validCount)
                .availableCredits(availableCredits)
                .maxActiveSlots(maxActiveSlots)
                .currentActiveJobs(currentActive)
                .quotaExceeded(quotaExceeded)
                .quotaMessage(quotaMessage)
                .sampleRows(sampleRows)
                .validationErrorsSummary(summaryErrors)
                .build();
    }

    @Override
    @Transactional
    public BulkJobImportResultDto processImport(
            MultipartFile file,
            BulkJobImportRequest request,
            Long companyId,
            Long userId,
            String actorUsername,
            String actorEmail
    ) {
        validateFileConstraints(file);
        if (request == null) {
            request = new BulkJobImportRequest();
        }

        List<String[]> rawRows = parseCsv(file);
        if (rawRows.isEmpty() || rawRows.size() <= 1) {
            throw new BadRequestException("Uploaded CSV file contains no job records to process");
        }

        String[] headers = rawRows.get(0);
        Map<String, Integer> colMap = buildColumnMapping(headers);
        validateRequiredHeaders(colMap);

        int totalRows = rawRows.size() - 1;
        if (totalRows > MAX_ROW_LIMIT) {
            throw new BadRequestException("Import file exceeds maximum allowed limit of " + MAX_ROW_LIMIT + " rows");
        }

        String batchRef = (request.getClientBatchId() != null && !request.getClientBatchId().isBlank())
                ? request.getClientBatchId()
                : ("BJB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());

        BulkJobBatch batch = BulkJobBatch.builder()
                .batchReference(batchRef)
                .operationType(BulkJobOperationType.IMPORT)
                .status(BulkJobBatchStatus.PROCESSING)
                .importMode(request.getImportMode() != null ? request.getImportMode() : BulkJobImportMode.CREATE_DRAFT)
                .companyId(companyId)
                .userId(userId)
                .actorEmail(actorEmail)
                .originalFileName(file.getOriginalFilename())
                .fileSizeBytes(file.getSize())
                .totalRows(totalRows)
                .build();

        batch = batchRepository.save(batch);

        List<BulkJobRowResultDto> rowResults = new ArrayList<>();
        Map<String, Integer> seenFingerprints = new HashMap<>();

        int validCount = 0;
        int invalidCount = 0;
        int duplicateCount = 0;
        int successCount = 0;
        int failedCount = 0;
        int skippedCount = 0;

        for (int i = 1; i < rawRows.size(); i++) {
            String[] row = rawRows.get(i);
            int rowNumber = i;
            BulkJobRowPreviewDto eval = evaluateRow(rowNumber, row, colMap, companyId, userId, seenFingerprints);

            BulkRowStatus finalStatus;
            Long createdJobId = null;
            List<String> errors = new ArrayList<>(eval.getErrors());
            List<String> warnings = new ArrayList<>(eval.getWarnings());

            if (eval.getStatus() == BulkRowStatus.INVALID) {
                invalidCount++;
                failedCount++;
                finalStatus = BulkRowStatus.INVALID;
            } else if (eval.getDuplicateMatchLevel() == DuplicateMatchLevel.EXACT_BATCH_DUPLICATE
                    || eval.getDuplicateMatchLevel() == DuplicateMatchLevel.EXISTING_JOB_DUPLICATE) {
                duplicateCount++;
                if (request.isSkipDuplicates()) {
                    skippedCount++;
                    finalStatus = BulkRowStatus.SKIPPED;
                    warnings.add("Row skipped due to duplicate detection policy");
                } else {
                    validCount++;
                    // Proceed to create job despite duplicate match
                    JobCreateResult createResult = createJobFromRow(eval, request.getImportMode(), companyId, userId, actorUsername, batchRef, rowNumber);
                    if (createResult.success()) {
                        successCount++;
                        createdJobId = createResult.jobId();
                        finalStatus = (request.getImportMode() == BulkJobImportMode.PUBLISH) ? BulkRowStatus.PUBLISHED : BulkRowStatus.CREATED_DRAFT;
                    } else {
                        failedCount++;
                        finalStatus = BulkRowStatus.FAILED;
                        errors.add(createResult.errorMessage());
                    }
                }
            } else {
                validCount++;
                // Create job
                JobCreateResult createResult = createJobFromRow(eval, request.getImportMode(), companyId, userId, actorUsername, batchRef, rowNumber);
                if (createResult.success()) {
                    successCount++;
                    createdJobId = createResult.jobId();
                    finalStatus = (request.getImportMode() == BulkJobImportMode.PUBLISH) ? BulkRowStatus.PUBLISHED : BulkRowStatus.CREATED_DRAFT;
                } else {
                    failedCount++;
                    finalStatus = BulkRowStatus.FAILED;
                    errors.add(createResult.errorMessage());
                }
            }

            BulkJobRowResult rowEntity = BulkJobRowResult.builder()
                    .batchId(batch.getId())
                    .rowNumber(rowNumber)
                    .jobTitle(eval.getTitle())
                    .status(finalStatus)
                    .duplicateMatchLevel(eval.getDuplicateMatchLevel())
                    .duplicateReason(eval.getDuplicateReason())
                    .createdJobId(createdJobId)
                    .validationErrorsJson(toJson(errors))
                    .warningsJson(toJson(warnings))
                    .rawDataJson(toJson(row))
                    .build();

            rowResultRepository.save(rowEntity);

            rowResults.add(BulkJobRowResultDto.builder()
                    .rowNumber(rowNumber)
                    .jobTitle(eval.getTitle())
                    .status(finalStatus)
                    .duplicateMatchLevel(eval.getDuplicateMatchLevel())
                    .duplicateReason(eval.getDuplicateReason())
                    .createdJobId(createdJobId)
                    .validationErrors(errors)
                    .warnings(warnings)
                    .build());
        }

        // Finalize batch stats
        batch.setValidRows(validCount);
        batch.setInvalidRows(invalidCount);
        batch.setDuplicateRows(duplicateCount);
        batch.setSuccessRows(successCount);
        batch.setFailedRows(failedCount);
        batch.setSkippedRows(skippedCount);
        batch.setProcessedRows(totalRows);
        batch.setCompletedAt(Instant.now());

        if (failedCount == 0) {
            batch.setStatus(BulkJobBatchStatus.COMPLETED);
        } else if (successCount > 0) {
            batch.setStatus(BulkJobBatchStatus.COMPLETED_WITH_ERRORS);
        } else {
            batch.setStatus(BulkJobBatchStatus.FAILED);
        }

        String summaryText = String.format("Processed %d rows: %d succeeded, %d failed, %d duplicates, %d skipped",
                totalRows, successCount, failedCount, duplicateCount, skippedCount);
        batch.setSummaryJson(summaryText);
        batchRepository.save(batch);

        // Audit Logging
        recordAudit(userId, actorEmail, companyId, "BULK_JOB_IMPORT",
                String.format("Batch %s completed: %s", batchRef, summaryText),
                failedCount > 0 ? AuditSeverity.MEDIUM : AuditSeverity.INFO);

        return BulkJobImportResultDto.builder()
                .batchReference(batchRef)
                .status(batch.getStatus())
                .importMode(batch.getImportMode())
                .totalRows(totalRows)
                .validRows(validCount)
                .invalidRows(invalidCount)
                .duplicateRows(duplicateCount)
                .createdJobsCount(successCount)
                .failedRows(failedCount)
                .skippedRows(skippedCount)
                .summary(summaryText)
                .createdAt(batch.getCreatedAt())
                .completedAt(batch.getCompletedAt())
                .rowResults(rowResults)
                .build();
    }

    private record JobCreateResult(boolean success, Long jobId, String errorMessage) {}

    private JobCreateResult createJobFromRow(
            BulkJobRowPreviewDto eval,
            BulkJobImportMode importMode,
            Long companyId,
            Long userId,
            String actorUsername,
            String batchRef,
            int rowNumber
    ) {
        try {
            BigDecimal minSalary = parseSalary(eval.getSalaryRange(), true);
            BigDecimal maxSalary = parseSalary(eval.getSalaryRange(), false);

            JobCreateRequest createReq = JobCreateRequest.builder()
                    .title(eval.getTitle())
                    .department(eval.getDepartment() != null && !eval.getDepartment().isBlank() ? eval.getDepartment() : "General")
                    .location(eval.getLocation())
                    .workMode(eval.getWorkMode() != null && !eval.getWorkMode().isBlank() ? eval.getWorkMode() : "On-site")
                    .employmentType(eval.getEmploymentType() != null && !eval.getEmploymentType().isBlank() ? eval.getEmploymentType() : "Full-time")
                    .experienceLevel(eval.getExperienceLevel() != null && !eval.getExperienceLevel().isBlank() ? eval.getExperienceLevel() : "Mid-level")
                    .openingsCount(eval.getOpeningsCount() != null ? eval.getOpeningsCount() : 1)
                    .salaryMin(minSalary)
                    .salaryMax(maxSalary)
                    .currency("INR")
                    .payPeriod("ANNUAL")
                    .description(eval.getDescription() != null && !eval.getDescription().isBlank() ? eval.getDescription() : "Requisition imported via bulk import")
                    .skills(eval.getSkills())
                    .companyId(companyId)
                    .userId(userId)
                    .status(importMode == BulkJobImportMode.PUBLISH ? "ACTIVE" : "DRAFT")
                    .clientRequestId(batchRef + "-r" + rowNumber)
                    .build();

            JobResponse response = jobManagementService.createJob(createReq, actorUsername, userId);
            return new JobCreateResult(true, response != null ? response.getId() : null, null);
        } catch (Exception ex) {
            log.warn("Failed to create job from batch row #{}: {}", rowNumber, ex.getMessage());
            return new JobCreateResult(false, null, ex.getMessage());
        }
    }

    private BigDecimal parseSalary(String salaryRange, boolean isMin) {
        if (salaryRange == null || salaryRange.isBlank()) return null;
        try {
            String[] parts = salaryRange.split("-");
            if (parts.length >= 2) {
                String target = isMin ? parts[0].trim() : parts[1].trim();
                return new BigDecimal(target.replaceAll("[^0-9.]", ""));
            } else if (parts.length == 1) {
                return new BigDecimal(parts[0].trim().replaceAll("[^0-9.]", ""));
            }
        } catch (Exception ignored) {}
        return null;
    }

    @Override
    @Transactional(readOnly = true)
    public BulkJobImportResultDto getBatchStatus(
            String batchReference,
            Long companyId,
            Long userId,
            String actorUsername
    ) {
        BulkJobBatch batch = batchRepository.findByBatchReference(batchReference)
                .orElseThrow(() -> new ResourceNotFoundException("Bulk job batch not found with reference: " + batchReference));

        enforceBatchAccess(batch, companyId, userId);

        List<BulkJobRowResult> rows = rowResultRepository.findByBatchIdOrderByRowNumberAsc(batch.getId());
        List<BulkJobRowResultDto> rowDtos = rows.stream().map(r -> BulkJobRowResultDto.builder()
                .rowNumber(r.getRowNumber())
                .jobTitle(r.getJobTitle())
                .status(r.getStatus())
                .duplicateMatchLevel(r.getDuplicateMatchLevel())
                .duplicateReason(r.getDuplicateReason())
                .createdJobId(r.getCreatedJobId())
                .validationErrors(fromJson(r.getValidationErrorsJson()))
                .warnings(fromJson(r.getWarningsJson()))
                .build()
        ).toList();

        return BulkJobImportResultDto.builder()
                .batchReference(batch.getBatchReference())
                .status(batch.getStatus())
                .importMode(batch.getImportMode())
                .totalRows(batch.getTotalRows())
                .validRows(batch.getValidRows())
                .invalidRows(batch.getInvalidRows())
                .duplicateRows(batch.getDuplicateRows())
                .createdJobsCount(batch.getSuccessRows())
                .failedRows(batch.getFailedRows())
                .skippedRows(batch.getSkippedRows())
                .summary(batch.getSummaryJson())
                .errorMessage(batch.getErrorMessage())
                .createdAt(batch.getCreatedAt())
                .completedAt(batch.getCompletedAt())
                .rowResults(rowDtos)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportRowErrorsCsv(
            String batchReference,
            Long companyId,
            Long userId,
            String actorUsername
    ) {
        BulkJobBatch batch = batchRepository.findByBatchReference(batchReference)
                .orElseThrow(() -> new ResourceNotFoundException("Bulk job batch not found with reference: " + batchReference));

        enforceBatchAccess(batch, companyId, userId);

        List<BulkJobRowResult> rows = rowResultRepository.findByBatchIdOrderByRowNumberAsc(batch.getId());

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PrintWriter writer = new PrintWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
            writer.println("RowNumber,JobTitle,Status,DuplicateMatchLevel,DuplicateReason,Errors,Warnings");

            for (BulkJobRowResult r : rows) {
                if (r.getStatus() == BulkRowStatus.INVALID || r.getStatus() == BulkRowStatus.FAILED || r.getStatus() == BulkRowStatus.DUPLICATE_WARNING || r.getStatus() == BulkRowStatus.SKIPPED) {
                    writer.printf("%d,\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\"\n",
                            r.getRowNumber(),
                            sanitizeForCsv(r.getJobTitle()),
                            r.getStatus().name(),
                            r.getDuplicateMatchLevel().name(),
                            sanitizeForCsv(r.getDuplicateReason()),
                            sanitizeForCsv(String.join("; ", fromJson(r.getValidationErrorsJson()))),
                            sanitizeForCsv(String.join("; ", fromJson(r.getWarningsJson())))
                    );
                }
            }
        }

        return out.toByteArray();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportJobsCsv(
            BulkJobExportRequest request,
            Long companyId,
            Long userId,
            String actorUsername,
            String actorEmail
    ) {
        if (request == null) {
            request = new BulkJobExportRequest();
        }

        List<JobPosting> jobs = Collections.emptyList();
        if (companyId != null) {
            jobs = jobPostingRepository.findByCompanyId(companyId);
        } else if (userId != null) {
            jobs = jobPostingRepository.findByUserId(userId, org.springframework.data.domain.Pageable.unpaged()).getContent();
        }

        // Apply In-Memory Filters safely
        final String statusFilter = (request.getStatus() != null && !request.getStatus().isBlank() && !"ALL".equalsIgnoreCase(request.getStatus()))
                ? request.getStatus().trim().toUpperCase(Locale.ROOT) : null;
        final String deptFilter = (request.getDepartment() != null && !request.getDepartment().isBlank() && !"ALL".equalsIgnoreCase(request.getDepartment()))
                ? request.getDepartment().trim().toLowerCase(Locale.ROOT) : null;
        final String locFilter = (request.getLocation() != null && !request.getLocation().isBlank() && !"ALL".equalsIgnoreCase(request.getLocation()))
                ? request.getLocation().trim().toLowerCase(Locale.ROOT) : null;
        final String searchFilter = (request.getSearchTerm() != null && !request.getSearchTerm().isBlank())
                ? request.getSearchTerm().trim().toLowerCase(Locale.ROOT) : null;

        List<JobPosting> filtered = jobs.stream().filter(j -> {
            if (statusFilter != null && (j.getStatus() == null || !j.getStatus().toUpperCase(Locale.ROOT).equals(statusFilter))) {
                return false;
            }
            if (deptFilter != null && (j.getDepartment() == null || !j.getDepartment().toLowerCase(Locale.ROOT).contains(deptFilter))) {
                return false;
            }
            if (locFilter != null && (j.getLocation() == null || !j.getLocation().toLowerCase(Locale.ROOT).contains(locFilter))) {
                return false;
            }
            if (searchFilter != null) {
                String fullText = (j.getTitle() + " " + j.getDescription() + " " + j.getSkills()).toLowerCase(Locale.ROOT);
                if (!fullText.contains(searchFilter)) {
                    return false;
                }
            }
            return true;
        }).toList();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PrintWriter writer = new PrintWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
            writer.println("Job ID,Title,Company,Department,Location,Work Mode,Employment Type,Experience Level,Openings,Min Salary,Max Salary,Currency,Pay Period,Status,Applications Count,Views Count,Created At,Expires At");

            for (JobPosting j : filtered) {
                writer.printf("%d,\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",%d,%s,%s,\"%s\",\"%s\",\"%s\",%d,%d,\"%s\",\"%s\"\n",
                        j.getId(),
                        sanitizeForCsv(j.getTitle()),
                        sanitizeForCsv(j.getCompany() != null ? j.getCompany() : ""),
                        sanitizeForCsv(j.getDepartment() != null ? j.getDepartment() : "General"),
                        sanitizeForCsv(j.getLocation()),
                        sanitizeForCsv(j.getWorkMode() != null ? j.getWorkMode() : "On-site"),
                        sanitizeForCsv(j.getEmploymentType() != null ? j.getEmploymentType() : "Full-time"),
                        sanitizeForCsv(j.getExperienceLevel() != null ? j.getExperienceLevel() : "Mid-level"),
                        j.getOpeningsCount() != null ? j.getOpeningsCount() : 1,
                        j.getSalaryMin() != null ? j.getSalaryMin().toString() : "",
                        j.getSalaryMax() != null ? j.getSalaryMax().toString() : "",
                        sanitizeForCsv(j.getCurrency() != null ? j.getCurrency() : "INR"),
                        sanitizeForCsv(j.getPayPeriod() != null ? j.getPayPeriod() : "ANNUAL"),
                        sanitizeForCsv(j.getStatus() != null ? j.getStatus() : "ACTIVE"),
                        j.getApplicationsCount() != null ? j.getApplicationsCount() : 0,
                        j.getViewsCount() != null ? j.getViewsCount() : 0,
                        j.getCreatedAt() != null ? j.getCreatedAt().toString() : "",
                        j.getExpiresAt() != null ? j.getExpiresAt().toString() : ""
                );
            }
        }

        recordAudit(userId, actorEmail, companyId, "BULK_JOB_EXPORT",
                String.format("Exported %d jobs matching criteria", filtered.size()),
                AuditSeverity.INFO);

        return out.toByteArray();
    }

    private void enforceBatchAccess(BulkJobBatch batch, Long companyId, Long userId) {
        if (companyId != null && batch.getCompanyId() != null && !companyId.equals(batch.getCompanyId())) {
            throw new BadRequestException("Unauthorized access to company bulk batch");
        }
        if (companyId == null && userId != null && batch.getUserId() != null && !userId.equals(batch.getUserId())) {
            throw new BadRequestException("Unauthorized access to user bulk batch");
        }
    }

    public String sanitizeForCsv(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        char firstChar = value.charAt(0);
        String result = value;
        if (firstChar == '=' || firstChar == '+' || firstChar == '-' || firstChar == '@' || firstChar == '\t' || firstChar == '\r') {
            result = "'" + value;
        } else {
            String trimmed = value.trim();
            if (!trimmed.isEmpty()) {
                char trimmedFirst = trimmed.charAt(0);
                if (trimmedFirst == '=' || trimmedFirst == '+' || trimmedFirst == '-' || trimmedFirst == '@') {
                    result = "'" + value;
                }
            }
        }
        return result.replace("\"", "\"\"");
    }

    private void validateFileConstraints(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Upload file is mandatory and cannot be empty");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BadRequestException("File size exceeds 10 MB limit");
        }
        String originalFilename = file.getOriginalFilename();
        if (originalFilename != null) {
            String lower = originalFilename.toLowerCase(Locale.ROOT);
            if (!lower.endsWith(".csv") && !lower.endsWith(".txt")) {
                throw new BadRequestException("Only CSV files are supported (.csv extension)");
            }
            if (lower.contains("../") || lower.contains("..\\")) {
                throw new BadRequestException("Invalid or malformed filename path");
            }
        }
    }

    private Map<String, Integer> buildColumnMapping(String[] headers) {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < headers.length; i++) {
            String clean = headers[i].trim().replaceAll("^\"|\"$", "").toLowerCase(Locale.ROOT).replaceAll("[_ -]", "");
            map.put(clean, i);
        }
        return map;
    }

    private void validateRequiredHeaders(Map<String, Integer> colMap) {
        if (!colMap.containsKey("title")) {
            throw new BadRequestException("Missing mandatory CSV column: 'Title'");
        }
        if (!colMap.containsKey("location")) {
            throw new BadRequestException("Missing mandatory CSV column: 'Location'");
        }
    }

    private BulkJobRowPreviewDto evaluateRow(
            int rowNumber,
            String[] row,
            Map<String, Integer> colMap,
            Long companyId,
            Long userId,
            Map<String, Integer> seenFingerprints
    ) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        String title = getCol(row, colMap, "title");
        String location = getCol(row, colMap, "location");
        String department = getCol(row, colMap, "department");
        String workMode = getCol(row, colMap, "workmode");
        String employmentType = getCol(row, colMap, "employmenttype");
        String experienceLevel = getCol(row, colMap, "experiencelevel");
        String openingsStr = getCol(row, colMap, "openingscount");
        String salaryMinStr = getCol(row, colMap, "salarymin");
        String salaryMaxStr = getCol(row, colMap, "salarymax");
        String currency = getCol(row, colMap, "currency");
        String payPeriod = getCol(row, colMap, "payperiod");
        String description = getCol(row, colMap, "description");
        String requirements = getCol(row, colMap, "requirements");
        String responsibilities = getCol(row, colMap, "responsibilities");
        String skills = getCol(row, colMap, "skills");
        String contactEmail = getCol(row, colMap, "contactemail");

        // Validate Title
        if (title == null || title.isBlank()) {
            errors.add("Title is mandatory");
        } else if (title.length() < 2 || title.length() > 255) {
            errors.add("Title must be between 2 and 255 characters");
        }

        // Validate Location
        if (location == null || location.isBlank()) {
            errors.add("Location is mandatory");
        } else if (location.length() > 255) {
            errors.add("Location must not exceed 255 characters");
        }

        // Validate WorkMode
        if (workMode != null && !workMode.isBlank()) {
            String trimmed = workMode.trim();
            if (VALID_WORK_MODES.stream().noneMatch(w -> w.equalsIgnoreCase(trimmed))) {
                warnings.add("WorkMode '" + workMode + "' is non-standard; defaulting to 'On-site'");
                workMode = "On-site";
            }
        } else {
            workMode = "On-site";
        }

        // Validate EmploymentType
        if (employmentType != null && !employmentType.isBlank()) {
            String trimmed = employmentType.trim();
            if (VALID_EMPLOYMENT_TYPES.stream().noneMatch(e -> e.equalsIgnoreCase(trimmed))) {
                warnings.add("EmploymentType '" + employmentType + "' is non-standard; defaulting to 'Full-time'");
                employmentType = "Full-time";
            }
        } else {
            employmentType = "Full-time";
        }

        // Validate ExperienceLevel
        if (experienceLevel != null && !experienceLevel.isBlank()) {
            String trimmed = experienceLevel.trim();
            if (VALID_EXPERIENCE_LEVELS.stream().noneMatch(exp -> exp.equalsIgnoreCase(trimmed))) {
                warnings.add("ExperienceLevel '" + experienceLevel + "' is non-standard; defaulting to 'Mid-level'");
                experienceLevel = "Mid-level";
            }
        } else {
            experienceLevel = "Mid-level";
        }

        // Validate OpeningsCount
        Integer openings = 1;
        if (openingsStr != null && !openingsStr.isBlank()) {
            try {
                openings = Integer.parseInt(openingsStr.trim());
                if (openings < 1) {
                    errors.add("OpeningsCount must be at least 1");
                }
            } catch (NumberFormatException e) {
                errors.add("OpeningsCount must be a valid integer");
            }
        }

        // Validate Salaries
        BigDecimal minSal = null;
        BigDecimal maxSal = null;
        if (salaryMinStr != null && !salaryMinStr.isBlank()) {
            try {
                minSal = new BigDecimal(salaryMinStr.trim().replaceAll("[^0-9.]", ""));
                if (minSal.compareTo(BigDecimal.ZERO) < 0) {
                    errors.add("SalaryMin cannot be negative");
                }
            } catch (Exception e) {
                errors.add("SalaryMin must be a valid number");
            }
        }
        if (salaryMaxStr != null && !salaryMaxStr.isBlank()) {
            try {
                maxSal = new BigDecimal(salaryMaxStr.trim().replaceAll("[^0-9.]", ""));
                if (maxSal.compareTo(BigDecimal.ZERO) < 0) {
                    errors.add("SalaryMax cannot be negative");
                }
            } catch (Exception e) {
                errors.add("SalaryMax must be a valid number");
            }
        }
        if (minSal != null && maxSal != null && minSal.compareTo(maxSal) > 0) {
            errors.add("SalaryMin cannot exceed SalaryMax");
        }

        // Validate Email
        if (contactEmail != null && !contactEmail.isBlank()) {
            if (!EMAIL_PATTERN.matcher(contactEmail.trim()).matches()) {
                errors.add("ContactEmail format is invalid");
            }
        }

        // Duplicate Check
        JobDuplicateDetectionService.DuplicateCheckResult dupResult =
                duplicateDetectionService.checkDuplicate(rowNumber, title, location, employmentType, companyId, userId, seenFingerprints);

        if (title != null && location != null) {
            String fp = duplicateDetectionService.generateFingerprint(title, location, employmentType);
            seenFingerprints.putIfAbsent(fp, rowNumber);
        }

        BulkRowStatus status;
        if (!errors.isEmpty()) {
            status = BulkRowStatus.INVALID;
        } else if (dupResult.isDuplicate()) {
            status = BulkRowStatus.DUPLICATE_WARNING;
            warnings.add(dupResult.reason());
        } else {
            status = BulkRowStatus.VALID;
            if (dupResult.isWarning()) {
                warnings.add(dupResult.reason());
            }
        }

        String salaryRangeDisplay = (minSal != null && maxSal != null)
                ? (minSal.toPlainString() + " - " + maxSal.toPlainString())
                : (minSal != null ? minSal.toPlainString() : "Undisclosed");

        return BulkJobRowPreviewDto.builder()
                .rowNumber(rowNumber)
                .title(title)
                .department(department)
                .location(location)
                .workMode(workMode)
                .employmentType(employmentType)
                .experienceLevel(experienceLevel)
                .openingsCount(openings)
                .salaryRange(salaryRangeDisplay)
                .skills(skills)
                .description(description)
                .status(status)
                .duplicateMatchLevel(dupResult.matchLevel())
                .duplicateReason(dupResult.reason())
                .errors(errors)
                .warnings(warnings)
                .build();
    }

    private String getCol(String[] row, Map<String, Integer> colMap, String key) {
        Integer idx = colMap.get(key);
        if (idx != null && idx < row.length) {
            String val = row[idx];
            if (val != null) {
                val = val.trim();
                if (val.startsWith("\"") && val.endsWith("\"") && val.length() >= 2) {
                    val = val.substring(1, val.length() - 1);
                }
                return val.replace("\"\"", "\"").trim();
            }
        }
        return null;
    }

    private List<String[]> parseCsv(MultipartFile file) {
        List<String[]> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            StringBuilder sb = new StringBuilder();
            boolean inQuotes = false;

            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty() && !inQuotes) {
                    continue; // Skip empty rows
                }
                sb.append(line);
                int quoteCount = countQuotes(line);
                if (quoteCount % 2 != 0) {
                    inQuotes = !inQuotes;
                }

                if (!inQuotes) {
                    rows.add(parseCsvLine(sb.toString()));
                    sb.setLength(0);
                } else {
                    sb.append("\n"); // Multi-line cell support
                }
            }
        } catch (IOException e) {
            throw new BadRequestException("Failed to read CSV input file: " + e.getMessage());
        }
        return rows;
    }

    private int countQuotes(String s) {
        int count = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == '"') count++;
        }
        return count;
    }

    private String[] parseCsvLine(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cur.append('"');
                    i++; // skip escaped quote
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                tokens.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        tokens.add(cur.toString());
        return tokens.toArray(new String[0]);
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "[]";
        }
    }

    @SuppressWarnings("unchecked")
    private List<String> fromJson(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, List.class);
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private void recordAudit(Long actorId, String actorEmail, Long tenantId, String action, String details, AuditSeverity severity) {
        try {
            if (auditLogService.isPresent()) {
                auditLogService.get().logAction(
                        actorId, actorEmail, null, null,
                        action, details,
                        "BULK_JOB_MANAGEMENT", severity, "SUCCESS", tenantId, "{}"
                );
            }
        } catch (Exception e) {
            log.warn("Failed to write audit log for bulk jobs: {}", e.getMessage());
        }
    }
}
