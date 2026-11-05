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
import com.hyrrapp.modules.recruitment.dto.RecruitmentWorkflowActionRequest;
import com.hyrrapp.modules.recruitment.dto.RecruitmentWorkflowExecutionResultDto;
import com.hyrrapp.modules.recruitment.dto.RecruitmentWorkflowRuleDto;
import com.hyrrapp.modules.recruitment.service.RecruitmentWorkflowAutomationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import com.hyrrapp.modules.billing.enforcement.annotation.RequireRecruitmentEntitlement;

@RestController
@RequestMapping({"/api/recruitment/workflow", "/api/v1/recruitment/workflow"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequireRecruitmentEntitlement("APPLICATION_PIPELINE")
@RequiredArgsConstructor
public class RecruitmentWorkflowController {

    private final RecruitmentWorkflowAutomationService workflowAutomationService;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyRepository companyRepository;

    private Long resolveUserCompanyId(UserPrincipal userPrincipal, Long explicitCompanyId) {
        if (userPrincipal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        User user = userRepository.findByEmail(userPrincipal.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));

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

    @GetMapping("/rules")
    public ResponseEntity<ApiResponse<List<RecruitmentWorkflowRuleDto>>> getWorkflowRules(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        List<RecruitmentWorkflowRuleDto> rules = workflowAutomationService.getWorkflowRules(targetCompanyId);
        return ResponseEntity.ok(ApiResponse.success("Recruitment workflow rules retrieved successfully", rules));
    }

    @PostMapping("/applications/{applicationId}/action")
    public ResponseEntity<ApiResponse<RecruitmentWorkflowExecutionResultDto>> executeWorkflowAction(
            @PathVariable Long applicationId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody RecruitmentWorkflowActionRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        request.setApplicationId(applicationId);
        RecruitmentWorkflowExecutionResultDto result = workflowAutomationService.executeWorkflowAction(
                targetCompanyId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Workflow action executed successfully", result));
    }
}

