package com.hyrrapp.modules.recruitment.controller;

import com.hyrrapp.common.api.ApiResponse;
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
import com.hyrrapp.modules.recruitment.service.RecruitmentCommunicationService;
import com.hyrrapp.modules.recruitment.service.RecruitmentTemplateEngine;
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
@RequestMapping({"/api/recruitment/communications", "/api/v1/recruitment/communications", "/api/recruiter/communications"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequireRecruitmentEntitlement("CANDIDATE_RECRUITER_MESSAGING")
@RequiredArgsConstructor
public class RecruiterCommunicationController {

    private final RecruitmentCommunicationService communicationService;
    private final RecruitmentTemplateEngine templateEngine;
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
            throw new UnauthorizedException("Access denied: candidate accounts cannot access recruiter communications");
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

    @PostMapping("/send")
    @RequireRecruitmentEntitlement(value = "CANDIDATE_RECRUITER_MESSAGING", units = 1, autoReserve = true)
    public ResponseEntity<ApiResponse<RecruitmentCommunicationDto>> sendCommunication(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody SendRecruitmentCommunicationRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        RecruitmentCommunicationDto response = communicationService.sendCommunication(resolvedCompanyId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Recruitment communication dispatched successfully", response));
    }

    @GetMapping("/application/{applicationId}")
    public ResponseEntity<ApiResponse<List<RecruitmentCommunicationDto>>> getApplicationCommunications(
            @PathVariable Long applicationId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        List<RecruitmentCommunicationDto> response = communicationService.getApplicationCommunications(resolvedCompanyId, applicationId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application communications retrieved", response));
    }

    @GetMapping("/candidate/{candidateId}")
    public ResponseEntity<ApiResponse<List<RecruitmentCommunicationDto>>> getCandidateCommunications(
            @PathVariable Long candidateId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        List<RecruitmentCommunicationDto> response = communicationService.getCandidateCommunications(resolvedCompanyId, candidateId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Candidate communications retrieved", response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RecruitmentCommunicationDto>> getCommunicationById(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        RecruitmentCommunicationDto response = communicationService.getCommunicationById(resolvedCompanyId, id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Recruitment communication retrieved", response));
    }

    @PostMapping("/{id}/resend")
    @RequireRecruitmentEntitlement(value = "CANDIDATE_RECRUITER_MESSAGING", units = 1, autoReserve = true)
    public ResponseEntity<ApiResponse<RecruitmentCommunicationDto>> resendCommunication(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        RecruitmentCommunicationDto response = communicationService.resendCommunication(resolvedCompanyId, id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Communication resend dispatched successfully", response));
    }

    @GetMapping("/{id}/delivery-attempts")
    public ResponseEntity<ApiResponse<List<RecruitmentCommunicationDeliveryAttemptDto>>> getDeliveryAttempts(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        List<RecruitmentCommunicationDeliveryAttemptDto> response = communicationService.getDeliveryAttempts(resolvedCompanyId, id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Communication delivery attempts retrieved", response));
    }

    @GetMapping("/templates")
    public ResponseEntity<ApiResponse<List<RecruitmentCommunicationTemplateDto>>> getTemplates(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        List<RecruitmentCommunicationTemplateDto> response = templateEngine.getActiveTemplates(resolvedCompanyId);
        return ResponseEntity.ok(ApiResponse.success("Recruitment communication templates retrieved", response));
    }

    @PostMapping("/templates/preview")
    public ResponseEntity<ApiResponse<TemplatePreviewResponse>> previewTemplate(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody TemplatePreviewRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        TemplatePreviewResponse response = templateEngine.previewTemplate(request.getTemplateKey(), resolvedCompanyId, request.getVariables());
        return ResponseEntity.ok(ApiResponse.success("Template preview rendered successfully", response));
    }

    /**
     * Endpoint supporting `/api/recruiter/communications` conversation overview.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<RecruitmentCommunicationDto>>> getRecruiterCommunicationsList(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        List<RecruitmentCommunicationDto> response = communicationService.getCandidateCommunications(resolvedCompanyId, 0L, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Recruiter communications retrieved", response));
    }
}

