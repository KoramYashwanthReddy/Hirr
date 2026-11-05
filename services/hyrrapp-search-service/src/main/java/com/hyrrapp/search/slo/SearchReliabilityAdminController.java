package com.hyrrapp.search.slo;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Collection;
import java.util.List;

/**
 * Privileged administrator controller for HUSP search reliability, SLOs, and incident management (Module 55).
 * <p>
 * Accessible only to authenticated platform administrators (ROLE_ADMIN, ROLE_SUPERADMIN, ROLE_SUPER_ADMIN).
 * Exposes non-sensitive SLO targets, real-time SLI evaluations, error budgets, and incident lifecycle operations.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/admin/reliability")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class SearchReliabilityAdminController {

    private final SearchReliabilityService reliabilityService;

    @GetMapping("/assessment")
    public ResponseEntity<ApiResponse<SearchReliabilityAssessmentReport>> getAssessment() {
        SearchReliabilityAssessmentReport report = reliabilityService.generateAssessmentReport();
        return ResponseEntity.ok(ApiResponse.success("Search reliability assessment report generated successfully", report));
    }

    @GetMapping("/slos")
    public ResponseEntity<ApiResponse<Collection<SearchSloTarget>>> getSloTargets() {
        return ResponseEntity.ok(ApiResponse.success(
                "Proposed Search SLO targets retrieved successfully",
                reliabilityService.getSloTargets().values()
        ));
    }

    @GetMapping("/incidents")
    public ResponseEntity<ApiResponse<List<SearchIncidentRecord>>> getIncidents(
            @RequestParam(name = "activeOnly", defaultValue = "false") boolean activeOnly) {
        List<SearchIncidentRecord> records = activeOnly
                ? reliabilityService.getActiveIncidents()
                : reliabilityService.getAllIncidents();
        return ResponseEntity.ok(ApiResponse.success("Search incident records retrieved successfully", records));
    }

    @PostMapping("/incidents/declare")
    public ResponseEntity<ApiResponse<SearchIncidentRecord>> declareIncident(
            @RequestBody DeclareIncidentRequest request) {
        SearchIncidentRecord incident = reliabilityService.declareIncident(request);
        return ResponseEntity.ok(ApiResponse.success("Operational incident declared successfully", incident));
    }

    @PostMapping("/incidents/evaluate")
    public ResponseEntity<ApiResponse<List<SearchIncidentRecord>>> evaluateAnomalies() {
        List<SearchIncidentRecord> detected = reliabilityService.evaluateAnomalies();
        return ResponseEntity.ok(ApiResponse.success("Incident anomaly evaluation completed", detected));
    }

    @PostMapping("/incidents/{incidentId}/resolve")
    public ResponseEntity<ApiResponse<SearchIncidentRecord>> resolveIncident(
            @PathVariable String incidentId,
            @RequestBody ResolveIncidentRequest request) {
        SearchIncidentRecord resolved = reliabilityService.resolveIncident(incidentId, request);
        return ResponseEntity.ok(ApiResponse.success("Search incident resolved successfully", resolved));
    }
}

