package com.hyrrapp.modules.jobs.bulk.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.bulk.dto.*;
import com.hyrrapp.modules.jobs.bulk.enums.BulkJobImportMode;
import com.hyrrapp.modules.jobs.bulk.service.BulkJobService;
import com.hyrrapp.modules.jobs.security.JobAuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/jobs/bulk")
@RequiredArgsConstructor
public class BulkJobController {

    private final BulkJobService bulkJobService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private JobAuthorizationService jobAuthorizationService;

    public void setJobAuthorizationService(JobAuthorizationService jobAuthorizationService) {
        this.jobAuthorizationService = jobAuthorizationService;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.company.service.IdempotencyService idempotencyService;

    public void setIdempotencyService(com.hyrrapp.modules.company.service.IdempotencyService idempotencyService) {
        this.idempotencyService = idempotencyService;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    public void setObjectMapper(com.fasterxml.jackson.databind.ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    private com.fasterxml.jackson.databind.ObjectMapper getObjectMapper() {
        return objectMapper != null ? objectMapper : new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules();
    }

    /**
     * Download standard CSV template with sample data.
     */
    @GetMapping("/template")
    public ResponseEntity<byte[]> downloadTemplate() {
        byte[] csv = bulkJobService.generateTemplateCsv();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"jobs_bulk_import_template.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    /**
     * Retrieve field specifications and format documentation for the template.
     */
    @GetMapping("/template/fields")
    public ResponseEntity<ApiResponse<List<BulkJobTemplateField>>> getTemplateFields() {
        return ResponseEntity.ok(ApiResponse.success(bulkJobService.getTemplateFields()));
    }

    /**
     * Dry-run validation and preview without database writes.
     */
    @PostMapping(value = "/validate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<BulkJobValidationPreviewDto>> validateImport(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        if (companyId != null && jobAuthorizationService != null) {
            jobAuthorizationService.enforceCompanyAccess(companyId, userPrincipal, "CREATE_JOB");
        }

        Long userId = (companyId == null && userPrincipal != null) ? userPrincipal.getId() : null;
        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";

        BulkJobValidationPreviewDto preview = bulkJobService.validateImport(file, companyId, userId, actor);
        return ResponseEntity.ok(ApiResponse.success("Import file validated successfully", preview));
    }

    public ResponseEntity<ApiResponse<BulkJobImportResultDto>> processImport(
            MultipartFile file,
            BulkJobImportMode importMode,
            Long companyId,
            String clientBatchId,
            boolean skipDuplicates,
            UserPrincipal userPrincipal
    ) {
        return processImport(null, file, importMode, companyId, clientBatchId, skipDuplicates, userPrincipal);
    }

    /**
     * Confirm and process bulk job import.
     */
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<BulkJobImportResultDto>> processImport(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "importMode", defaultValue = "CREATE_DRAFT") BulkJobImportMode importMode,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @RequestParam(value = "clientBatchId", required = false) String clientBatchId,
            @RequestParam(value = "skipDuplicates", defaultValue = "false") boolean skipDuplicates,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        if (companyId != null && jobAuthorizationService != null) {
            jobAuthorizationService.enforceCompanyAccess(companyId, userPrincipal, "CREATE_JOB");
        }

        Long userId = (companyId == null && userPrincipal != null) ? userPrincipal.getId() : null;
        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        String email = userPrincipal != null ? userPrincipal.getEmail() : actor;

        BulkJobImportRequest request = BulkJobImportRequest.builder()
                .importMode(importMode)
                .companyId(companyId)
                .clientBatchId(clientBatchId)
                .skipDuplicates(skipDuplicates)
                .build();

        String operationType = "JOB_BULK_IMPORT";
        java.util.Map<String, Object> payloadMap = java.util.Map.of(
                "fileName", file != null ? file.getOriginalFilename() : "unknown",
                "fileSize", file != null ? file.getSize() : 0L,
                "importMode", String.valueOf(importMode),
                "companyId", companyId != null ? companyId : 0L,
                "clientBatchId", clientBatchId != null ? clientBatchId : "",
                "skipDuplicates", skipDuplicates
        );

        if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotencyService != null) {
            var cached = idempotencyService.startOrCheckOperation(idempotencyKey, operationType, actor, payloadMap);
            if (cached.isPresent()) {
                try {
                    BulkJobImportResultDto cachedResult = getObjectMapper().readValue(cached.get().getResponsePayload(), BulkJobImportResultDto.class);
                    return ResponseEntity.status(cached.get().getStatusCode() != null ? cached.get().getStatusCode() : HttpStatus.CREATED.value())
                            .body(ApiResponse.success("Bulk job import processed", cachedResult));
                } catch (Exception ex) {
                    log.warn("Could not deserialize cached BulkJobImportResultDto for key '{}'", idempotencyKey, ex);
                }
            }
        }

        BulkJobImportResultDto result;
        try {
            result = bulkJobService.processImport(file, request, companyId, userId, actor, email);
        } catch (RuntimeException ex) {
            if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotencyService != null) {
                idempotencyService.failOperation(idempotencyKey, operationType, actor, ex.getMessage());
            }
            throw ex;
        }

        if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotencyService != null) {
            try {
                idempotencyService.completeOperation(idempotencyKey, operationType, actor, result,
                        HttpStatus.CREATED.value(), result != null ? result.getBatchReference() : null);
            } catch (RuntimeException ex) {
                log.error("Could not record completed idempotency for bulk import", ex);
            }
        }

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Bulk job import processed", result));
    }

    /**
     * Retrieve status and row results of an import batch.
     */
    @GetMapping("/batches/{batchReference}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<BulkJobImportResultDto>> getBatchStatus(
            @PathVariable String batchReference,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        if (companyId != null && jobAuthorizationService != null) {
            jobAuthorizationService.enforceCompanyAccess(companyId, userPrincipal, "VIEW_JOBS");
        }

        Long userId = (companyId == null && userPrincipal != null) ? userPrincipal.getId() : null;
        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";

        BulkJobImportResultDto result = bulkJobService.getBatchStatus(batchReference, companyId, userId, actor);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Download CSV report of failed and duplicate rows for an import batch.
     */
    @GetMapping("/batches/{batchReference}/errors-csv")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> downloadRowErrorsCsv(
            @PathVariable String batchReference,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        if (companyId != null && jobAuthorizationService != null) {
            jobAuthorizationService.enforceCompanyAccess(companyId, userPrincipal, "VIEW_JOBS");
        }

        Long userId = (companyId == null && userPrincipal != null) ? userPrincipal.getId() : null;
        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";

        byte[] csv = bulkJobService.exportRowErrorsCsv(batchReference, companyId, userId, actor);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + batchReference + "_errors.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    /**
     * Filtered, authorized, CSV formula-injection-safe export of jobs.
     */
    @GetMapping("/export")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> exportJobsCsv(
            @RequestParam(value = "companyId", required = false) Long companyId,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "department", required = false) String department,
            @RequestParam(value = "location", required = false) String location,
            @RequestParam(value = "employmentType", required = false) String employmentType,
            @RequestParam(value = "searchTerm", required = false) String searchTerm,
            @RequestParam(value = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(value = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        if (companyId != null && jobAuthorizationService != null) {
            jobAuthorizationService.enforceCompanyAccess(companyId, userPrincipal, "VIEW_JOBS");
        }

        Long userId = (companyId == null && userPrincipal != null) ? userPrincipal.getId() : null;
        String actor = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        String email = userPrincipal != null ? userPrincipal.getEmail() : actor;

        BulkJobExportRequest request = BulkJobExportRequest.builder()
                .companyId(companyId)
                .status(status)
                .department(department)
                .location(location)
                .employmentType(employmentType)
                .searchTerm(searchTerm)
                .from(from)
                .to(to)
                .format("CSV")
                .build();

        byte[] csv = bulkJobService.exportJobsCsv(request, companyId, userId, actor, email);
        String filename = "jobs_export_" + LocalDate.now() + ".csv";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }
}
