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
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.enums.TaskAssignmentStatus;
import com.hyrrapp.modules.recruitment.service.RecruitmentTaskService;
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
@RequestMapping({"/api/recruitment/tasks", "/api/v1/recruitment/tasks"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class RecruitmentTaskController {

    private final RecruitmentTaskService recruitmentTaskService;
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

    @PostMapping("/assign")
    public ResponseEntity<ApiResponse<RecruitmentTaskAssignmentDto>> assignTask(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody AssignTaskRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        RecruitmentTaskAssignmentDto result = recruitmentTaskService.assignTask(
                targetCompanyId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Recruitment task assigned successfully", result));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<RecruitmentTaskAssignmentDto>> updateTaskStatus(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @RequestParam TaskAssignmentStatus status,
            @RequestParam(required = false) String notes,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        RecruitmentTaskAssignmentDto result = recruitmentTaskService.updateTaskStatus(
                targetCompanyId, id, status, notes, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Task status updated successfully", result));
    }

    @PutMapping("/{id}/reassign")
    public ResponseEntity<ApiResponse<RecruitmentTaskAssignmentDto>> reassignTask(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody ReassignTaskRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        RecruitmentTaskAssignmentDto result = recruitmentTaskService.reassignTask(
                targetCompanyId, id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Task reassigned successfully", result));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<RecruitmentTaskAssignmentDto>> cancelTask(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody CancelTaskRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        RecruitmentTaskAssignmentDto result = recruitmentTaskService.cancelTask(
                targetCompanyId, id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Task cancelled successfully", result));
    }

    @PostMapping("/overdue/scan")
    public ResponseEntity<ApiResponse<Integer>> scanOverdueTasks(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        int updatedCount = recruitmentTaskService.scanAndMarkOverdueTasks(
                targetCompanyId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Overdue tasks scanned and updated successfully", updatedCount));
    }

    @GetMapping("/my")
    public ResponseEntity<ApiResponse<PageResponse<RecruitmentTaskAssignmentDto>>> getMyTasks(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) TaskAssignmentStatus status,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<RecruitmentTaskAssignmentDto> result = recruitmentTaskService.getMyTasks(
                userPrincipal.getUsername(), status, pageable);
        return ResponseEntity.ok(ApiResponse.success("My recruitment tasks retrieved successfully", result));
    }

    @GetMapping("/company")
    public ResponseEntity<ApiResponse<PageResponse<RecruitmentTaskAssignmentDto>>> getCompanyTasks(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) TaskAssignmentStatus status,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<RecruitmentTaskAssignmentDto> result = recruitmentTaskService.getCompanyTasks(
                targetCompanyId, status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Company recruitment tasks retrieved successfully", result));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<RecruitmentWorkflowSummaryDto>> getWorkflowSummary(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        RecruitmentWorkflowSummaryDto result = recruitmentTaskService.getWorkflowSummary(targetCompanyId);
        return ResponseEntity.ok(ApiResponse.success("Recruitment workflow summary retrieved successfully", result));
    }

    @GetMapping("/sla")
    public ResponseEntity<ApiResponse<RecruitmentSlaMetricsDto>> getSlaMetrics(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        RecruitmentSlaMetricsDto result = recruitmentTaskService.getSlaMetrics(targetCompanyId);
        return ResponseEntity.ok(ApiResponse.success("Recruitment SLA metrics retrieved successfully", result));
    }
}
