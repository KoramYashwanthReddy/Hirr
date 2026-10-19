package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.service.CalendarRecurrenceService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/calendars")
@RequiredArgsConstructor
public class CalendarRecurrenceController {

    private final CalendarRecurrenceService recurrenceService;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;

    @PostMapping("/recurrence/preview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecurrencePreviewResponse>> previewRecurrence(
            @Valid @RequestBody RecurrencePreviewRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        RecurrencePreviewResponse response = recurrenceService.previewRecurrence(request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/holidays")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CompanyHolidayDto>>> getCompanyHolidays(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Integer year,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long effectiveCompanyId = resolveCompanyId(companyId, userDetails.getUsername());
        if (effectiveCompanyId == null) {
            return ResponseEntity.ok(ApiResponse.success(List.of()));
        }
        List<CompanyHolidayDto> holidays = recurrenceService.getCompanyHolidays(effectiveCompanyId, year, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success(holidays));
    }

    @PostMapping("/holidays")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyHolidayDto>> createCompanyHoliday(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody CreateCompanyHolidayRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long effectiveCompanyId = resolveCompanyId(companyId, userDetails.getUsername());
        if (effectiveCompanyId == null) {
            throw new com.hyrrapp.common.exception.BadRequestException("Company ID is required to create a holiday");
        }
        CompanyHolidayDto created = recurrenceService.createCompanyHoliday(effectiveCompanyId, request, userDetails.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Holiday created successfully", created));
    }

    @DeleteMapping("/holidays/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteCompanyHoliday(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        recurrenceService.deleteCompanyHoliday(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Holiday deleted successfully", null));
    }

    @GetMapping("/scheduling-policy")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanySchedulingPolicyDto>> getCompanySchedulingPolicy(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long effectiveCompanyId = resolveCompanyId(companyId, userDetails.getUsername());
        if (effectiveCompanyId == null) {
            throw new com.hyrrapp.common.exception.BadRequestException("Company ID is required");
        }
        CompanySchedulingPolicyDto policy = recurrenceService.getCompanySchedulingPolicy(effectiveCompanyId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success(policy));
    }

    @PutMapping("/scheduling-policy")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanySchedulingPolicyDto>> updateCompanySchedulingPolicy(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody UpdateCompanySchedulingPolicyRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long effectiveCompanyId = resolveCompanyId(companyId, userDetails.getUsername());
        if (effectiveCompanyId == null) {
            throw new com.hyrrapp.common.exception.BadRequestException("Company ID is required");
        }
        CompanySchedulingPolicyDto policy = recurrenceService.updateCompanySchedulingPolicy(effectiveCompanyId, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Scheduling policy updated successfully", policy));
    }

    private Long resolveCompanyId(Long requestedCompanyId, String username) {
        if (requestedCompanyId != null) {
            return requestedCompanyId;
        }
        User user = userRepository.findByEmail(username.toLowerCase()).orElse(null);
        if (user != null) {
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
            if (!memberships.isEmpty()) {
                return memberships.get(0).getCompany().getId();
            }
        }
        return null;
    }
}
