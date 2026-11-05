package com.hyrrapp.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.dto.ReindexRequest;
import com.hyrrapp.search.dto.ReindexResponse;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.privacy.SearchDataDeletionService;
import com.hyrrapp.search.privacy.TenantPurgeOutcome;
import com.hyrrapp.search.privacy.UserPurgeOutcome;
import com.hyrrapp.search.service.SearchIndexingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/internal/v1/search")
@PreAuthorize("hasRole('INTERNAL_SERVICE')")
@RequiredArgsConstructor
public class InternalSearchController {

    private final SearchIndexingService indexingService;
    private final SearchDataDeletionService deletionService;

    @PostMapping("/reindex")
    public ResponseEntity<ApiResponse<ReindexResponse>> triggerReindex(
            @RequestBody(required = false) ReindexRequest request
    ) {
        String entityType = (request != null && request.getEntityType() != null) ? request.getEntityType() : "ALL";
        ReindexResponse response = indexingService.reindexAll(entityType);
        return ResponseEntity.ok(ApiResponse.success("Reindex execution completed", response));
    }

    @PostMapping("/index/job")
    public ResponseEntity<ApiResponse<Void>> indexJob(@RequestBody JobSearchProjection job) {
        indexingService.indexJob(job);
        return ResponseEntity.ok(ApiResponse.success("Job projection indexed successfully", null));
    }

    @DeleteMapping("/index/job/{jobId}")
    public ResponseEntity<ApiResponse<Void>> deleteJob(@PathVariable Long jobId) {
        indexingService.deleteJob(jobId);
        return ResponseEntity.ok(ApiResponse.success("Job projection removed from search", null));
    }

    @PostMapping("/index/company")
    public ResponseEntity<ApiResponse<Void>> indexCompany(@RequestBody CompanySearchProjection company) {
        indexingService.indexCompany(company);
        return ResponseEntity.ok(ApiResponse.success("Company projection indexed successfully", null));
    }

    @DeleteMapping("/index/company/{companyId}")
    public ResponseEntity<ApiResponse<Void>> deleteCompany(@PathVariable Long companyId) {
        indexingService.deleteCompany(companyId);
        return ResponseEntity.ok(ApiResponse.success("Company projection removed from search", null));
    }

    @PostMapping("/index/candidate")
    public ResponseEntity<ApiResponse<Void>> indexCandidate(@RequestBody CandidateSearchProjection candidate) {
        indexingService.indexCandidate(candidate);
        return ResponseEntity.ok(ApiResponse.success("Candidate projection indexed successfully", null));
    }

    @DeleteMapping("/index/candidate/{candidateId}")
    public ResponseEntity<ApiResponse<Void>> deleteCandidate(@PathVariable Long candidateId) {
        indexingService.deleteCandidate(candidateId);
        return ResponseEntity.ok(ApiResponse.success("Candidate projection removed from search", null));
    }

    @PostMapping("/events")
    public ResponseEntity<ApiResponse<Boolean>> handleEvent(@RequestBody Map<String, String> eventData) {
        String eventId = eventData.get("eventId");
        String eventType = eventData.get("eventType");
        String aggregateId = eventData.get("aggregateId");
        String payload = eventData.get("payload");

        boolean processed = indexingService.processInboxEvent(eventId, eventType, aggregateId, payload);
        return ResponseEntity.ok(ApiResponse.success(processed ? "Event processed" : "Event skipped/failed", processed));
    }

    @PostMapping("/privacy/purge/user/{userId}")
    public ResponseEntity<ApiResponse<UserPurgeOutcome>> purgeUserData(
            @PathVariable Long userId,
            @RequestParam(required = false, defaultValue = "INTERNAL_USER_PURGE") String reason) {
        UserPurgeOutcome outcome = deletionService.purgeUserData(userId, reason);
        return ResponseEntity.ok(ApiResponse.success("User privacy data purged", outcome));
    }

    @PostMapping("/privacy/purge/tenant/{tenantId}")
    public ResponseEntity<ApiResponse<TenantPurgeOutcome>> purgeTenantData(
            @PathVariable Long tenantId,
            @RequestParam(required = false, defaultValue = "INTERNAL_TENANT_PURGE") String reason) {
        TenantPurgeOutcome outcome = deletionService.purgeTenantData(tenantId, reason);
        return ResponseEntity.ok(ApiResponse.success("Tenant search data purged", outcome));
    }
}
