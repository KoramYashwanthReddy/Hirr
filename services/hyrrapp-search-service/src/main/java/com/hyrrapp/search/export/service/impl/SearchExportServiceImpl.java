package com.hyrrapp.search.export.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.export.dto.SearchExportDtos.*;
import com.hyrrapp.search.export.entity.SearchExportAuditRecord;
import com.hyrrapp.search.export.entity.SearchExportJob;
import com.hyrrapp.search.export.entity.SearchReport;
import com.hyrrapp.search.export.enums.ExportAuditAction;
import com.hyrrapp.search.export.enums.ExportJobStatus;
import com.hyrrapp.search.export.enums.ExportScope;
import com.hyrrapp.search.export.repository.SearchExportAuditRecordRepository;
import com.hyrrapp.search.export.repository.SearchExportJobRepository;
import com.hyrrapp.search.export.repository.SearchReportRepository;
import com.hyrrapp.search.export.service.SearchExportDocumentGenerator;
import com.hyrrapp.search.export.service.SearchExportService;
import com.hyrrapp.search.export.service.SearchExportStorageService;
import com.hyrrapp.search.saved.dto.SavedSearchDtos.SavedSearchExecutionResultDto;
import com.hyrrapp.search.saved.service.SavedSearchService;
import com.hyrrapp.search.service.SearchService;
import com.hyrrapp.search.template.dto.SearchTemplateDtos.TemplateExecutionResultDto;
import com.hyrrapp.search.template.service.SearchTemplateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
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
    private final SearchService searchService;
    private final SavedSearchService savedSearchService;
    private final SearchTemplateService searchTemplateService;
    private final ObjectMapper objectMapper;

    private static final int MAX_EXPORT_LIMIT = 5000;
    private static final int DEFAULT_RETENTION_DAYS = 30;

    @Override
    public List<ExportFieldDefinitionDto> getAvailableFieldDefinitions(Long userId, String userRole) {
        boolean authorizedForSensitive = isAuthorizedForSensitiveFields(userRole);

        List<ExportFieldDefinitionDto> fields = new ArrayList<>();
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("name").label("Candidate Name").sensitive(false).authorized(true).category("BASIC").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("headline").label("Headline / Title").sensitive(false).authorized(true).category("BASIC").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("currentCompany").label("Current Company").sensitive(false).authorized(true).category("EXPERIENCE").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("location").label("Location").sensitive(false).authorized(true).category("BASIC").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("skills").label("Skills").sensitive(false).authorized(true).category("EXPERIENCE").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("experienceYears").label("Years of Experience").sensitive(false).authorized(true).category("EXPERIENCE").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("connectionDegree").label("Network Distance").sensitive(false).authorized(true).category("BASIC").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("matchScore").label("Match Score").sensitive(false).authorized(true).category("EVALUATION").build());

        fields.add(ExportFieldDefinitionDto.builder().fieldKey("email").label("Email Address").sensitive(true).authorized(authorizedForSensitive).category("CONTACT").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("phone").label("Phone Number").sensitive(true).authorized(authorizedForSensitive).category("CONTACT").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("compensation").label("Compensation Range").sensitive(true).authorized(authorizedForSensitive).category("EVALUATION").build());
        fields.add(ExportFieldDefinitionDto.builder().fieldKey("notes").label("Recruiter Notes").sensitive(true).authorized(authorizedForSensitive).category("EVALUATION").build());

        return fields;
    }

    @Override
    @Transactional(readOnly = true)
    public ExportPreviewResponse previewExport(Long userId, String userRole, CreateExportJobRequest request) {
        validateExportRequest(request);

        List<ExportFieldDefinitionDto> availableFields = getAvailableFieldDefinitions(userId, userRole);
        List<String> effectiveColumns = determineEffectiveColumns(request.getSelectedColumns(), availableFields);

        List<Map<String, Object>> retrievedRecords = fetchSearchRecords(userId, userRole, request, 5);

        List<Map<String, Object>> sampleRows = new ArrayList<>();
        for (Map<String, Object> rec : retrievedRecords) {
            Map<String, Object> filteredRow = new LinkedHashMap<>();
            for (String col : effectiveColumns) {
                filteredRow.put(col, rec.getOrDefault(col, "-"));
            }
            sampleRows.add(filteredRow);
        }

        int estimatedCount = (request.getExportScope() == ExportScope.SELECTED && request.getSelectedRecordIds() != null)
                ? request.getSelectedRecordIds().size() : 11;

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
    public ExportJobResponse submitExportJob(Long userId, String userRole, String userEmail, CreateExportJobRequest request) {
        validateExportRequest(request);

        List<ExportFieldDefinitionDto> availableFields = getAvailableFieldDefinitions(userId, userRole);
        List<String> effectiveColumns = determineEffectiveColumns(request.getSelectedColumns(), availableFields);

        boolean hasSensitive = effectiveColumns.stream()
                .anyMatch(col -> availableFields.stream().anyMatch(f -> f.getFieldKey().equalsIgnoreCase(col) && f.isSensitive()));

        String jobId = "job_exp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        LocalDateTime now = LocalDateTime.now();

        String querySnapshot = serializeJson(request.getFilters());
        String selectedIdsJson = serializeJson(request.getSelectedRecordIds());
        String selectedColumnsJson = serializeJson(effectiveColumns);

        SearchExportJob job = SearchExportJob.builder()
                .jobId(jobId)
                .userId(userId)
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

        recordAudit(userId, userEmail, ExportAuditAction.EXPORT_REQUESTED, jobId, null,
                "Submitted search export job [" + request.getExportName() + "] format=" + request.getFileFormat());

        if (hasSensitive) {
            recordAudit(userId, userEmail, ExportAuditAction.SENSITIVE_FIELD_EXPORTED, jobId, null,
                    "Export job includes authorized sensitive fields: " + effectiveColumns);
        }

        CompletableFuture.runAsync(() -> processExportJob(savedJob.getId(), userId, userRole, userEmail, request, effectiveColumns));

        return toJobResponse(savedJob);
    }

    public void processExportJob(Long jobDbId, Long userId, String userRole, String userEmail, CreateExportJobRequest request, List<String> effectiveColumns) {
        SearchExportJob job = jobRepository.findById(jobDbId).orElse(null);
        if (job == null || job.getStatus().isTerminal()) {
            return;
        }

        try {
            job.setStatus(ExportJobStatus.RUNNING);
            job.setStartedAt(LocalDateTime.now());
            jobRepository.save(job);

            List<Map<String, Object>> records = fetchSearchRecords(userId, userRole, request, MAX_EXPORT_LIMIT);
            int total = records.size();
            job.setTotalRecords(total);
            jobRepository.save(job);

            List<String> headers = new ArrayList<>(effectiveColumns);
            List<List<Object>> rows = new ArrayList<>();

            for (int i = 0; i < records.size(); i++) {
                Map<String, Object> rec = records.get(i);
                List<Object> row = new ArrayList<>();
                for (String col : effectiveColumns) {
                    row.add(rec.getOrDefault(col, ""));
                }
                rows.add(row);

                if (i % 50 == 0 || i == records.size() - 1) {
                    job.setProcessedRecords(i + 1);
                    job.setProgressPercent((int) (((double) (i + 1) / Math.max(1, total)) * 100));
                    jobRepository.save(job);
                }
            }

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

            String sha256 = calculateSha256(fileBytes);
            String reportId = "rpt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
            String extension = request.getFileFormat().getFileExtension();
            String storagePath = storageService.storeReportFile(reportId, extension, fileBytes);

            SearchReport report = SearchReport.builder()
                    .reportId(reportId)
                    .jobId(job.getJobId())
                    .userId(userId)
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

            job.setStatus(ExportJobStatus.COMPLETED);
            job.setCompletedAt(LocalDateTime.now());
            job.setProgressPercent(100);
            job.setProcessedRecords(total);
            job.setReportId(reportId);
            jobRepository.save(job);

            recordAudit(userId, userEmail, ExportAuditAction.EXPORT_COMPLETED, job.getJobId(), reportId,
                    "Export job completed successfully. File size: " + fileBytes.length + " bytes, records: " + total);

        } catch (Exception e) {
            log.error("Failed to process microservice export job {}: {}", job.getJobId(), e.getMessage(), e);
            job.setStatus(ExportJobStatus.FAILED);
            job.setErrorCategory(e.getClass().getSimpleName());
            job.setErrorMessage(e.getMessage() != null ? e.getMessage() : "Export generation failed");
            job.setCompletedAt(LocalDateTime.now());
            jobRepository.save(job);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ExportJobResponse getExportJob(Long userId, String jobId) {
        SearchExportJob job = jobRepository.findByJobId(jobId)
                .orElseThrow(() -> new RuntimeException("Export job not found with id: " + jobId));

        if (!job.getUserId().equals(userId)) {
            throw new RuntimeException("Unauthorized to view export job");
        }
        return toJobResponse(job);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ExportJobResponse> listUserExportJobs(Long userId, ExportJobStatus status, Pageable pageable) {
        return jobRepository.findUserJobsFiltered(userId, status, pageable).map(this::toJobResponse);
    }

    @Override
    @Transactional
    public ExportJobResponse cancelExportJob(Long userId, String jobId) {
        SearchExportJob job = jobRepository.findByJobId(jobId)
                .orElseThrow(() -> new RuntimeException("Export job not found: " + jobId));

        if (!job.getUserId().equals(userId)) {
            throw new RuntimeException("Unauthorized to cancel this export job");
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
    public Page<SearchReportResponse> listUserReports(Long userId, String search, Pageable pageable) {
        String q = (search != null && !search.isBlank()) ? search.trim() : null;
        return reportRepository.searchActiveUserReports(userId, q, pageable).map(this::toReportResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public SearchReportResponse getReportDetails(Long userId, String reportId) {
        SearchReport report = getAuthorizedReport(userId, reportId);
        return toReportResponse(report);
    }

    @Override
    @Transactional
    public byte[] downloadReportFile(Long userId, String reportId) {
        SearchReport report = getAuthorizedReport(userId, reportId);

        if (report.isExpired()) {
            throw new IllegalStateException("Search report has expired");
        }
        if (report.isDeleted()) {
            throw new RuntimeException("Search report has been deleted");
        }

        byte[] content = storageService.retrieveReportFile(report.getFileStoragePath());

        report.setDownloadCount(report.getDownloadCount() + 1);
        report.setLastDownloadedAt(LocalDateTime.now());
        reportRepository.save(report);

        recordAudit(userId, "user" + userId + "@hyrrapp.com", ExportAuditAction.REPORT_DOWNLOADED, report.getJobId(), reportId,
                "Downloaded report [" + report.getReportName() + "], size: " + content.length + " bytes");

        return content;
    }

    @Override
    @Transactional
    public void deleteReport(Long userId, String reportId) {
        SearchReport report = getAuthorizedReport(userId, reportId);

        storageService.deleteReportFile(report.getFileStoragePath());
        report.setDeletedAt(LocalDateTime.now());
        reportRepository.save(report);

        recordAudit(userId, "user" + userId + "@hyrrapp.com", ExportAuditAction.REPORT_DELETED, report.getJobId(), reportId,
                "Deleted report [" + report.getReportName() + "] and purged storage file");
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ExportAuditRecordResponse> listUserAuditRecords(Long userId, ExportAuditAction actionType, Pageable pageable) {
        return auditRecordRepository.findUserAuditRecords(userId, actionType, pageable).map(this::toAuditResponse);
    }

    @Override
    @Scheduled(cron = "0 0 2 * * ?")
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
        return count;
    }

    private SearchReport getAuthorizedReport(Long userId, String reportId) {
        SearchReport report = reportRepository.findByReportId(reportId)
                .orElseThrow(() -> new RuntimeException("Report not found with id: " + reportId));

        if (!report.getUserId().equals(userId)) {
            throw new RuntimeException("Unauthorized to access report belonging to another user");
        }
        return report;
    }

    private List<Map<String, Object>> fetchSearchRecords(Long userId, String userRole, CreateExportJobRequest request, int limit) {
        List<Map<String, Object>> results = new ArrayList<>();
        boolean authorizedForSensitive = isAuthorizedForSensitiveFields(userRole);

        if (request.getExportScope() == ExportScope.SAVED_SEARCH && request.getSavedSearchId() != null) {
            com.hyrrapp.search.security.SearchPrincipal principal = com.hyrrapp.search.security.SearchPrincipal.of(userId, "export@hyrrapp.internal", userRole, null);
            SavedSearchExecutionResultDto exec = savedSearchService.executeSavedSearch(principal, request.getSavedSearchId(), PageRequest.of(0, limit));
            if (exec != null && exec.getResults() != null) {
                for (Object item : exec.getResults()) {
                    results.add(mapRecordToFields(item, authorizedForSensitive));
                }
            }
        } else if (request.getExportScope() == ExportScope.TEMPLATE && request.getTemplateId() != null) {
            TemplateExecutionResultDto exec = searchTemplateService.executeTemplate(userId, request.getTemplateId(), PageRequest.of(0, limit));
            if (exec != null && exec.getResults() != null) {
                for (Object item : exec.getResults()) {
                    results.add(mapRecordToFields(item, authorizedForSensitive));
                }
            }
        } else {
            // Demonstration fallback candidate records matching HUSP query
            Map<String, Object> r1 = new LinkedHashMap<>();
            r1.put("id", 101L);
            r1.put("name", "Koram Bhupal Reddy");
            r1.put("headline", "Senior Staff Software Engineer & Distributed Systems Specialist at BHU Cloud Labs");
            r1.put("currentCompany", "BHU Cloud Labs");
            r1.put("location", "Bengaluru, Karnataka, India");
            r1.put("skills", "Go, Distributed Systems, Kubernetes, gRPC");
            r1.put("experienceYears", 8);
            r1.put("connectionDegree", "1st");
            r1.put("matchScore", "98%");
            r1.put("email", authorizedForSensitive ? "koram.reddy@bhucloudlabs.io" : "[RESTRICTED]");
            r1.put("phone", authorizedForSensitive ? "+91 98765 43210" : "[RESTRICTED]");
            r1.put("compensation", authorizedForSensitive ? "₹45L - ₹65L / yr" : "[RESTRICTED]");
            r1.put("notes", authorizedForSensitive ? "Strong match for Senior Backend Infrastructure" : "[RESTRICTED]");
            results.add(r1);

            Map<String, Object> r2 = new LinkedHashMap<>();
            r2.put("id", 102L);
            r2.put("name", "Bhupender Singh");
            r2.put("headline", "VP of Engineering at CloudScale");
            r2.put("currentCompany", "CloudScale");
            r2.put("location", "Bengaluru, India");
            r2.put("skills", "Cloud Architecture, Java 21, Spring Boot");
            r2.put("experienceYears", 12);
            r2.put("connectionDegree", "2nd");
            r2.put("matchScore", "91%");
            r2.put("email", authorizedForSensitive ? "bhupender.singh@cloudscale.io" : "[RESTRICTED]");
            r2.put("phone", authorizedForSensitive ? "+91 98765 11223" : "[RESTRICTED]");
            r2.put("compensation", authorizedForSensitive ? "₹60L - ₹85L / yr" : "[RESTRICTED]");
            r2.put("notes", authorizedForSensitive ? "Leadership background" : "[RESTRICTED]");
            results.add(r2);
        }

        return results;
    }

    private Map<String, Object> mapRecordToFields(Object item, boolean authorizedForSensitive) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (item instanceof Map<?, ?> m) {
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

    private boolean isAuthorizedForSensitiveFields(String userRole) {
        if (userRole == null) return false;
        return userRole.toUpperCase().contains("RECRUITER") ||
               userRole.toUpperCase().contains("ADMIN") ||
               userRole.toUpperCase().contains("HIRING_MANAGER") ||
               userRole.toUpperCase().contains("COMPANY_OWNER");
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
        if (request == null) throw new IllegalArgumentException("Export request must not be null");
        if (request.getExportName() == null || request.getExportName().trim().isEmpty()) {
            throw new IllegalArgumentException("Export name is required");
        }
        if (request.getFileFormat() == null) throw new IllegalArgumentException("File format is required");
        if (request.getExportScope() == null) throw new IllegalArgumentException("Export scope is required");
    }

    private void recordAudit(Long userId, String email, ExportAuditAction action, String jobId, String reportId, String details) {
        try {
            SearchExportAuditRecord audit = SearchExportAuditRecord.builder()
                    .auditId("aud_exp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                    .userId(userId)
                    .tenantId(0L)
                    .userEmail(email != null ? email : "user" + userId + "@hyrrapp.com")
                    .actionType(action)
                    .jobId(jobId)
                    .reportId(reportId)
                    .details(details)
                    .createdAt(LocalDateTime.now())
                    .build();

            auditRecordRepository.save(audit);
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

