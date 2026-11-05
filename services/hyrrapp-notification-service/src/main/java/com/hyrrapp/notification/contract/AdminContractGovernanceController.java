package com.hyrrapp.notification.contract;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Module 41: Administrative Controller for API and Event Contract Governance.
 * Exposes contract catalog inspection, deprecation tracking, and compatibility metadata.
 */
@Slf4j
@RestController
@RequestMapping({"/api/admin/observability/contracts", "/api/v1/admin/observability/contracts"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'INTERNAL_SERVICE')")
public class AdminContractGovernanceController {

    private final NotificationContractRegistry contractRegistry;

    @GetMapping
    public ResponseEntity<ApiResponse<List<ContractMetadata>>> getAllContracts(
            @RequestParam(required = false) ContractLifecycleState state
    ) {
        List<ContractMetadata> contracts = (state != null)
                ? contractRegistry.getContractsByState(state)
                : contractRegistry.getAllContracts();

        return ResponseEntity.ok(ApiResponse.success("Contracts retrieved successfully", contracts));
    }

    @GetMapping("/deprecated")
    public ResponseEntity<ApiResponse<List<ContractMetadata>>> getDeprecatedContracts() {
        List<ContractMetadata> deprecated = contractRegistry.getDeprecatedContracts();
        return ResponseEntity.ok(ApiResponse.success("Deprecated contracts retrieved successfully", deprecated));
    }

    @GetMapping("/{contractId}")
    public ResponseEntity<ApiResponse<ContractMetadata>> getContractById(@PathVariable String contractId) {
        ContractMetadata contract = contractRegistry.getContract(contractId)
                .orElseThrow(() -> new ResourceNotFoundException("Contract", "contractId", contractId));

        return ResponseEntity.ok(ApiResponse.success("Contract details retrieved successfully", contract));
    }
}

