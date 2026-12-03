package com.hyrrapp.modules.billing.organization;

import com.hyrrapp.modules.billing.organization.dto.OrganizationBillingOverviewDto;
import com.hyrrapp.modules.billing.organization.dto.ResolveDiagnosticIssueRequest;
import com.hyrrapp.modules.billing.organization.dto.SuperAdminOrganizationDirectoryItemDto;
import com.hyrrapp.modules.billing.organization.dto.TenantDiagnosticsResultDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/v1/billing/admin/organizations", "/api/super-admin/billing/organizations"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class SuperAdminOrganizationBillingController {

    private final OrganizationBillingService organizationBillingService;

    @GetMapping("/directory")
    public ResponseEntity<Page<SuperAdminOrganizationDirectoryItemDto>> getDirectory(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("id").descending());
        return ResponseEntity.ok(organizationBillingService.getSuperAdminOrganizationDirectory(search, status, pageable));
    }

    @GetMapping("/{companyId}/details")
    public ResponseEntity<OrganizationBillingOverviewDto> getCompanyDetails(
            @PathVariable Long companyId
    ) {
        return ResponseEntity.ok(organizationBillingService.getSuperAdminOrganizationDetails(companyId));
    }

    @PostMapping("/diagnostics/run")
    public ResponseEntity<TenantDiagnosticsResultDto> runDiagnostics(
            Authentication auth
    ) {
        return ResponseEntity.ok(organizationBillingService.runOwnershipDiagnostics(auth));
    }

    @GetMapping("/diagnostics")
    public ResponseEntity<TenantDiagnosticsResultDto> getDiagnostics(
            Authentication auth
    ) {
        return ResponseEntity.ok(organizationBillingService.runOwnershipDiagnostics(auth));
    }

    @PostMapping("/diagnostics/{issueId}/resolve")
    public ResponseEntity<TenantDiagnosticsLogEntity> resolveIssue(
            @PathVariable Long issueId,
            @Valid @RequestBody(required = false) ResolveDiagnosticIssueRequest request,
            Authentication auth
    ) {
        return ResponseEntity.ok(organizationBillingService.resolveDiagnosticIssue(issueId, request, auth));
    }
}
