package com.hyrrapp.common.contract.iam;

import com.hyrrapp.common.api.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/v1/support/iam-contracts")
@RequiredArgsConstructor
public class CanonicalContractController {
    private final CanonicalContractValidationService validationService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
    public ResponseEntity<ApiResponse<CanonicalContractDtos.Catalog>> catalog() {
        return ResponseEntity.ok(ApiResponse.success("Canonical IAM contract catalog retrieved",
                new CanonicalContractDtos.Catalog("Module 04", "IMPLEMENTED_UNVERIFIED", CanonicalSecurityContracts.CURRENT_VERSION,
                        List.of("IdentityRef", "Principal", "TenantRef", "MembershipRef", "RoleRef", "PermissionRef", "ScopeRef", "ResourceRef", "AuthorizationRequest", "AuthorizationDecision", "SecurityContext"),
                        List.of("Only 1.x compatible contracts may be adapted", "Legacy identifiers never override verified identity", "Unsupported versions fail closed"),
                        List.of("No token issuance", "No role assignment", "No effective permission engine", "No authorization migration"))));
    }

    @GetMapping("/vocabulary")
    @PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
    public ResponseEntity<ApiResponse<CanonicalContractDtos.Vocabulary>> vocabulary() {
        return ResponseEntity.ok(ApiResponse.success("Canonical IAM vocabulary retrieved",
                new CanonicalContractDtos.Vocabulary(CanonicalSecurityContracts.CURRENT_VERSION,
                        enumNames(CanonicalSecurityContracts.IdentityType.values()), enumNames(CanonicalSecurityContracts.IdentityStatus.values()),
                        enumNames(CanonicalSecurityContracts.ContextType.values()), enumNames(CanonicalSecurityContracts.TrustLevel.values()),
                        enumNames(CanonicalSecurityContracts.DecisionOutcome.values()), List.of("Client input never establishes trusted identity", "Tenant context requires verification", "ALLOW requires an existing authority reference", "Entitlement does not replace authorization"))));
    }

    @PostMapping("/validate")
    @PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
    public ResponseEntity<ApiResponse<CanonicalSecurityContracts.ValidationResult>> validate(
            @Valid @RequestBody CanonicalContractDtos.ValidationRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Canonical IAM contract validation completed", validationService.validate(request)));
    }

    private List<String> enumNames(Enum<?>[] values) { return Arrays.stream(values).map(Enum::name).toList(); }
}
