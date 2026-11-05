package com.hyrrapp.modules.recruitment.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.enforcement.annotation.RequireRecruitmentEntitlement;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.enums.ApprovalStatus;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionStatus;
import com.hyrrapp.modules.recruitment.service.HiringCollaborationService;
import com.hyrrapp.modules.recruitment.service.HiringDecisionEngine;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/recruitment/decisions", "/api/v1/recruitment/decisions"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequireRecruitmentEntitlement("HIRING_DECISION_WORKFLOW")
@RequiredArgsConstructor
public class HiringCollaborationController {

    private final HiringCollaborationService hiringCollaborationService;
    private final HiringDecisionEngine hiringDecisionEngine;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyRepository companyRepository;

    private Long resolveUserCompanyId(UserPrincipal userPrincipal, Long explicitCompanyId) {
        if (userPrincipal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        User user = userRepository.findByEmail(userPrincipal.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));

        if (user.getRole() == Role.USER) {
            throw new UnauthorizedException("Access denied: candidate accounts cannot view or perform hiring decisions");
        }

        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            if (explicitCompanyId != null) return explicitCompanyId;
            return companyRepository.findAll().stream().map(Company::getId).findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("No company found"));
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();

        if (memberships.isEmpty()) {
            throw new UnauthorizedException("Access denied: no active company membership found");
        }
        if (explicitCompanyId != null) {
            boolean belongs = memberships.stream()
                    .anyMatch(m -> m.getCompany() != null && m.getCompany().getId().equals(explicitCompanyId));
            if (!belongs) {
                throw new UnauthorizedException("Access denied: you do not have membership in company " + explicitCompanyId);
            }
            return explicitCompanyId;
        }

        return memberships.get(0).getCompany().getId();
    }

    @GetMapping("/eligibility")
    public ResponseEntity<ApiResponse<DecisionEligibilityResponse>> evaluateEligibility(
            @RequestParam Long applicationId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        DecisionEligibilityResponse response = hiringDecisionEngine.evaluateEligibility(
                targetCompanyId, applicationId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Hiring decision eligibility evaluated successfully", response));
    }

    @PostMapping("/draft")
    public ResponseEntity<ApiResponse<HiringDecisionDto>> saveDraft(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody HiringDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        HiringDecisionDto result = hiringDecisionEngine.saveDraft(
                targetCompanyId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Hiring decision draft saved successfully", result));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<HiringDecisionDto>> recordDecision(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody HiringDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        HiringDecisionDto result = hiringDecisionEngine.submitDecision(
                targetCompanyId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Hiring decision recorded successfully", result));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<HiringDecisionDto>> approveDecision(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody HiringApprovalRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        HiringDecisionDto result = hiringDecisionEngine.approveDecision(
                targetCompanyId, id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Hiring decision approval evaluated successfully", result));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<HiringDecisionDto>> rejectDecision(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        String reason = body != null ? body.get("reason") : "Decision request rejected by reviewer";
        HiringDecisionDto result = hiringDecisionEngine.rejectDecisionRequest(
                targetCompanyId, id, reason, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Hiring decision request rejected successfully", result));
    }

    @PostMapping("/{id}/return")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<HiringDecisionDto>> returnForRevision(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        String reason = body != null ? body.get("reason") : null;
        HiringDecisionDto result = hiringDecisionEngine.returnForRevision(
                targetCompanyId, id, reason, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Hiring decision returned for revision successfully", result));
    }

    @PostMapping("/{id}/supersede")
    public ResponseEntity<ApiResponse<HiringDecisionDto>> supersedeDecision(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody HiringDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        HiringDecisionDto result = hiringDecisionEngine.supersedeDecision(
                targetCompanyId, id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Hiring decision superseded successfully", result));
    }

    @PostMapping("/{id}/override")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<HiringDecisionDto>> overrideDecision(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody HiringDecisionOverrideRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        HiringDecisionDto result = hiringDecisionEngine.overrideDecision(
                targetCompanyId, id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Hiring decision override applied successfully", result));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<HiringDecisionDto>> getDecisionById(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        HiringDecisionDto result = hiringDecisionEngine.getDecisionById(targetCompanyId, id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Hiring decision retrieved successfully", result));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<ApiResponse<List<HiringDecisionActionDto>>> getDecisionHistory(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        List<HiringDecisionActionDto> history = hiringDecisionEngine.getDecisionHistory(
                targetCompanyId, id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Hiring decision history retrieved successfully", history));
    }

    @GetMapping("/pending")
    public ResponseEntity<ApiResponse<PageResponse<HiringDecisionDto>>> getPendingApprovals(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<HiringDecisionDto> result = hiringDecisionEngine.getPendingApprovals(
                targetCompanyId, pageable, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Pending hiring decisions retrieved successfully", result));
    }

    @GetMapping("/applications/{applicationId}")
    public ResponseEntity<ApiResponse<HiringDecisionDto>> getDecisionByApplication(
            @PathVariable Long applicationId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        HiringDecisionDto result = hiringDecisionEngine.getActiveDecisionForApplication(
                targetCompanyId, applicationId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Hiring decision retrieved successfully", result));
    }

    @GetMapping("/offer-eligibility/{applicationId}")
    public ResponseEntity<ApiResponse<OfferEligibilityResponse>> getOfferEligibility(
            @PathVariable Long applicationId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        OfferEligibilityResponse response = hiringDecisionEngine.getOfferEligibility(
                targetCompanyId, applicationId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Offer eligibility evaluated successfully", response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<HiringDecisionDto>>> getDecisions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) HiringDecisionStatus decision,
            @RequestParam(required = false) ApprovalStatus approvalStatus,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<HiringDecisionDto> result = hiringCollaborationService.getDecisions(
                targetCompanyId, decision, approvalStatus, pageable);
        return ResponseEntity.ok(ApiResponse.success("Hiring decisions retrieved successfully", result));
    }
}
