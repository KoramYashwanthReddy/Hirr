package com.hyrrapp.modules.recruitment.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.recruitment.dto.HiringApprovalRequest;
import com.hyrrapp.modules.recruitment.dto.HiringDecisionDto;
import com.hyrrapp.modules.recruitment.dto.HiringDecisionOverrideRequest;
import com.hyrrapp.modules.recruitment.dto.HiringDecisionRequest;
import com.hyrrapp.modules.recruitment.enums.ApprovalStatus;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionStatus;
import com.hyrrapp.modules.recruitment.service.HiringCollaborationService;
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
@RequestMapping({"/api/recruitment/decisions", "/api/v1/recruitment/decisions"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class HiringCollaborationController {

    private final HiringCollaborationService hiringCollaborationService;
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

    @PostMapping
    public ResponseEntity<ApiResponse<HiringDecisionDto>> recordDecision(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody HiringDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        HiringDecisionDto result = hiringCollaborationService.recordDecision(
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
        HiringDecisionDto result = hiringCollaborationService.approveDecision(
                targetCompanyId, id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Hiring decision approval evaluated successfully", result));
    }

    @PostMapping("/{id}/override")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<HiringDecisionDto>> overrideDecision(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody HiringDecisionOverrideRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        HiringDecisionDto result = hiringCollaborationService.overrideDecision(
                targetCompanyId, id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Hiring decision override applied successfully", result));
    }

    @GetMapping("/applications/{applicationId}")
    public ResponseEntity<ApiResponse<HiringDecisionDto>> getDecisionByApplication(
            @PathVariable Long applicationId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        HiringDecisionDto result = hiringCollaborationService.getDecisionByApplication(targetCompanyId, applicationId);
        return ResponseEntity.ok(ApiResponse.success("Hiring decision retrieved successfully", result));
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
