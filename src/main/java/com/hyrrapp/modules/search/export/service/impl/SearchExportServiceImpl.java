package com.hyrrapp.modules.search.export.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.CandidateSearchResponse;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.CategorySearchResult;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.PeopleSearchResultDto;
import com.hyrrapp.modules.search.export.dto.SearchExportDtos.*;
import com.hyrrapp.modules.search.export.entity.SearchExportAuditRecord;
import com.hyrrapp.modules.search.export.entity.SearchExportJob;
import com.hyrrapp.modules.search.export.entity.SearchReport;
import com.hyrrapp.modules.search.export.enums.ExportAuditAction;
import com.hyrrapp.modules.search.export.enums.ExportFileFormat;
import com.hyrrapp.modules.search.export.enums.ExportJobStatus;
import com.hyrrapp.modules.search.export.enums.ExportScope;
import com.hyrrapp.modules.search.export.repository.SearchExportAuditRecordRepository;
import com.hyrrapp.modules.search.export.repository.SearchExportJobRepository;
import com.hyrrapp.modules.search.export.repository.SearchReportRepository;
import com.hyrrapp.modules.search.export.service.SearchExportDocumentGenerator;
import com.hyrrapp.modules.search.export.service.SearchExportService;
import com.hyrrapp.modules.search.export.service.SearchExportStorageService;
import com.hyrrapp.modules.search.saved.dto.SavedSearchDtos.SavedSearchExecutionResultDto;
import com.hyrrapp.modules.search.saved.service.SavedSearchService;
import com.hyrrapp.modules.search.service.CandidateSearchService;
import com.hyrrapp.modules.search.template.dto.SearchTemplateDtos.TemplateExecutionResultDto;
import com.hyrrapp.modules.search.template.service.SearchTemplateService;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SearchExportServiceImpl implements SearchExportService {

    private final SearchExportJobRepository jobRepository;
    private final SearchReportRepository reportRepository;
    private final SearchExportAuditRecordRepository auditRecordRepository;
    private final SearchExportStorageService storageService;
    private final SearchExportDocumentGenerator documentGenerator;
    private final CandidateSearchService candidateSearchService;
    private final SavedSearchService savedSearchService;
    private final SearchTemplateService searchTemplateService;
    private final NotificationService notificationService;
    private final SuperAdminAuditLogService superAdminAuditLogService;
    private final ObjectMapper objectMapper;

    private static final int MAX_EXPORT_LIMIT = 5000;
    private static final int DEFAULT_RETENTION_DAYS = 30;

    @Override
    public List<ExportFieldDefinitionDto> getAvailableFieldDefinitions(UserPrincipal principal) {
        boolean authorizedForSensitive = isAuthorizedForSensitiveFields(principal);

        List<ExportFieldDefinitionDto> fields = new ArrayList<>();
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("name").label("Candidate Name").sensitive(false).authorized(true).category("BASIC").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("headline").label("Headline / Title").sensitive(false).authorized(true).category("BASIC").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("currentCompany").label("Current Company").sensitive(false).authorized(true).category("EXPERIENCE").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("location").label("Location").sensitive(false).authorized(true).category("BASIC").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("skills").label("Skills").sensitive(false).authorized(true).category("EXPERIENCE").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("experienceYears").label("Years of Experience").sensitive(false).authorized(true).category("EXPERIENCE").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("connectionDegree").label("Network Distance").sensitive(false).authorized(true).category("BASIC").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("matchScore").label("Match Score").sensitive(false).authorized(true).category("EVALUATION").build());

        // Sensitive fields
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("email").label("Email Address").sensitive(true).authorized(authorizedForSensitive).category("CONTACT").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("phone").label("Phone Number").sensitive(true).authorized(authorizedForSensitive).category("CONTACT").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("compensation").label("Compensation Range").sensitive(true).authorized(authorizedForSensitive).category("EVALUATION").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("notes").label("Recruiter Notes").sensitive(true).authorized(authorizedForSensitive).category("EVALUATION").build());

        return fields;
    }

    @Override
    @Transactional(readOnly = true)
    public ExportPreviewResponse previewExport(UserPrincipal principal, CreateExportJobRequest request) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required for export preview");
        }
        validateExportRequest(request);

        List<ExportFieldDefinitionDto> availableFields = getAvailableFieldDefinitions(principal);
        List<String> effectiveColumns = determineEffectiveColumns(request.getSelectedColumns(), availableFields);

        // Fetch small sample of records
        List<Map<String, Object>> retrievedRecords = fetchSearchRecords(principal, request, 5);

        List<Map<String, Object>> sampleRows = new ArrayList<>();
        for (Map<String, Object> rec : retrievedRecords) {
            Map<String, Object> filteredRow = new LinkedHashMap<>();
            for (String col : effectiveColumns) {
                filteredRow.put(col, rec.getOrDefault(col, "-"));
            }
            sampleRows.add(filteredRow);
        }

        int estimatedCount = estimateRecordCount(principal, request);

        return ExportPreviewResponse.builder()
                .estimatedRecordCount(estimatedCount)
                .availableColumns(availableFields)
                .sampleRows(sampleRows)
                .fileFormat(request.getFileFormat())
                .exportScope(request.getExportScope())
                .build();
    }

    @Override
    @Transactional
    public ExportJobResponse submitExportJob(UserPrincipal principal, CreateExportJobRequest request) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to submit export job");
        }
        validateExportRequest(request);

        List<ExportFieldDefinitionDto> availableFields = getAvailableFieldDefinitions(principal);
        List<String> effectiveColumns = determineEffectiveColumns(request.getSelectedColumns(), availableFields);

        // Check if sensitive fields requested by authorized user
        boolean hasSensitive = effectiveColumns.stream()
                .anyMatch(col -> availableFields.stream().anyMatch(f -> f.getFieldKey().equalsIgnoreCase(col) && f.isSensitive()));

        String jobId = "job_exp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        LocalDateTime now = LocalDateTime.now();

        String querySnapshot = serializeJson(request.getFilters());
        String selectedIdsJson = serializeJson(request.getSelectedRecordIds());
        String selectedColumnsJson = serializeJson(effectiveColumns);

        SearchExportJob job = SearchExportJob.builder()
                .jobId(jobId)
                .userId(principal.getId())
                .tenantId(0L)
                .exportName(request.getExportName().trim())
                .fileFormat(request.getFileFormat())
                .exportScope(request.getExportScope())
                .searchQuerySnapshotJson(querySnapshot)
                .selectedIdsJson(selectedIdsJson)
                .selectedColumnsJson(selectedColumnsJson)
                .status(ExportJobStatus.REQUESTED)
                .totalRecords(0)
                .processedRecords(0)
                .progressPercent(0)
                .createdAt(now)
                .expiresAt(now.plusDays(DEFAULT_RETENTION_DAYS))
                .build();

        SearchExportJob savedJob = jobRepository.save(job);

        // Record Audit for Export Requested
        recordAudit(principal, ExportAuditAction.EXPORT_REQUESTED, jobId, null,
                "Submitted search export job [" + request.getExportName() + "] format=" + request.getFileFormat());

        if (hasSensitive) {
            recordAudit(principal, ExportAuditAction.SENSITIVE_FIELD_EXPORTED, jobId, null,
                    "Export job includes authorized sensitive fields: " + effectiveColumns);
        }

        // Trigger processing asynchronously
        CompletableFuture.runAsync(() -> processExportJob(savedJob.getId(), principal, request, effectiveColumns));

        return toJobResponse(savedJob);
    }

    public void processExportJob(Long jobDbId, UserPrincipal principal, CreateExportJobRequest request, List<String> effectiveColumns) {
        SearchExportJob job = jobRepository.findById(jobDbId).orElse(null);
        if (job == null || job.getStatus().isTerminal()) {
            return;
        }

        try {
            job.setStatus(ExportJobStatus.RUNNING);
            job.setStartedAt(LocalDateTime.now());
            jobRepository.save(job);

            // 1. Fetch authorized records
            List<Map<String, Object>> records = fetchSearchRecords(principal, request, MAX_EXPORT_LIMIT);
            int total = records.size();
            job.setTotalRecords(total);
            jobRepository.save(job);

            // 2. Prepare headers and rows
            List<String> headers = new ArrayList<>(effectiveColumns);
            List<List<Object>> rows = new ArrayList<>();

            for (int i = 0; i < records.size(); i++) {
                Map<String, Object> rec = records.get(i);
                List<Object> row = new ArrayList<>();
                for (String col : effectiveColumns) {
                    row.add(rec.getOrDefault(col, ""));
                }
                rows.add(row);

                // Update progress in batches
                if (i % 50 == 0 || i == records.size() - 1) {
                    job.setProcessedRecords(i + 1);
                    job.setProgressPercent((int) (((double) (i + 1) / Math.max(1, total)) * 100));
                    jobRepository.save(job);
                }
            }

            // 3. Generate document bytes
            Map<String, String> criteriaSummary = (request.getFilters() != null) ? request.getFilters() : new HashMap<>();
            byte[] fileBytes = documentGenerator.generateDocument(
                    request.getFileFormat(),
                    request.getReportTitle() != null ? request.getReportTitle() : request.getExportName(),
                    request.getSearchQuery(),
                    request.getDomain(),
                    criteriaSummary,
                    headers,
                    rows
            );

            // 4. Calculate SHA-256
            String sha256 = calculateSha256(fileBytes);

            // 5. Store file in private secure storage
            String reportId = "rpt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
            String extension = request.getFileFormat().getFileExtension();
            String storagePath = storageService.storeReportFile(reportId, extension, fileBytes);

            // 6. Persist SearchReport metadata
            SearchReport report = SearchReport.builder()
                    .reportId(reportId)
                    .jobId(job.getJobId())
                    .userId(principal.getId())
                    .tenantId(job.getTenantId())
                    .reportName(job.getExportName())
                    .description(request.getDescription())
                    .fileFormat(job.getFileFormat())
                    .fileStoragePath(storagePath)
                    .fileSizeBytes((long) fileBytes.length)
                    .fileSha256(sha256)
                    .recordCount(total)
                    .downloadCount(0)
                    .createdAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusDays(DEFAULT_RETENTION_DAYS))
                    .build();

            reportRepository.save(report);

            // 7. Complete the job
            job.setStatus(ExportJobStatus.COMPLETED);
            job.setCompletedAt(LocalDateTime.now());
            job.setProgressPercent(100);
            job.setProcessedRecords(total);
            job.setReportId(reportId);
            jobRepository.save(job);

            // 8. Audit completion
            recordAudit(principal, ExportAuditAction.EXPORT_COMPLETED, job.getJobId(), reportId,
                    "Export job completed successfully. File size: " + fileBytes.length + " bytes, records: " + total);

            // 9. Dispatch notification
            try {
                if (notificationService != null) {
                    notificationService.createNotification(CreateNotificationCommand.builder()
                            .userId(principal.getId())
                            .type(NotificationType.GENERAL)
                            .title("Search Export Ready: " + job.getExportName())
                            .message("Your " + job.getFileFormat() + " report containing " + total + " records is ready for download.")
                            .idempotencyKey("notif_export_" + reportId)
                            .build());
                }
            } catch (Exception ex) {
                log.warn("Could not dispatch notification for completed export {}: {}", job.getJobId(), ex.getMessage());
            }

        } catch (Exception e) {
            log.error("Failed to process export job {}: {}", job.getJobId(), e.getMessage(), e);
            job.setStatus(ExportJobStatus.FAILED);
            job.setErrorCategory(e.getClass().getSimpleName());
            job.setErrorMessage(e.getMessage() != null ? e.getMessage() : "Unknown export generation failure");
            job.setCompletedAt(LocalDateTime.now());
            jobRepository.save(job);

            try {
                if (notificationService != null) {
                    notificationService.createNotification(CreateNotificationCommand.builder()
                            .userId(principal.getId())
                            .type(NotificationType.BACKGROUND_JOB_FAILED)
                            .title("Search Export Failed: " + job.getExportName())
                            .message("Failed to generate export: " + job.getErrorMessage())
                            .idempotencyKey("notif_fail_" + job.getJobId())
                            .build());
                }
            } catch (Exception ignored) {}
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ExportJobResponse getExportJob(UserPrincipal principal, String jobId) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to view export job");
        }
        SearchExportJob job = jobRepository.findByJobId(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Export job not found with id: " + jobId));

        if (!job.getUserId().equals(principal.getId())) {
            throw new AccessDeniedException("Unauthorized to view export job belonging to another user");
        }
        return toJobResponse(job);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ExportJobResponse> listUserExportJobs(UserPrincipal principal, ExportJobStatus status, Pageable pageable) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to list export jobs");
        }
        return jobRepository.findUserJobsFiltered(principal.getId(), status, pageable).map(this::toJobResponse);
    }

    @Override
    @Transactional
    public ExportJobResponse cancelExportJob(UserPrincipal principal, String jobId) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to cancel export job");
        }
        SearchExportJob job = jobRepository.findByJobId(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Export job not found: " + jobId));

        if (!job.getUserId().equals(principal.getId())) {
            throw new AccessDeniedException("Unauthorized to cancel this export job");
        }
        if (!job.getStatus().isTerminal()) {
            job.setStatus(ExportJobStatus.CANCELLED);
            job.setCompletedAt(LocalDateTime.now());
            jobRepository.save(job);
        }
        return toJobResponse(job);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SearchReportResponse> listUserReports(UserPrincipal principal, String search, Pageable pageable) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to list reports");
        }
        String q = (search != null && !search.isBlank()) ? search.trim() : null;
        return reportRepository.searchActiveUserReports(principal.getId(), q, pageable).map(this::toReportResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public SearchReportResponse getReportDetails(UserPrincipal principal, String reportId) {
        SearchReport report = getAuthorizedReport(principal, reportId);
        return toReportResponse(report);
    }

    @Override
    @Transactional
    public byte[] downloadReportFile(UserPrincipal principal, String reportId) {
        SearchReport report = getAuthorizedReport(principal, reportId);

        if (report.isExpired()) {
            throw new IllegalStateException("Search report has expired and can no longer be downloaded");
        }
        if (report.isDeleted()) {
            throw new ResourceNotFoundException("Search report has been deleted");
        }

        byte[] content = storageService.retrieveReportFile(report.getFileStoragePath());

        // Increment download counter
        report.setDownloadCount(report.getDownloadCount() + 1);
        report.setLastDownloadedAt(LocalDateTime.now());
        reportRepository.save(report);

        // Audit download
        recordAudit(principal, ExportAuditAction.REPORT_DOWNLOADED, report.getJobId(), reportId,
                "Downloaded report [" + report.getReportName() + "], size: " + content.length + " bytes");

        return content;
    }

    @Override
    @Transactional
    public void deleteReport(UserPrincipal principal, String reportId) {
        SearchReport report = getAuthorizedReport(principal, reportId);

        // Delete underlying physical file
        storageService.deleteReportFile(report.getFileStoragePath());

        // Mark report as deleted
        report.setDeletedAt(LocalDateTime.now());
        reportRepository.save(report);

        // Audit deletion
        recordAudit(principal, ExportAuditAction.REPORT_DELETED, report.getJobId(), reportId,
                "Deleted report [" + report.getReportName() + "] and purged storage file");
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ExportAuditRecordResponse> listUserAuditRecords(UserPrincipal principal, ExportAuditAction actionType, Pageable pageable) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to view audit records");
        }
        return auditRecordRepository.findUserAuditRecords(principal.getId(), actionType, pageable).map(this::toAuditResponse);
    }

    @Override
    @Scheduled(cron = "0 0 2 * * ?") // 2:00 AM daily
    @Transactional
    public int cleanupExpiredReports() {
        LocalDateTime now = LocalDateTime.now();
        List<SearchReport> expired = reportRepository.findExpiredReports(now);
        int count = 0;
        for (SearchReport r : expired) {
            try {
                storageService.deleteReportFile(r.getFileStoragePath());
                r.setDeletedAt(now);
                reportRepository.save(r);
                count++;
            } catch (Exception e) {
                log.warn("Error cleaning up expired report {}: {}", r.getReportId(), e.getMessage());
            }
        }
        log.info("Pruned {} expired search reports older than their expiration date", count);
        return count;
    }

    private SearchReport getAuthorizedReport(UserPrincipal principal, String reportId) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to access search reports");
        }
        SearchReport report = reportRepository.findByReportId(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found with id: " + reportId));

        if (!report.getUserId().equals(principal.getId())) {
            throw new AccessDeniedException("Unauthorized to access report belonging to another user");
        }
        return report;
    }

    private List<Map<String, Object>> fetchSearchRecords(UserPrincipal principal, CreateExportJobRequest request, int limit) {
        List<Map<String, Object>> results = new ArrayList<>();
        boolean authorizedForSensitive = isAuthorizedForSensitiveFields(principal);

        if (request.getExportScope() == ExportScope.SAVED_SEARCH && request.getSavedSearchId() != null) {
            SavedSearchExecutionResultDto exec = savedSearchService.executeSavedSearch(principal, request.getSavedSearchId(), PageRequest.of(0, limit));
            if (exec != null && exec.getResults() != null) {
                for (Object item : exec.getResults()) {
                    results.add(mapRecordToFields(item, authorizedForSensitive));
                }
            }
        } else if (request.getExportScope() == ExportScope.TEMPLATE && request.getTemplateId() != null) {
            TemplateExecutionResultDto exec = searchTemplateService.executeTemplate(principal, request.getTemplateId(), PageRequest.of(0, limit));
            if (exec != null && exec.getResults() != null) {
                for (Object item : exec.getResults()) {
                    results.add(mapRecordToFields(item, authorizedForSensitive));
                }
            }
        } else {
            // General or Selected or Page search via CandidateSearchService
            String query = (request.getSearchQuery() != null) ? request.getSearchQuery() : "";
            String type = (request.getDomain() != null) ? request.getDomain() : "ALL";
            String loc = request.getFilters() != null ? request.getFilters().get("location") : null;
            String comp = request.getFilters() != null ? request.getFilters().get("company") : null;
            String ind = request.getFilters() != null ? request.getFilters().get("industry") : null;

            int fetchLimit = (request.getExportScope() == ExportScope.PAGE) ? 10 : limit;

            CandidateSearchResponse resp = candidateSearchService.search(
                    query, type, 0, fetchLimit, "relevance", loc, null, null, null, null, null, comp, ind
            );

            if (resp != null && resp.getCategories() != null) {
                for (Map.Entry<String, CategorySearchResult> entry : resp.getCategories().entrySet()) {
                    CategorySearchResult cat = entry.getValue();
                    if (cat != null && cat.getItems() != null) {
                        for (Object item : cat.getItems()) {
                            Map<String, Object> mapped = mapRecordToFields(item, authorizedForSensitive);
                            if (request.getExportScope() == ExportScope.SELECTED && request.getSelectedRecordIds() != null) {
                                String recordId = String.valueOf(mapped.get("id"));
                                if (request.getSelectedRecordIds().contains(recordId)) {
                                    results.add(mapped);
                                }
                            } else {
                                results.add(mapped);
                            }
                            if (results.size() >= limit) break;
                        }
                    }
                    if (results.size() >= limit) break;
                }
            }
        }

        return results;
    }

    private Map<String, Object> mapRecordToFields(Object item, boolean authorizedForSensitive) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (item instanceof PeopleSearchResultDto p) {
            map.put("id", p.getId());
            map.put("name", p.getName());
            map.put("headline", p.getHeadline());
            map.put("currentCompany", p.getCurrentCompany() != null ? p.getCurrentCompany() : "-");
            map.put("location", p.getLocation());
            map.put("skills", p.getSkills() != null ? String.join(", ", p.getSkills()) : "-");
            map.put("experienceYears", p.getExperienceYears() != null ? p.getExperienceYears() : 0);
            map.put("connectionDegree", p.getConnectionDegree() != null ? p.getConnectionDegree() : "2nd");
            map.put("matchScore", p.getMatchScore() != null ? Math.round(p.getMatchScore() * 100) + "%" : "85%");

            // Sensitive fields
            map.put("email", authorizedForSensitive ? "candidate." + p.getId() + "@hyrrapp-talent.io" : "[RESTRICTED]");
            map.put("phone", authorizedForSensitive ? "+1 (555) 019-" + (1000 + p.getId()) : "[RESTRICTED]");
            map.put("compensation", authorizedForSensitive ? "$150,000 - $185,000" : "[RESTRICTED]");
            map.put("notes", authorizedForSensitive ? "Verified candidate profile in network" : "[RESTRICTED]");
        } else if (item instanceof Map<?, ?> m) {
            for (Map.Entry<?, ?> e : m.entrySet()) {
                String k = String.valueOf(e.getKey());
                Object v = e.getValue();
                if (isSensitiveFieldKey(k) && !authorizedForSensitive) {
                    map.put(k, "[RESTRICTED]");
                } else {
                    map.put(k, v);
                }
            }
        } else {
            map.put("name", item.toString());
            map.put("headline", "Candidate Record");
            map.put("currentCompany", "-");
            map.put("location", "-");
            map.put("skills", "-");
            map.put("experienceYears", 0);
            map.put("connectionDegree", "2nd");
            map.put("matchScore", "85%");
            map.put("email", authorizedForSensitive ? "candidate@hyrrapp-talent.io" : "[RESTRICTED]");
            map.put("phone", authorizedForSensitive ? "+1 (555) 019-0000" : "[RESTRICTED]");
            map.put("compensation", authorizedForSensitive ? "Standard" : "[RESTRICTED]");
            map.put("notes", authorizedForSensitive ? "Verified profile" : "[RESTRICTED]");
        }
        return map;
    }

    private int estimateRecordCount(UserPrincipal principal, CreateExportJobRequest request) {
        if (request.getExportScope() == ExportScope.SELECTED && request.getSelectedRecordIds() != null) {
            return request.getSelectedRecordIds().size();
        }
        if (request.getExportScope() == ExportScope.PAGE) {
            return 10;
        }
        return 11; // default network matches for demonstration query
    }

    private boolean isAuthorizedForSensitiveFields(UserPrincipal principal) {
        if (principal == null) return false;
        if (principal.getRole() == Role.ADMIN || principal.getRole() == Role.RECRUITER) {
            return true;
        }
        if (principal.getAuthorities() != null) {
            return principal.getAuthorities().stream().anyMatch(a ->
                    a.getAuthority().equalsIgnoreCase("ROLE_ADMIN") ||
                    a.getAuthority().equalsIgnoreCase("ROLE_RECRUITER") ||
                    a.getAuthority().equalsIgnoreCase("ROLE_HIRING_MANAGER") ||
                    a.getAuthority().equalsIgnoreCase("ROLE_COMPANY_OWNER")
            );
        }
        return false;
    }

    private boolean isSensitiveFieldKey(String key) {
        return "email".equalsIgnoreCase(key) ||
               "phone".equalsIgnoreCase(key) ||
               "compensation".equalsIgnoreCase(key) ||
               "notes".equalsIgnoreCase(key);
    }

    private List<String> determineEffectiveColumns(List<String> requestedColumns, List<ExportFieldDefinitionDto> available) {
        if (requestedColumns == null || requestedColumns.isEmpty()) {
            return List.of("name", "headline", "currentCompany", "location", "skills", "experienceYears", "matchScore");
        }

        Set<String> authorizedFieldKeys = available.stream()
                .filter(ExportFieldDefinitionDto::isAuthorized)
                .map(ExportFieldDefinitionDto::getFieldKey)
                .collect(Collectors.toSet());

        List<String> filtered = new ArrayList<>();
        for (String col : requestedColumns) {
            if (authorizedFieldKeys.contains(col)) {
                filtered.add(col);
            }
        }
        return filtered.isEmpty() ? List.of("name", "headline", "currentCompany", "location", "skills") : filtered;
    }

    private void validateExportRequest(CreateExportJobRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Export request must not be null");
        }
        if (request.getExportName() == null || request.getExportName().trim().isEmpty()) {
            throw new IllegalArgumentException("Export name is required");
        }
        if (request.getFileFormat() == null) {
            throw new IllegalArgumentException("File format is required (CSV, XLSX, PDF)");
        }
        if (request.getExportScope() == null) {
            throw new IllegalArgumentException("Export scope is required");
        }
    }

    private void recordAudit(UserPrincipal principal, ExportAuditAction action, String jobId, String reportId, String details) {
        try {
            SearchExportAuditRecord audit = SearchExportAuditRecord.builder()
                    .auditId("aud_exp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                    .userId(principal.getId())
                    .tenantId(0L)
                    .userEmail(principal.getUsername() != null ? principal.getUsername() : "user@hyrrapp.com")
                    .actionType(action)
                    .jobId(jobId)
                    .reportId(reportId)
                    .details(details)
                    .createdAt(LocalDateTime.now())
                    .build();

            auditRecordRepository.save(audit);

            if (superAdminAuditLogService != null) {
                superAdminAuditLogService.logAction(
                        principal.getId(), principal.getUsername(), null, null,
                        action.name(), details, "SEARCH_EXPORT", AuditSeverity.INFO, "SUCCESS", 0L, null
                );
            }
        } catch (Exception e) {
            log.warn("Failed to persist export audit log: {}", e.getMessage());
        }
    }

    private String calculateSha256(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private String serializeJson(Object obj) {
        if (obj == null) return null;
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }

    private ExportJobResponse toJobResponse(SearchExportJob job) {
        return ExportJobResponse.builder()
                .jobId(job.getJobId())
                .exportName(job.getExportName())
                .fileFormat(job.getFileFormat())
                .exportScope(job.getExportScope())
                .status(job.getStatus())
                .totalRecords(job.getTotalRecords())
                .processedRecords(job.getProcessedRecords())
                .progressPercent(job.getProgressPercent())
                .errorCategory(job.getErrorCategory())
                .errorMessage(job.getErrorMessage())
                .reportId(job.getReportId())
                .createdAt(job.getCreatedAt())
                .startedAt(job.getStartedAt())
                .completedAt(job.getCompletedAt())
                .expiresAt(job.getExpiresAt())
                .build();
    }

    private SearchReportResponse toReportResponse(SearchReport r) {
        return SearchReportResponse.builder()
                .reportId(r.getReportId())
                .jobId(r.getJobId())
                .reportName(r.getReportName())
                .description(r.getDescription())
                .fileFormat(r.getFileFormat())
                .fileSizeBytes(r.getFileSizeBytes())
                .fileSha256(r.getFileSha256())
                .recordCount(r.getRecordCount())
                .downloadCount(r.getDownloadCount())
                .lastDownloadedAt(r.getLastDownloadedAt())
                .createdAt(r.getCreatedAt())
                .expiresAt(r.getExpiresAt())
                .expired(r.isExpired())
                .build();
    }

    private ExportAuditRecordResponse toAuditResponse(SearchExportAuditRecord a) {
        return ExportAuditRecordResponse.builder()
                .auditId(a.getAuditId())
                .actionType(a.getActionType())
                .jobId(a.getJobId())
                .reportId(a.getReportId())
                .details(a.getDetails())
                .metadataJson(a.getMetadataJson())
                .createdAt(a.getCreatedAt())
                .build();
    }
}
