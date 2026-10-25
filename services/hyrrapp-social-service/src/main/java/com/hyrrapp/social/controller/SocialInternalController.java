package com.hyrrapp.social.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.social.domain.ProfileIdentity;
import com.hyrrapp.social.domain.ProfileType;
import com.hyrrapp.social.dto.FollowCountsResponse;
import com.hyrrapp.social.entity.Follow;
import com.hyrrapp.social.entity.TargetType;
import com.hyrrapp.social.repository.FollowRepository;
import com.hyrrapp.social.service.FollowService;
import com.hyrrapp.social.service.ProfileIdentityService;
import com.hyrrapp.social.service.RelationshipIntegrityService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/internal/v1/social")
@RequiredArgsConstructor
public class SocialInternalController {

    private final FollowService followService;
    private final RelationshipIntegrityService integrityService;
    private final ProfileIdentityService profileIdentityService;
    private final FollowRepository followRepository;

    @GetMapping("/is-following")
    public ResponseEntity<ApiResponse<Boolean>> isFollowing(
            @RequestParam(defaultValue = "USER") ProfileType followerType,
            @RequestParam Long followerId,
            @RequestParam TargetType targetType,
            @RequestParam Long targetId) {

        ProfileIdentity follower = ProfileIdentity.of(followerType, followerId);
        ProfileIdentity target = ProfileIdentity.of(profileIdentityService.toProfileType(targetType), targetId);
        boolean following = followService.isFollowing(follower, target);
        return ResponseEntity.ok(ApiResponse.success("Follow relationship evaluated", following));
    }

    @GetMapping("/is-blocked")
    public ResponseEntity<ApiResponse<Boolean>> isBlocked(
            @RequestParam(defaultValue = "USER") ProfileType typeA,
            @RequestParam Long idA,
            @RequestParam(defaultValue = "USER") ProfileType typeB,
            @RequestParam Long idB) {

        boolean blocked = integrityService.isBlocked(typeA, idA, typeB, idB);
        return ResponseEntity.ok(ApiResponse.success("Bidirectional block evaluated", blocked));
    }

    @GetMapping("/counts/{profileType}/{profileId}")
    public ResponseEntity<ApiResponse<FollowCountsResponse>> getCounts(
            @PathVariable ProfileType profileType,
            @PathVariable Long profileId) {

        FollowCountsResponse response = followService.getCounts(ProfileIdentity.of(profileType, profileId));
        return ResponseEntity.ok(ApiResponse.success("Relationship counts retrieved", response));
    }

    @GetMapping("/follower-ids")
    public ResponseEntity<ApiResponse<List<Long>>> getFollowerIds(
            @RequestParam TargetType targetType,
            @RequestParam Long targetId) {

        List<Long> followerIds = followRepository.findByTargetTypeAndTargetId(targetType, targetId)
                .stream()
                .filter(f -> f.getFollowerType() == ProfileType.USER)
                .map(Follow::getFollowerId)
                .collect(Collectors.toList());

        return ResponseEntity.ok(ApiResponse.success("Follower user IDs retrieved", followerIds));
    }
}
