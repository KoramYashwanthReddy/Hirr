package com.hyrrapp.modules.follow.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.domain.ProfileIdentity;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.dto.FollowCountsResponse;
import com.hyrrapp.modules.follow.dto.FollowRequest;
import com.hyrrapp.modules.follow.dto.FollowStatusResponse;
import com.hyrrapp.modules.follow.dto.FollowerUserResponse;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.service.FollowService;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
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
    private final ProfileIdentityService profileIdentityService;
    private final com.hyrrapp.modules.follow.service.NetworkDiscoveryService networkDiscoveryService;

    // ========================================================
    // Canonical Network Endpoints (Module 03 & network.api.js)
    // ========================================================

    @PostMapping({"/api/v1/network/follows/{targetType}/{targetId}", "/api/v1/network/profiles/{targetType}/{targetId}/follow"})
    public ResponseEntity<ApiResponse<FollowStatusResponse>> followNetworkTarget(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable ProfileType targetType,
            @PathVariable Long targetId,
            @RequestParam(required = false) Long actingAsCompanyId) {
        if (userPrincipal == null || userPrincipal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to perform follow actions");
        }
        if (targetId == null || targetId <= 0) {
            throw new BadRequestException("Target ID must be a positive number: " + targetId);
        }
        if (actingAsCompanyId != null && actingAsCompanyId <= 0) {
            throw new BadRequestException("actingAsCompanyId must be a positive number: " + actingAsCompanyId);
        }
        FollowStatusResponse response = followService.follow(userPrincipal, actingAsCompanyId, targetType, targetId);
        return ResponseEntity.ok(ApiResponse.success("Followed successfully", response));
    }

    @DeleteMapping({"/api/v1/network/follows/{targetType}/{targetId}", "/api/v1/network/profiles/{targetType}/{targetId}/follow"})
    public ResponseEntity<ApiResponse<FollowStatusResponse>> unfollowNetworkTarget(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable ProfileType targetType,
            @PathVariable Long targetId,
            @RequestParam(required = false) Long actingAsCompanyId) {
        if (userPrincipal == null || userPrincipal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to perform follow actions");
        }
        if (targetId == null || targetId <= 0) {
            throw new BadRequestException("Target ID must be a positive number: " + targetId);
        }
        if (actingAsCompanyId != null && actingAsCompanyId <= 0) {
            throw new BadRequestException("actingAsCompanyId must be a positive number: " + actingAsCompanyId);
        }
        FollowStatusResponse response = followService.unfollow(userPrincipal, actingAsCompanyId, targetType, targetId);
        return ResponseEntity.ok(ApiResponse.success("Unfollowed successfully", response));
    }

    @GetMapping({"/api/v1/network/follows/status/{targetType}/{targetId}", "/api/v1/network/profiles/{targetType}/{targetId}/follow-status"})
    public ResponseEntity<ApiResponse<FollowStatusResponse>> getNetworkFollowStatus(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable ProfileType targetType,
            @PathVariable Long targetId,
            @RequestParam(required = false) Long actingAsCompanyId) {
        if (targetId == null || targetId <= 0) {
            throw new BadRequestException("Target ID must be a positive number: " + targetId);
        }
        if (actingAsCompanyId != null) {
            if (actingAsCompanyId <= 0) {
                throw new BadRequestException("actingAsCompanyId must be a positive number: " + actingAsCompanyId);
            }
            if (userPrincipal == null || userPrincipal.getId() == null) {
                throw new UnauthorizedException("Authentication is required to check follow status on behalf of a company");
            }
        }
        FollowStatusResponse response = followService.getFollowStatus(userPrincipal, actingAsCompanyId, targetType, targetId);
        return ResponseEntity.ok(ApiResponse.success("Follow status retrieved successfully", response));
    }

    @GetMapping({"/api/v1/network/profiles/{targetType}/{targetId}/followers", "/api/v1/network/follows/{targetType}/{targetId}/followers"})
    public ResponseEntity<ApiResponse<com.hyrrapp.common.api.PageResponse<FollowerUserResponse>>> getNetworkFollowers(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable ProfileType targetType,
            @PathVariable Long targetId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String query) {
        if (targetId == null || targetId <= 0) {
            throw new BadRequestException("Target ID must be a positive number: " + targetId);
        }
        if (query != null && query.length() > 100) {
            throw new BadRequestException("Query parameter must not exceed 100 characters");
        }
        int normalizedPage = Math.max(0, page);
        int normalizedSize = Math.min(100, Math.max(1, size));
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(normalizedPage, normalizedSize);
        var response = followService.getFollowersPaginated(userPrincipal, targetType, targetId, pageable, query);
        return ResponseEntity.ok(ApiResponse.success("Followers retrieved successfully", response));
    }

    @GetMapping({"/api/v1/network/profiles/{sourceType}/{sourceId}/following", "/api/v1/network/follows/{sourceType}/{sourceId}/following"})
    public ResponseEntity<ApiResponse<com.hyrrapp.common.api.PageResponse<FollowerUserResponse>>> getNetworkFollowing(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable ProfileType sourceType,
            @PathVariable Long sourceId,
            @RequestParam(required = false) TargetType filterType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String query) {
        if (sourceId == null || sourceId <= 0) {
            throw new BadRequestException("Source ID must be a positive number: " + sourceId);
        }
        if (query != null && query.length() > 100) {
            throw new BadRequestException("Query parameter must not exceed 100 characters");
        }
        int normalizedPage = Math.max(0, page);
        int normalizedSize = Math.min(100, Math.max(1, size));
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(normalizedPage, normalizedSize);
        var response = followService.getFollowingPaginated(userPrincipal, sourceType, sourceId, filterType, pageable, query);
        return ResponseEntity.ok(ApiResponse.success("Following list retrieved successfully", response));
    }

    @GetMapping({"/api/v1/network/profiles/{targetType}/{targetId}/counts", "/api/v1/network/follows/{targetType}/{targetId}/counts"})
    public ResponseEntity<ApiResponse<FollowCountsResponse>> getNetworkCounts(
            @PathVariable ProfileType targetType,
            @PathVariable Long targetId) {
        if (targetId == null || targetId <= 0) {
            throw new BadRequestException("Target ID must be a positive number: " + targetId);
        }
        ProfileIdentity identity = ProfileIdentity.of(targetType, targetId);
        FollowCountsResponse response = followService.getCounts(identity);
        return ResponseEntity.ok(ApiResponse.success("Follow counts retrieved successfully", response));
    }

    @GetMapping({"/api/v1/network/counts/me", "/api/follows/counts/me"})
    public ResponseEntity<ApiResponse<FollowCountsResponse>> getMyNetworkCounts(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        if (userPrincipal == null || userPrincipal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to view follow counts");
        }
        FollowCountsResponse response = followService.getCounts(userPrincipal.getId());
        return ResponseEntity.ok(ApiResponse.success("Follow counts retrieved successfully", response));
    }

    // ========================================================
    // Existing / Convenience /api/follows Endpoints
    // ========================================================

    @PostMapping("/api/follows/toggle")
    public ResponseEntity<ApiResponse<FollowStatusResponse>> toggleFollow(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody FollowRequest request) {
        if (userPrincipal == null || userPrincipal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to perform follow actions");
        }
        FollowStatusResponse response;
        if (request.getActingAsCompanyId() != null) {
            ProfileIdentity actor = profileIdentityService.resolveActorIdentity(userPrincipal, request.getActingAsCompanyId());
            ProfileIdentity target = ProfileIdentity.of(profileIdentityService.toProfileType(request.getTargetType()), request.getTargetId());
            response = followService.toggleFollow(actor, target);
        } else {
            response = followService.toggleFollow(userPrincipal.getId(), request.getTargetType(), request.getTargetId());
        }
        return ResponseEntity.ok(ApiResponse.success("Follow status toggled successfully", response));
    }

    @PostMapping("/api/follows")
    public ResponseEntity<ApiResponse<FollowStatusResponse>> follow(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody FollowRequest request) {
        if (userPrincipal == null || userPrincipal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to perform follow actions");
        }
        FollowStatusResponse response;
        if (request.getActingAsCompanyId() != null) {
            response = followService.follow(userPrincipal, request.getActingAsCompanyId(),
                    profileIdentityService.toProfileType(request.getTargetType()), request.getTargetId());
        } else {
            response = followService.follow(userPrincipal.getId(), request.getTargetType(), request.getTargetId());
        }
        return ResponseEntity.ok(ApiResponse.success("Followed successfully", response));
    }

    @DeleteMapping("/api/follows")
    public ResponseEntity<ApiResponse<FollowStatusResponse>> unfollow(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody FollowRequest request) {
        if (userPrincipal == null || userPrincipal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to perform follow actions");
        }
        FollowStatusResponse response;
        if (request.getActingAsCompanyId() != null) {
            response = followService.unfollow(userPrincipal, request.getActingAsCompanyId(),
                    profileIdentityService.toProfileType(request.getTargetType()), request.getTargetId());
        } else {
            response = followService.unfollow(userPrincipal.getId(), request.getTargetType(), request.getTargetId());
        }
        return ResponseEntity.ok(ApiResponse.success("Unfollowed successfully", response));
    }

    @GetMapping("/api/follows/status")
    public ResponseEntity<ApiResponse<FollowStatusResponse>> getStatus(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam TargetType targetType,
            @RequestParam Long targetId,
            @RequestParam(required = false) Long actingAsCompanyId) {
        if (targetId == null || targetId <= 0) {
            throw new BadRequestException("targetId must be a positive number: " + targetId);
        }
        if (actingAsCompanyId != null) {
            if (actingAsCompanyId <= 0) {
                throw new BadRequestException("actingAsCompanyId must be a positive number: " + actingAsCompanyId);
            }
            if (userPrincipal == null || userPrincipal.getId() == null) {
                throw new UnauthorizedException("Authentication is required to check follow status on behalf of a company");
            }
            FollowStatusResponse response = followService.getFollowStatus(userPrincipal, actingAsCompanyId,
                    profileIdentityService.toProfileType(targetType), targetId);
            return ResponseEntity.ok(ApiResponse.success("Follow status retrieved successfully", response));
        } else {
            Long userId = userPrincipal != null ? userPrincipal.getId() : null;
            FollowStatusResponse response = followService.getFollowStatus(userId, targetType, targetId);
            return ResponseEntity.ok(ApiResponse.success("Follow status retrieved successfully", response));
        }
    }

    @GetMapping("/api/follows/followers")
    public ResponseEntity<ApiResponse<List<FollowerUserResponse>>> getFollowers(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam TargetType targetType,
            @RequestParam Long targetId) {
        if (targetId == null || targetId <= 0) {
            throw new BadRequestException("targetId must be a positive number: " + targetId);
        }
        List<FollowerUserResponse> response = followService.getFollowers(userPrincipal, targetType, targetId);
        return ResponseEntity.ok(ApiResponse.success("Followers retrieved successfully", response));
    }

    @GetMapping("/api/follows/following")
    public ResponseEntity<ApiResponse<List<FollowerUserResponse>>> getFollowing(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(required = false) TargetType targetType) {
        if (userPrincipal == null || userPrincipal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to view following list");
        }
        List<FollowerUserResponse> response = followService.getFollowing(userPrincipal.getId(), targetType);
        return ResponseEntity.ok(ApiResponse.success("Following list retrieved successfully", response));
    }

    @GetMapping("/api/follows/counts/{userId}")
    public ResponseEntity<ApiResponse<FollowCountsResponse>> getCounts(@PathVariable Long userId) {
        if (userId == null || userId <= 0) {
            throw new BadRequestException("userId must be a positive number: " + userId);
        }
        FollowCountsResponse response = followService.getCounts(userId);
        return ResponseEntity.ok(ApiResponse.success("Follow counts retrieved successfully", response));
    }

    // Direct User Convenience Endpoints
    @PostMapping("/api/users/{userId}/follow")
    public ResponseEntity<ApiResponse<FollowStatusResponse>> followUser(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long userId) {
        if (userPrincipal == null || userPrincipal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to perform follow actions");
        }
        if (userId == null || userId <= 0) {
            throw new BadRequestException("userId must be a positive number: " + userId);
        }
        FollowStatusResponse response = followService.follow(userPrincipal.getId(), TargetType.USER, userId);
        return ResponseEntity.ok(ApiResponse.success("User followed successfully", response));
    }

    @PostMapping({"/api/users/{userId}/unfollow", "/api/users/{userId}/follow/delete"})
    public ResponseEntity<ApiResponse<FollowStatusResponse>> unfollowUser(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long userId) {
        if (userPrincipal == null || userPrincipal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to perform follow actions");
        }
        if (userId == null || userId <= 0) {
            throw new BadRequestException("userId must be a positive number: " + userId);
        }
        FollowStatusResponse response = followService.unfollow(userPrincipal.getId(), TargetType.USER, userId);
        return ResponseEntity.ok(ApiResponse.success("User unfollowed successfully", response));
    }

    // Direct Company Convenience Endpoints
    @PostMapping("/api/companies/{companyId}/follow")
    public ResponseEntity<ApiResponse<FollowStatusResponse>> followCompany(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long companyId) {
        if (userPrincipal == null || userPrincipal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to perform follow actions");
        }
        if (companyId == null || companyId <= 0) {
            throw new BadRequestException("companyId must be a positive number: " + companyId);
        }
        FollowStatusResponse response = followService.follow(userPrincipal.getId(), TargetType.COMPANY, companyId);
        return ResponseEntity.ok(ApiResponse.success("Company followed successfully", response));
    }

    @PostMapping({"/api/companies/{companyId}/unfollow", "/api/companies/{companyId}/follow/delete"})
    public ResponseEntity<ApiResponse<FollowStatusResponse>> unfollowCompany(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long companyId) {
        if (userPrincipal == null || userPrincipal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to perform follow actions");
        }
        if (companyId == null || companyId <= 0) {
            throw new BadRequestException("companyId must be a positive number: " + companyId);
        }
        FollowStatusResponse response = followService.unfollow(userPrincipal.getId(), TargetType.COMPANY, companyId);
        return ResponseEntity.ok(ApiResponse.success("Company unfollowed successfully", response));
    }

    // ========================================================
    // Module 12: Network Discovery & Recommendations Endpoints
    // ========================================================

    @GetMapping("/api/v1/network/recommendations/people")
    public ResponseEntity<ApiResponse<com.hyrrapp.common.api.PageResponse<com.hyrrapp.modules.follow.dto.NetworkRecommendationResponse>>> getRecommendedPeople(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String skill,
            @RequestParam(required = false) String industry,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        if (page < 0) {
            throw new BadRequestException("Page index cannot be negative");
        }
        int clampedSize = Math.min(Math.max(1, size), 50);
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, clampedSize);
        var response = networkDiscoveryService.recommendPeople(userPrincipal, q, skill, industry, pageable);
        return ResponseEntity.ok(ApiResponse.success("Recommended people retrieved successfully", response));
    }

    @GetMapping("/api/v1/network/recommendations/companies")
    public ResponseEntity<ApiResponse<com.hyrrapp.common.api.PageResponse<com.hyrrapp.modules.follow.dto.NetworkRecommendationResponse>>> getRecommendedCompanies(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String industry,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        if (page < 0) {
            throw new BadRequestException("Page index cannot be negative");
        }
        int clampedSize = Math.min(Math.max(1, size), 50);
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, clampedSize);
        var response = networkDiscoveryService.recommendCompanies(userPrincipal, q, industry, pageable);
        return ResponseEntity.ok(ApiResponse.success("Recommended companies retrieved successfully", response));
    }
}
