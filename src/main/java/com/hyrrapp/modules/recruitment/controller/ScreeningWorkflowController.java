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
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.recruitment.dto.CandidateScreeningEvaluationResultDto;
import com.hyrrapp.modules.recruitment.dto.ScreeningAssessmentDto;
import com.hyrrapp.modules.recruitment.dto.ScreeningAssessmentSubmitRequest;
import com.hyrrapp.modules.recruitment.dto.ScreeningCriteriaDto;
import com.hyrrapp.modules.recruitment.enums.ScreeningAssessmentStatus;
import com.hyrrapp.modules.recruitment.service.ScreeningWorkflowService;
import com.hyrrapp.modules.superadmin.entity.Company;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/recruitment/screening", "/api/v1/recruitment/screening", "/api/recruiter/screening"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequireRecruitmentEntitlement("ADVANCED_SCREENING")
@RequiredArgsConstructor
public class ScreeningWorkflowController {

    private final ScreeningWorkflowService screeningWorkflowService;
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
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
            if (!memberships.isEmpty() && memberships.get(0).getCompany() != null) {
                return memberships.get(0).getCompany().getId();
            }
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

    @PostMapping("/jobs/{jobId}/criteria")
    public ResponseEntity<ApiResponse<ScreeningCriteriaDto>> configureCriteria(
            @PathVariable Long jobId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody ScreeningCriteriaDto dto,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        ScreeningCriteriaDto result = screeningWorkflowService.configureScreeningCriteria(
                targetCompanyId, jobId, dto, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Screening criteria configured successfully", result));
    }

    @GetMapping("/jobs/{jobId}/criteria")
    public ResponseEntity<ApiResponse<ScreeningCriteriaDto>> getActiveCriteria(
            @PathVariable Long jobId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        ScreeningCriteriaDto result = screeningWorkflowService.getActiveCriteriaForJob(targetCompanyId, jobId);
        return ResponseEntity.ok(ApiResponse.success("Active screening criteria retrieved successfully", result));
    }

    @GetMapping("/jobs/{jobId}/criteria/versions")
    public ResponseEntity<ApiResponse<List<ScreeningCriteriaDto>>> getCriteriaVersions(
            @PathVariable Long jobId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        List<ScreeningCriteriaDto> result = screeningWorkflowService.getCriteriaVersionsForJob(targetCompanyId, jobId);
        return ResponseEntity.ok(ApiResponse.success("Screening criteria versions retrieved successfully", result));
    }

    @PostMapping({"/submit", "/assessments"})
    public ResponseEntity<ApiResponse<ScreeningAssessmentDto>> submitAssessment(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody ScreeningAssessmentSubmitRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        ScreeningAssessmentDto result = screeningWorkflowService.submitAssessment(
                targetCompanyId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Screening assessment submitted successfully", result));
    }

    @GetMapping("/applications/{applicationId}")
    public ResponseEntity<ApiResponse<ScreeningAssessmentDto>> getAssessmentByApplication(
            @PathVariable Long applicationId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        ScreeningAssessmentDto result = screeningWorkflowService.getAssessmentByApplication(targetCompanyId, applicationId);
        return ResponseEntity.ok(ApiResponse.success("Screening assessment retrieved successfully", result));
    }

    @PostMapping({"/applications/{applicationId}/evaluate", "/evaluate/{applicationId}"})
    public ResponseEntity<ApiResponse<CandidateScreeningEvaluationResultDto>> evaluateApplication(
            @PathVariable Long applicationId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        CandidateScreeningEvaluationResultDto result = screeningWorkflowService.evaluateApplication(
                targetCompanyId, applicationId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application qualification evaluated successfully", result));
    }

    @GetMapping({"", "/queue"})
    public ResponseEntity<ApiResponse<PageResponse<ScreeningAssessmentDto>>> getScreeningQueue(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) ScreeningAssessmentStatus status,
            @RequestParam(required = false) Long reviewerId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<ScreeningAssessmentDto> result = screeningWorkflowService.getScreeningQueue(
                targetCompanyId, status, reviewerId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Screening queue retrieved successfully", result));
    }
}
