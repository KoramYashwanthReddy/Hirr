package com.hyrrapp.modules.follow.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.dto.BlockRequest;
import com.hyrrapp.modules.follow.dto.BlockedProfileResponse;
import com.hyrrapp.modules.follow.dto.ProfileReportRequest;
import com.hyrrapp.modules.follow.service.RelationshipIntegrityService;
import com.hyrrapp.modules.superadmin.dto.ModerationReportResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/network/relationships")
@RequiredArgsConstructor
public class RelationshipIntegrityController {

    private final RelationshipIntegrityService integrityService;

    @PostMapping("/block")
    public ResponseEntity<ApiResponse<BlockedProfileResponse>> block(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody BlockRequest request) {
        BlockedProfileResponse response = integrityService.block(currentUser, request);
        return ResponseEntity.ok(ApiResponse.success("Profile blocked successfully", response));
    }

    @DeleteMapping("/block/{targetId}")
    public ResponseEntity<ApiResponse<Void>> unblock(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Long targetId,
            @RequestParam(defaultValue = "USER") ProfileType targetType) {
        integrityService.unblock(currentUser, targetId, targetType);
        return ResponseEntity.ok(ApiResponse.success("Profile unblocked successfully", null));
    }

    @GetMapping("/blocked")
    public ResponseEntity<ApiResponse<PageResponse<BlockedProfileResponse>>> getBlockedProfiles(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<BlockedProfileResponse> response = integrityService.getBlockedProfiles(currentUser, pageable);
        return ResponseEntity.ok(ApiResponse.success("Blocked profiles retrieved successfully", response));
    }

    @GetMapping("/is-blocked")
    public ResponseEntity<ApiResponse<Boolean>> isBlocked(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam Long targetId,
            @RequestParam(defaultValue = "USER") ProfileType targetType) {
        boolean blocked = false;
        if (currentUser != null) {
            blocked = integrityService.isBlocked(ProfileType.USER, currentUser.getId(), targetType, targetId);
        }
        return ResponseEntity.ok(ApiResponse.success("Block status evaluated", blocked));
    }

    @PostMapping("/report")
    public ResponseEntity<ApiResponse<ModerationReportResponse>> reportProfile(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody ProfileReportRequest request,
            HttpServletRequest servletRequest) {
        String ip = servletRequest.getRemoteAddr();
        String userAgent = servletRequest.getHeader("User-Agent");
        ModerationReportResponse response = integrityService.reportProfile(currentUser, request, ip, userAgent);
        return ResponseEntity.ok(ApiResponse.success("Report submitted successfully for moderation review", response));
    }
}
