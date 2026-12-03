package com.hyrrapp.common.iam.company;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.hyrrapp.common.iam.company.IamCompanyModels.*;

@RestController
@RequestMapping("/api/v1/iam/company")
@RequiredArgsConstructor
public class IamCompanyController {

    private final IamCompanyAccessService accessService;
    private final IamCompanyCustomRoleService customRoleService;
    private final IamCompanyOrgGovernanceService orgService;

    @GetMapping("/authorized-companies")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<AuthorizedCompanySummary>>> authorizedCompanies(
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Authorized companies retrieved",
                accessService.listAuthorizedCompanies(actor)
        ));
    }

    @GetMapping("/{tenantId}/dashboard")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyAccessDashboard>> dashboard(
            @PathVariable Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Company access governance dashboard retrieved",
                accessService.getDashboard(tenantId, actor)
        ));
    }

    @GetMapping("/{tenantId}/members")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<CompanyMemberItem>>> listMembers(
            @PathVariable Long tenantId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) CompanyMemberStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Company members retrieved",
                accessService.listMembers(tenantId, search, status, page, size, actor)
        ));
    }

    @PostMapping("/{tenantId}/members/lifecycle-requests")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyGovernanceRequestItem>> submitMembershipLifecycleRequest(
            @PathVariable Long tenantId,
            @Valid @RequestBody MembershipLifecyclePayload payload,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Membership lifecycle governance request submitted",
                accessService.submitMembershipLifecycleRequest(tenantId, payload, actor)
        ));
    }

    @PostMapping("/{tenantId}/ownership-transfer-requests")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyGovernanceRequestItem>> submitOwnershipTransferRequest(
            @PathVariable Long tenantId,
            @Valid @RequestBody OwnershipTransferPayload payload,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Company ownership transfer governance request submitted",
                accessService.submitOwnershipTransferRequest(tenantId, payload, actor)
        ));
    }

    @GetMapping("/{tenantId}/custom-roles")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CompanyCustomRoleItem>>> listCustomRoles(
            @PathVariable Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Company custom roles retrieved",
                customRoleService.listCompanyRoles(tenantId, actor)
        ));
    }

    @PostMapping("/{tenantId}/custom-roles/requests")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyGovernanceRequestItem>> submitCustomRoleRequest(
            @PathVariable Long tenantId,
            @RequestParam CompanyRequestKind kind,
            @Valid @RequestBody CustomRoleRequestPayload payload,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Company custom role governance request submitted",
                customRoleService.submitCustomRoleRequest(tenantId, kind, payload, actor)
        ));
    }

    @GetMapping("/{tenantId}/org-units")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<OrgUnitItem>>> listOrgUnits(
            @PathVariable Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Organizational units retrieved",
                orgService.listOrgUnits(tenantId, actor)
        ));
    }

    @PostMapping("/{tenantId}/org-units")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<OrgUnitItem>> createOrgUnit(
            @PathVariable Long tenantId,
            @Valid @RequestBody CreateOrgUnitPayload payload,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Organizational unit created",
                orgService.createOrgUnit(tenantId, payload, actor)
        ));
    }

    @PostMapping("/{tenantId}/org-units/{unitId}/reparent")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<OrgUnitItem>> reparentOrgUnit(
            @PathVariable Long tenantId,
            @PathVariable long unitId,
            @RequestParam(required = false) Long parentUnitId,
            @RequestParam String correlationId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Organizational unit reparented",
                orgService.reparentOrgUnit(tenantId, unitId, parentUnitId, correlationId, actor)
        ));
    }

    @GetMapping("/{tenantId}/org-units/{unitId}/members")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<OrgUnitMemberItem>>> listOrgUnitMembers(
            @PathVariable Long tenantId,
            @PathVariable long unitId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Organizational unit members retrieved",
                orgService.listUnitMembers(tenantId, unitId, actor)
        ));
    }

    @PostMapping("/{tenantId}/org-units/{unitId}/members")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<OrgUnitMemberItem>> assignOrgMember(
            @PathVariable Long tenantId,
            @PathVariable long unitId,
            @Valid @RequestBody AssignOrgMemberPayload payload,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Organizational member assigned",
                orgService.assignMember(tenantId, unitId, payload, actor)
        ));
    }

    @PostMapping("/{tenantId}/org-units/transfer")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<OrgUnitMemberItem>> transferOrgMember(
            @PathVariable Long tenantId,
            @Valid @RequestBody TransferOrgMemberPayload payload,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Organizational member transferred",
                orgService.transferMember(tenantId, payload, actor)
        ));
    }

    @GetMapping("/{tenantId}/org-units/compare")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<OrgComparisonResponse>> compareOrgUnits(
            @PathVariable Long tenantId,
            @RequestParam long leftUnitId,
            @RequestParam long rightUnitId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Organizational units compared",
                orgService.compareOrgUnits(tenantId, leftUnitId, rightUnitId, actor)
        ));
    }

    @GetMapping("/{tenantId}/requests")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<CompanyGovernanceRequestItem>>> listRequests(
            @PathVariable Long tenantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Company governance requests retrieved",
                accessService.listGovernanceRequests(tenantId, page, size, actor)
        ));
    }

    @PostMapping("/{tenantId}/requests/{requestId}/decision")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyGovernanceRequestItem>> decideRequest(
            @PathVariable Long tenantId,
            @PathVariable long requestId,
            @Valid @RequestBody CompanyDecisionPayload payload,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Company governance decision recorded",
                accessService.decideGovernanceRequest(tenantId, requestId, payload, actor)
        ));
    }

    @PostMapping("/{tenantId}/requests/{requestId}/execute")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyGovernanceRequestItem>> executeRequest(
            @PathVariable Long tenantId,
            @PathVariable long requestId,
            @Valid @RequestBody CompanyExecutePayload payload,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Company governance execution processed",
                accessService.executeGovernanceRequest(tenantId, requestId, payload, actor)
        ));
    }
}
