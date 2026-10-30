package com.hyrrapp.modules.recruitment.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recruitment.dto.CandidateReplyRequest;
import com.hyrrapp.modules.recruitment.dto.RecruitmentCommunicationDto;
import com.hyrrapp.modules.recruitment.service.RecruitmentCommunicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/candidate/communications", "/api/v1/candidate/communications"})
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class CandidateCommunicationController {

    private final RecruitmentCommunicationService communicationService;

    @GetMapping("/my")
    public ResponseEntity<ApiResponse<List<RecruitmentCommunicationDto>>> getMyCommunications(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<RecruitmentCommunicationDto> communications =
                communicationService.getCandidateCommunications(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Candidate communications retrieved successfully", communications));
    }

    @PostMapping("/{communicationId}/read")
    public ResponseEntity<ApiResponse<RecruitmentCommunicationDto>> markAsRead(
            @PathVariable Long communicationId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        RecruitmentCommunicationDto result =
                communicationService.markAsRead(communicationId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Communication marked as read", result));
    }

    @PostMapping("/{communicationId}/reply")
    public ResponseEntity<ApiResponse<RecruitmentCommunicationDto>> reply(
            @PathVariable Long communicationId,
            @Valid @RequestBody CandidateReplyRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        RecruitmentCommunicationDto result =
                communicationService.replyToCommunication(communicationId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Reply submitted successfully", result));
    }
}

