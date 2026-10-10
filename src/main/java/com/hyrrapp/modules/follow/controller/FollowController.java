package com.hyrrapp.modules.follow.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.dto.FollowCountsResponse;
import com.hyrrapp.modules.follow.dto.FollowRequest;
import com.hyrrapp.modules.follow.dto.FollowStatusResponse;
import com.hyrrapp.modules.follow.dto.FollowerUserResponse;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.service.FollowService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping
@RequiredArgsConstructor
public class FollowController {

    private final FollowService followService;

    @PostMapping("/api/follows/toggle")
    public ResponseEntity<ApiResponse<FollowStatusResponse>> toggleFollow(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody FollowRequest request) {
        FollowStatusResponse response = followService.toggleFollow(userPrincipal.getId(), request.getTargetType(), request.getTargetId());
        return ResponseEntity.ok(ApiResponse.success("Follow status toggled successfully", response));
    }

    @PostMapping("/api/follows")
    public ResponseEntity<ApiResponse<FollowStatusResponse>> follow(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody FollowRequest request) {
        FollowStatusResponse response = followService.follow(userPrincipal.getId(), request.getTargetType(), request.getTargetId());
        return ResponseEntity.ok(ApiResponse.success("Followed successfully", response));
    }

    @DeleteMapping("/api/follows")
    public ResponseEntity<ApiResponse<FollowStatusResponse>> unfollow(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody FollowRequest request) {
        FollowStatusResponse response = followService.unfollow(userPrincipal.getId(), request.getTargetType(), request.getTargetId());
        return ResponseEntity.ok(ApiResponse.success("Unfollowed successfully", response));
    }

    @GetMapping("/api/follows/status")
    public ResponseEntity<ApiResponse<FollowStatusResponse>> getStatus(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam TargetType targetType,
            @RequestParam Long targetId) {
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        FollowStatusResponse response = followService.getFollowStatus(userId, targetType, targetId);
        return ResponseEntity.ok(ApiResponse.success("Follow status retrieved successfully", response));
    }

    @GetMapping("/api/follows/followers")
    public ResponseEntity<ApiResponse<List<FollowerUserResponse>>> getFollowers(
            @RequestParam TargetType targetType,
            @RequestParam Long targetId) {
        List<FollowerUserResponse> response = followService.getFollowers(targetType, targetId);
        return ResponseEntity.ok(ApiResponse.success("Followers retrieved successfully", response));
    }

    @GetMapping("/api/follows/following")
    public ResponseEntity<ApiResponse<List<FollowerUserResponse>>> getFollowing(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(required = false) TargetType targetType) {
        List<FollowerUserResponse> response = followService.getFollowing(userPrincipal.getId(), targetType);
        return ResponseEntity.ok(ApiResponse.success("Following list retrieved successfully", response));
    }

    @GetMapping("/api/follows/counts/{userId}")
    public ResponseEntity<ApiResponse<FollowCountsResponse>> getCounts(@PathVariable Long userId) {
        FollowCountsResponse response = followService.getCounts(userId);
        return ResponseEntity.ok(ApiResponse.success("Follow counts retrieved successfully", response));
    }

    // Direct User Convenience Endpoints
    @PostMapping("/api/users/{userId}/follow")
    public ResponseEntity<ApiResponse<FollowStatusResponse>> followUser(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long userId) {
        FollowStatusResponse response = followService.follow(userPrincipal.getId(), TargetType.USER, userId);
        return ResponseEntity.ok(ApiResponse.success("User followed successfully", response));
    }

    @PostMapping({"/api/users/{userId}/unfollow", "/api/users/{userId}/follow/delete"})
    public ResponseEntity<ApiResponse<FollowStatusResponse>> unfollowUser(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long userId) {
        FollowStatusResponse response = followService.unfollow(userPrincipal.getId(), TargetType.USER, userId);
        return ResponseEntity.ok(ApiResponse.success("User unfollowed successfully", response));
    }

    // Direct Company Convenience Endpoints
    @PostMapping("/api/companies/{companyId}/follow")
    public ResponseEntity<ApiResponse<FollowStatusResponse>> followCompany(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long companyId) {
        FollowStatusResponse response = followService.follow(userPrincipal.getId(), TargetType.COMPANY, companyId);
        return ResponseEntity.ok(ApiResponse.success("Company followed successfully", response));
    }

    @PostMapping({"/api/companies/{companyId}/unfollow", "/api/companies/{companyId}/follow/delete"})
    public ResponseEntity<ApiResponse<FollowStatusResponse>> unfollowCompany(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long companyId) {
        FollowStatusResponse response = followService.unfollow(userPrincipal.getId(), TargetType.COMPANY, companyId);
        return ResponseEntity.ok(ApiResponse.success("Company unfollowed successfully", response));
    }
}
