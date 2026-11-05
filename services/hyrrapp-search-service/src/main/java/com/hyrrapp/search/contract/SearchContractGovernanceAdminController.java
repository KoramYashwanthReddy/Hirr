package com.hyrrapp.search.contract;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Privileged administrative controller for HUSP search API and event contract governance.
 * Restricted strictly to platform administrators (ROLE_ADMIN, ROLE_SUPERADMIN, ROLE_SUPER_ADMIN).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/admin/contracts")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
public class SearchContractGovernanceAdminController {

    private final SearchContractCompatibilityService compatibilityService;

    /**
     * Retrieves the comprehensive inventory of all active HUSP search API and event contracts.
     */
    @GetMapping("/inventory")
    public ResponseEntity<ApiResponse<SearchContractInventory>> getInventory() {
        log.info("Fetching HUSP search API and event contract inventory");
        SearchContractInventory inventory = compatibilityService.getContractInventory();
        return ResponseEntity.ok(ApiResponse.success("Contract inventory retrieved successfully", inventory));
    }

    /**
     * Evaluates the compatibility classification of a proposed contract change.
     */
    @PostMapping("/evaluate-change")
    public ResponseEntity<ApiResponse<SearchContractCompatibilityLevel>> evaluateChange(
            @RequestBody EvaluateContractChangeRequest request
    ) {
        log.info("Evaluating contract change compatibility: {}", request);
        SearchContractCompatibilityLevel level = compatibilityService.evaluateChange(request);
        return ResponseEntity.ok(ApiResponse.success("Contract change evaluated successfully", level));
    }
}

