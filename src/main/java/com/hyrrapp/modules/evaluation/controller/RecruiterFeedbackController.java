package com.hyrrapp.modules.evaluation.controller;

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
import com.hyrrapp.modules.evaluation.dto.ConsolidatedApplicationEvaluationDto;
import com.hyrrapp.modules.evaluation.dto.RecruiterFeedbackDashboardResponse;
import com.hyrrapp.modules.evaluation.dto.RecruiterFeedbackItemDto;
import com.hyrrapp.modules.evaluation.service.InterviewFeedbackTrackingService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/recruiter/feedback", "/api/v1/recruiter/feedback"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class RecruiterFeedbackController {

    private final InterviewFeedbackTrackingService feedbackTrackingService;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyRepository companyRepository;

    @GetMapping
    public ResponseEntity<ApiResponse<RecruiterFeedbackDashboardResponse>> getFeedbackDashboard(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long resolvedCompanyId = resolveCompanyId(principal, companyId);
        RecruiterFeedbackDashboardResponse response = feedbackTrackingService.getFeedbackDashboard(
                resolvedCompanyId, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview feedback dashboard retrieved successfully", response));
    }

    @PostMapping("/{interviewId}/remind")
    public ResponseEntity<ApiResponse<RecruiterFeedbackItemDto>> sendReminder(
            @PathVariable Long interviewId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long resolvedCompanyId = resolveCompanyId(principal, companyId);
        RecruiterFeedbackItemDto response = feedbackTrackingService.sendInterviewerReminder(
                resolvedCompanyId, interviewId, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interviewer reminder sent successfully", response));
    }

    @GetMapping("/applications/{applicationId}/consolidated")
    public ResponseEntity<ApiResponse<ConsolidatedApplicationEvaluationDto>> getConsolidatedEvaluation(
            @PathVariable Long applicationId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long resolvedCompanyId = resolveCompanyId(principal, companyId);
        ConsolidatedApplicationEvaluationDto response = feedbackTrackingService.getConsolidatedEvaluationForApplication(
                resolvedCompanyId, applicationId, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Consolidated application evaluation retrieved successfully", response));
    }

    private Long resolveCompanyId(UserPrincipal userPrincipal, Long explicitCompanyId) {
        if (userPrincipal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        User user = userRepository.findByEmail(userPrincipal.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));

        if (user.getRole() == Role.USER) {
            throw new UnauthorizedException("Access denied: candidate accounts cannot view or track interviewer feedback");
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
}

