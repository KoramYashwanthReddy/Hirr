package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.DepartmentStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.DepartmentService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/company/departments")
@RequiredArgsConstructor
@Slf4j
public class DepartmentController {

    private final DepartmentService departmentService;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.preference.repository.UserPreferenceRepository userPreferenceRepository;

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<DepartmentResponse>> createDepartment(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody CreateDepartmentRequest request) {

        Long companyId = resolveCompanyId(currentUser);
        requireDepartmentAdministration(currentUser, companyId);
        DepartmentResponse response = departmentService.createDepartment(companyId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Department created successfully", response));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<DepartmentResponse>>> getCompanyDepartments(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam(required = false) DepartmentStatus status) {

        Long companyId = resolveCompanyId(currentUser);
        List<DepartmentResponse> departments = departmentService.getCompanyDepartments(companyId, status);
        return ResponseEntity.ok(ApiResponse.success("Company departments retrieved successfully", departments));
    }

    @GetMapping("/summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<DepartmentSummaryResponse>> getDepartmentSummary(
            @AuthenticationPrincipal UserPrincipal currentUser) {

        Long companyId = resolveCompanyId(currentUser);
        DepartmentSummaryResponse summary = departmentService.getDepartmentSummary(companyId);
        return ResponseEntity.ok(ApiResponse.success("Department summary retrieved successfully", summary));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<DepartmentResponse>> getDepartmentById(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Long id) {

        Long companyId = resolveCompanyId(currentUser);
        DepartmentResponse department = departmentService.getDepartmentById(companyId, id);
        return ResponseEntity.ok(ApiResponse.success("Department details retrieved successfully", department));
    }

    @PutMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<DepartmentResponse>> updateDepartment(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Long id,
            @Valid @RequestBody UpdateDepartmentRequest request) {

        Long companyId = resolveCompanyId(currentUser);
        requireDepartmentAdministration(currentUser, companyId);
        DepartmentResponse updated = departmentService.updateDepartment(companyId, id, request);
        return ResponseEntity.ok(ApiResponse.success("Department updated successfully", updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteDepartment(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Long id) {

        Long companyId = resolveCompanyId(currentUser);
        requireDepartmentAdministration(currentUser, companyId);
        departmentService.deleteDepartment(companyId, id);
        return ResponseEntity.ok(ApiResponse.success("Department deleted successfully", null));
    }

    @GetMapping("/check-code")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> checkCodeAvailability(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam String code,
            @RequestParam(required = false) Long excludeId) {

        Long companyId = resolveCompanyId(currentUser);
        boolean available = departmentService.checkCodeAvailable(companyId, code, excludeId);
        return ResponseEntity.ok(ApiResponse.success("Code availability checked", Map.of(
                "code", code,
                "available", available
        )));
    }

    @GetMapping("/leadership-candidates")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<DepartmentHeadCandidateResponse>>> getLeadershipCandidates(
            @AuthenticationPrincipal UserPrincipal currentUser) {

        Long companyId = resolveCompanyId(currentUser);
        List<DepartmentHeadCandidateResponse> candidates = departmentService.getLeadershipCandidates(companyId);
        return ResponseEntity.ok(ApiResponse.success("Leadership candidates retrieved successfully", candidates));
    }

    private Long resolveCompanyId(UserPrincipal userPrincipal) {
        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
        if (!user.isEnabled()) {
            throw new UnauthorizedException("Authenticated user is not eligible for company access");
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId()).stream()
                .filter(this::isEligibleMembership)
                .toList();
        if (userPreferenceRepository != null) {
            Long activeCompanyId = userPreferenceRepository.findByUserId(user.getId())
                    .map(com.hyrrapp.modules.preference.entity.UserPreference::getActiveCompanyId)
                    .orElse(null);
            if (activeCompanyId != null) {
                return memberships.stream()
                        .filter(member -> activeCompanyId.equals(member.getCompany().getId()))
                        .findFirst()
                        .map(member -> member.getCompany().getId())
                        .orElseThrow(() -> new UnauthorizedException("Active company context is no longer eligible"));
            }
        }
        if (memberships.size() == 1) {
            return memberships.get(0).getCompany().getId();
        }
        if (memberships.isEmpty()) {
            throw new UnauthorizedException("No eligible company membership is available");
        }
        throw new UnauthorizedException("An active company context is required for multiple memberships");
    }

    private void requireDepartmentAdministration(UserPrincipal principal, Long companyId) {
        CompanyMember membership = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                .filter(member -> member.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new UnauthorizedException("Active company membership is required for department administration"));
        if (membership.getRole() != CompanyRole.COMPANY_OWNER && membership.getRole() != CompanyRole.COMPANY_ADMIN) {
            throw new AccessDeniedException("Department administration requires a company owner or administrator role");
        }
    }

    private boolean isEligibleMembership(CompanyMember membership) {
        Company company = membership.getCompany();
        return membership.getStatus() == CompanyMemberStatus.ACTIVE
                && company != null
                && !Boolean.TRUE.equals(company.getDeleted())
                && ("ACTIVE".equalsIgnoreCase(company.getStatus())
                || "APPROVED".equalsIgnoreCase(company.getStatus()));
    }
}
