package com.hyrrapp.modules.interview.controller;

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
import com.hyrrapp.modules.interview.dto.*;
import com.hyrrapp.modules.interview.service.InterviewPlanService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/recruitment/interviews", "/api/v1/recruitment/interviews"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class InterviewPlanningController {

    private final InterviewPlanService interviewPlanService;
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
                    .anyMatch(m -> m.getCompany().getId().equals(explicitCompanyId));
            if (!belongs) {
                throw new UnauthorizedException("Access denied: user does not belong to specified company");
            }
            return explicitCompanyId;
        }
        return memberships.get(0).getCompany().getId();
    }

    private Long getUserId(UserPrincipal principal) {
        if (principal == null) return null;
        return userRepository.findByEmail(principal.getUsername()).map(User::getId).orElse(null);
    }

    @PostMapping("/plans")
    public ResponseEntity<ApiResponse<InterviewPlanDto>> createPlan(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @Valid @RequestBody CreateInterviewPlanRequest request) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        Long userId = getUserId(principal);
        InterviewPlanDto created = interviewPlanService.createPlan(companyId, request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Interview plan created successfully", created));
    }

    @GetMapping("/plans/{id}")
    public ResponseEntity<ApiResponse<InterviewPlanDto>> getPlan(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long id) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        InterviewPlanDto plan = interviewPlanService.getPlan(companyId, id);
        return ResponseEntity.ok(ApiResponse.success(plan));
    }

    @GetMapping("/plans")
    public ResponseEntity<ApiResponse<List<InterviewPlanDto>>> listPlans(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @RequestParam(required = false) Long jobId) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        List<InterviewPlanDto> plans = interviewPlanService.listPlans(companyId, jobId);
        return ResponseEntity.ok(ApiResponse.success(plans));
    }

    @PostMapping("/plans/{id}/activate")
    public ResponseEntity<ApiResponse<InterviewPlanDto>> activatePlan(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long id) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        InterviewPlanDto plan = interviewPlanService.activatePlan(companyId, id);
        return ResponseEntity.ok(ApiResponse.success("Interview plan activated successfully", plan));
    }

    @PostMapping("/plans/{id}/archive")
    public ResponseEntity<ApiResponse<InterviewPlanDto>> archivePlan(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long id) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        InterviewPlanDto plan = interviewPlanService.archivePlan(companyId, id);
        return ResponseEntity.ok(ApiResponse.success("Interview plan archived successfully", plan));
    }

    @PostMapping("/plans/{id}/rounds")
    public ResponseEntity<ApiResponse<InterviewPlanRoundDto>> addRound(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long id,
            @Valid @RequestBody CreateRoundRequest request) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        InterviewPlanRoundDto round = interviewPlanService.addRound(companyId, id, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Interview round added successfully", round));
    }

    @PutMapping("/plans/{id}/rounds/{roundId}")
    public ResponseEntity<ApiResponse<InterviewPlanRoundDto>> updateRound(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long id,
            @PathVariable Long roundId,
            @Valid @RequestBody CreateRoundRequest request) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        InterviewPlanRoundDto round = interviewPlanService.updateRound(companyId, id, roundId, request);
        return ResponseEntity.ok(ApiResponse.success("Interview round updated successfully", round));
    }

    @DeleteMapping("/plans/{id}/rounds/{roundId}")
    public ResponseEntity<ApiResponse<Void>> deleteRound(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long id,
            @PathVariable Long roundId) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        interviewPlanService.deleteRound(companyId, id, roundId);
        return ResponseEntity.ok(ApiResponse.success("Interview round deleted successfully", null));
    }

    @PutMapping("/plans/{id}/rounds/reorder")
    public ResponseEntity<ApiResponse<List<InterviewPlanRoundDto>>> reorderRounds(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long id,
            @Valid @RequestBody ReorderRoundsRequest request) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        List<InterviewPlanRoundDto> rounds = interviewPlanService.reorderRounds(companyId, id, request);
        return ResponseEntity.ok(ApiResponse.success("Interview rounds reordered successfully", rounds));
    }

    @PostMapping("/applications/{applicationId}/plan-interview")
    public ResponseEntity<ApiResponse<InterviewResponse>> planInterviewForApplication(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long applicationId,
            @Valid @RequestBody PlanInterviewForApplicationRequest request) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        Long userId = getUserId(principal);
        InterviewResponse response = interviewPlanService.planInterviewForApplication(companyId, applicationId, request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Interview planned successfully", response));
    }

    @PostMapping("/{interviewId}/assign")
    public ResponseEntity<ApiResponse<InterviewAssignmentDto>> assignInterviewer(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long interviewId,
            @Valid @RequestBody AssignInterviewerRequest request) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        Long userId = getUserId(principal);
        InterviewAssignmentDto assignment = interviewPlanService.assignInterviewer(companyId, interviewId, request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Interviewer assigned successfully", assignment));
    }

    @PutMapping("/{interviewId}/reassign/{assignmentId}")
    public ResponseEntity<ApiResponse<InterviewAssignmentDto>> reassignInterviewer(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long interviewId,
            @PathVariable Long assignmentId,
            @Valid @RequestBody ReassignInterviewerRequest request) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        Long userId = getUserId(principal);
        InterviewAssignmentDto assignment = interviewPlanService.reassignInterviewer(companyId, interviewId, assignmentId, request, userId);
        return ResponseEntity.ok(ApiResponse.success("Interviewer reassigned successfully", assignment));
    }

    @DeleteMapping("/{interviewId}/assignments/{assignmentId}")
    public ResponseEntity<ApiResponse<Void>> removeAssignment(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long interviewId,
            @PathVariable Long assignmentId,
            @RequestParam(required = false, defaultValue = "Unassigned by recruiter") String reason) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        Long userId = getUserId(principal);
        interviewPlanService.removeAssignment(companyId, interviewId, assignmentId, reason, userId);
        return ResponseEntity.ok(ApiResponse.success("Interviewer assignment removed successfully", null));
    }

    @GetMapping("/{interviewId}/assignments")
    public ResponseEntity<ApiResponse<List<InterviewAssignmentDto>>> getInterviewAssignments(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long interviewId) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        List<InterviewAssignmentDto> assignments = interviewPlanService.getInterviewAssignments(companyId, interviewId);
        return ResponseEntity.ok(ApiResponse.success(assignments));
    }

    @GetMapping("/eligible-interviewers")
    public ResponseEntity<ApiResponse<List<InterviewerCandidateDto>>> getEligibleInterviewers(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        List<InterviewerCandidateDto> interviewers = interviewPlanService.getEligibleInterviewers(companyId);
        return ResponseEntity.ok(ApiResponse.success(interviewers));
    }
}

