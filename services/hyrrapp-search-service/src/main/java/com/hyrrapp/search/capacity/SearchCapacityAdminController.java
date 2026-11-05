package com.hyrrapp.search.capacity;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative controller for HUSP search capacity telemetry and scaling evaluation.
 * Restricted strictly to platform administrators (ROLE_ADMIN, ROLE_SUPERADMIN, ROLE_SUPER_ADMIN).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/admin/capacity")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
public class SearchCapacityAdminController {

    private final SearchCapacityService capacityService;

    /**
     * Conducts a real-time capacity assessment of the local search application pod.
     */
    @GetMapping("/report")
    public ResponseEntity<ApiResponse<SearchCapacityAssessmentReport>> getCapacityReport() {
        log.info("Generating HUSP search capacity assessment report");
        SearchCapacityAssessmentReport report = capacityService.assessCapacity();
        return ResponseEntity.ok(ApiResponse.success("Capacity assessment report generated successfully", report));
    }

    /**
     * Retrieves the operational capacity and scaling thresholds.
     */
    @GetMapping("/thresholds")
    public ResponseEntity<ApiResponse<SearchCapacityThresholds>> getThresholds() {
        log.info("Retrieving HUSP search capacity thresholds");
        SearchCapacityThresholds thresholds = capacityService.getThresholds();
        return ResponseEntity.ok(ApiResponse.success("Capacity thresholds retrieved successfully", thresholds));
    }
}

