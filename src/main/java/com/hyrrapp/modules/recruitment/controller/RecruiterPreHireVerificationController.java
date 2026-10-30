package com.hyrrapp.modules.recruitment.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.service.PreHireVerificationAndConfirmationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/recruitment/pre-hire", "/api/v1/recruitment/pre-hire"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class RecruiterPreHireVerificationController {

    private final PreHireVerificationAndConfirmationService preHireService;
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
            throw new UnauthorizedException("Access denied: candidate accounts cannot manage pre-hire verification");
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

    @PostMapping("/workflows")
    public ResponseEntity<ApiResponse<PreHireWorkflowDto>> createWorkflow(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody PreHireWorkflowCreateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        PreHireWorkflowDto response = preHireService.createPreHireWorkflow(resolvedCompanyId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Pre-hire verification workflow initiated successfully", response));
    }

    @GetMapping("/workflows/{id}")
    public ResponseEntity<ApiResponse<PreHireWorkflowDto>> getWorkflowById(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        PreHireWorkflowDto response = preHireService.getWorkflowById(resolvedCompanyId, id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Pre-hire workflow retrieved", response));
    }

    @GetMapping("/workflows/application/{applicationId}")
    public ResponseEntity<ApiResponse<PreHireWorkflowDto>> getWorkflowByApplicationId(
            @PathVariable Long applicationId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        PreHireWorkflowDto response = preHireService.getWorkflowByApplicationId(resolvedCompanyId, applicationId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Pre-hire workflow for application retrieved", response));
    }

    @PostMapping("/cases/{caseId}/review")
    public ResponseEntity<ApiResponse<PreHireVerificationCaseDto>> reviewCase(
            @PathVariable Long caseId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody VerificationCaseReviewRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        PreHireVerificationCaseDto response = preHireService.reviewVerificationCase(resolvedCompanyId, caseId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Verification case reviewed successfully", response));
    }

    @PostMapping("/cases/{caseId}/waive")
    public ResponseEntity<ApiResponse<PreHireVerificationCaseDto>> waiveCase(
            @PathVariable Long caseId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody VerificationCaseWaiverRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        PreHireVerificationCaseDto response = preHireService.waiveVerificationCase(resolvedCompanyId, caseId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Verification case waived successfully", response));
    }

    @GetMapping("/workflows/{id}/readiness")
    public ResponseEntity<ApiResponse<PreHireReadinessEvaluationDto>> evaluateReadiness(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        PreHireReadinessEvaluationDto response = preHireService.evaluateReadiness(resolvedCompanyId, id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Pre-hire readiness evaluated", response));
    }

    @PostMapping("/workflows/{id}/confirm-hiring")
    public ResponseEntity<ApiResponse<FinalHiringConfirmationDto>> confirmFinalHiring(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @RequestBody(required = false) FinalHiringConfirmationRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        FinalHiringConfirmationDto response = preHireService.confirmFinalHiring(resolvedCompanyId, id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Final hiring confirmed successfully", response));
    }
}

