package com.hyrrapp.modules.interview.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.enforcement.annotation.RequireRecruitmentEntitlement;
import com.hyrrapp.modules.calendar.dto.CreateAvailabilityExceptionRequest;
import com.hyrrapp.modules.calendar.dto.UpdateWorkingHoursRequest;
import com.hyrrapp.modules.calendar.dto.UserAvailabilityExceptionDto;
import com.hyrrapp.modules.calendar.dto.WorkingHoursDto;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.dto.*;
import com.hyrrapp.modules.interview.service.InterviewSchedulingService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping({"/api/recruitment/interviews/scheduling", "/api/v1/recruitment/interviews/scheduling"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequireRecruitmentEntitlement("INTERVIEW_SCHEDULING")
@RequiredArgsConstructor
public class InterviewSchedulingController {

    private final InterviewSchedulingService schedulingService;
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

    @PostMapping("/conflicts/check")
    public ResponseEntity<ApiResponse<InterviewConflictCheckResponse>> checkConflicts(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @Valid @RequestBody InterviewScheduleConflictCheckRequest request) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        InterviewConflictCheckResponse result = schedulingService.checkConflicts(companyId, request, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Conflict check completed", result));
    }

    @PostMapping("/{interviewId}/schedule")
    public ResponseEntity<ApiResponse<InterviewResponse>> scheduleInterview(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long interviewId,
            @Valid @RequestBody ScheduleInterviewRequest request) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        InterviewResponse response = schedulingService.scheduleInterview(companyId, interviewId, request, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview scheduled successfully", response));
    }

    @PostMapping("/{interviewId}/reschedule")
    public ResponseEntity<ApiResponse<InterviewResponse>> rescheduleInterview(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long interviewId,
            @Valid @RequestBody InterviewRescheduleRequest request) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        InterviewResponse response = schedulingService.rescheduleInterview(companyId, interviewId, request, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview rescheduled successfully", response));
    }

    @PostMapping("/{interviewId}/cancel")
    public ResponseEntity<ApiResponse<InterviewResponse>> cancelInterview(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long interviewId,
            @Valid @RequestBody CancelInterviewRequest request) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        InterviewResponse response = schedulingService.cancelInterview(companyId, interviewId, request, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview cancelled successfully", response));
    }

    @GetMapping("/{interviewId}/schedule")
    public ResponseEntity<ApiResponse<InterviewScheduleDetailDto>> getInterviewSchedule(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long interviewId,
            @RequestParam(required = false, defaultValue = "UTC") String targetTimezone) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        InterviewScheduleDetailDto detail = schedulingService.getInterviewSchedule(companyId, interviewId, principal.getUsername(), targetTimezone);
        return ResponseEntity.ok(ApiResponse.success(detail));
    }

    @PostMapping("/{interviewId}/available-slots")
    public ResponseEntity<ApiResponse<List<String>>> findAvailableSlots(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long interviewId,
            @Valid @RequestBody FindAvailableSlotsRequest request) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        List<String> slots = schedulingService.findAvailableSlots(companyId, interviewId, request, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Available slots retrieved", slots));
    }

    @GetMapping("/interviewers/{interviewerId}/availability")
    public ResponseEntity<ApiResponse<InterviewerAvailabilityDto>> getInterviewerAvailability(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long interviewerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        InterviewerAvailabilityDto availability = schedulingService.getInterviewerAvailability(companyId, interviewerId, fromDate, toDate, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success(availability));
    }

    @PutMapping("/interviewers/{interviewerId}/working-hours")
    public ResponseEntity<ApiResponse<WorkingHoursDto>> updateInterviewerWorkingHours(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long interviewerId,
            @Valid @RequestBody UpdateWorkingHoursRequest request) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        WorkingHoursDto updated = schedulingService.updateInterviewerWorkingHours(companyId, interviewerId, request, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interviewer working hours updated successfully", updated));
    }

    @PostMapping("/interviewers/{interviewerId}/exceptions")
    public ResponseEntity<ApiResponse<UserAvailabilityExceptionDto>> createInterviewerException(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long interviewerId,
            @Valid @RequestBody CreateAvailabilityExceptionRequest request) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        UserAvailabilityExceptionDto exceptionDto = schedulingService.createInterviewerException(companyId, interviewerId, request, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interviewer availability exception created", exceptionDto));
    }

    @DeleteMapping("/interviewers/{interviewerId}/exceptions/{exceptionId}")
    public ResponseEntity<ApiResponse<Void>> deleteInterviewerException(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long interviewerId,
            @PathVariable Long exceptionId) {
        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        schedulingService.deleteInterviewerException(companyId, interviewerId, exceptionId, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interviewer availability exception deleted", null));
    }
}

