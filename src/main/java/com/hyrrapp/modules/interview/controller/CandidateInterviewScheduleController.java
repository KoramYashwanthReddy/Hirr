package com.hyrrapp.modules.interview.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.interview.dto.InterviewScheduleDetailDto;
import com.hyrrapp.modules.interview.service.InterviewSchedulingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/candidate/interviews", "/api/v1/candidate/interviews"})
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class CandidateInterviewScheduleController {

    private final InterviewSchedulingService schedulingService;
    private final UserRepository userRepository;

    private Long getCandidateUserId(UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        return userRepository.findByEmail(principal.getUsername())
                .map(User::getId)
                .orElseThrow(() -> new UnauthorizedException("Authenticated user not found"));
    }

    @GetMapping("/{interviewId}")
    public ResponseEntity<ApiResponse<InterviewScheduleDetailDto>> getCandidateInterviewSchedule(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long interviewId,
            @RequestParam(required = false, defaultValue = "UTC") String timezone) {
        Long candidateUserId = getCandidateUserId(principal);
        InterviewScheduleDetailDto schedule = schedulingService.getCandidateSchedule(candidateUserId, interviewId, timezone);
        return ResponseEntity.ok(ApiResponse.success(schedule));
    }

    @GetMapping("/applications/{applicationId}")
    public ResponseEntity<ApiResponse<List<InterviewScheduleDetailDto>>> listCandidateInterviewsForApplication(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long applicationId) {
        Long candidateUserId = getCandidateUserId(principal);
        List<InterviewScheduleDetailDto> interviews = schedulingService.listCandidateInterviews(candidateUserId, applicationId);
        return ResponseEntity.ok(ApiResponse.success(interviews));
    }
}

