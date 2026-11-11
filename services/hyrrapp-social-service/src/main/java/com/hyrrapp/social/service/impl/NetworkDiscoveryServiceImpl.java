package com.hyrrapp.social.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.social.domain.ProfileType;
import com.hyrrapp.social.dto.NetworkRecommendationResponse;
import com.hyrrapp.social.entity.Follow;
import com.hyrrapp.social.entity.TargetType;
import com.hyrrapp.social.repository.BlockRepository;
import com.hyrrapp.social.repository.FollowRepository;
import com.hyrrapp.social.security.UserPrincipal;
import com.hyrrapp.social.service.NetworkDiscoveryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NetworkDiscoveryServiceImpl implements NetworkDiscoveryService {

    private final FollowRepository followRepository;
    private final BlockRepository blockRepository;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NetworkRecommendationResponse> recommendPeople(
            UserPrincipal viewerPrincipal,
            String query,
            String skill,
            String industry,
            Pageable pageable) {

        Long viewerId = (viewerPrincipal != null) ? viewerPrincipal.getId() : null;

        Set<Long> followedUserIds = new HashSet<>();
        if (viewerId != null) {
            followRepository.findByFollowerTypeAndFollowerIdAndTargetType(ProfileType.USER, viewerId, TargetType.USER)
                    .forEach(f -> followedUserIds.add(f.getTargetId()));
        }

        Set<Long> blockedUserIds = new HashSet<>();
        if (viewerId != null && blockRepository != null) {
            blockedUserIds.addAll(blockRepository.findBlockedTargetIds(ProfileType.USER, viewerId, ProfileType.USER));
            blockedUserIds.addAll(blockRepository.findBlockerActorIds(ProfileType.USER, viewerId, ProfileType.USER));
        }

        Set<Long> excludedIds = new HashSet<>(followedUserIds);
        excludedIds.addAll(blockedUserIds);
        if (viewerId != null) excludedIds.add(viewerId);
        if (excludedIds.isEmpty()) excludedIds.add(Long.MIN_VALUE);

        String q = query == null || query.isBlank() ? null : query.trim();
        Page<FollowRepository.TargetFollowerCount> ranked = followRepository.findRankedTargetFollowerCounts(
                TargetType.USER.name(), excludedIds, "Professional Member #", q, pageable);
        return PageResponse.of(ranked.map(row -> {
            long followers = row.getFollowerCount() != null ? row.getFollowerCount() : 0L;
            return NetworkRecommendationResponse.builder()
                    .id(row.getTargetId())
                    .profileType(ProfileType.USER)
                    .targetType(TargetType.USER)
                    .name("Professional Member #" + row.getTargetId())
                    .headline("Technology Professional")
                    .avatarUrl(null)
                    .location("Global")
                    .industry("Technology")
                    .followerCount(followers)
                    .isFollowing(false)
                    .matchHighlights(List.of("Active Network Member"))
                    .recommendationReason("Popular in your professional network")
                    .score(50 + (int) Math.min(50, followers * 5))
                    .build();
        }));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NetworkRecommendationResponse> recommendCompanies(
            UserPrincipal viewerPrincipal,
            String query,
            String industry,
            Pageable pageable) {

        Long viewerId = (viewerPrincipal != null) ? viewerPrincipal.getId() : null;

        Set<Long> followedCompanyIds = new HashSet<>();
        if (viewerId != null) {
            followRepository.findByFollowerTypeAndFollowerIdAndTargetType(ProfileType.USER, viewerId, TargetType.COMPANY)
                    .forEach(f -> followedCompanyIds.add(f.getTargetId()));
        }

        Set<Long> blockedCompanyIds = new HashSet<>();
        if (viewerId != null && blockRepository != null) {
            blockedCompanyIds.addAll(blockRepository.findBlockedTargetIds(ProfileType.USER, viewerId, ProfileType.COMPANY));
        }

        Set<Long> excludedIds = new HashSet<>(followedCompanyIds);
        excludedIds.addAll(blockedCompanyIds);
        if (excludedIds.isEmpty()) excludedIds.add(Long.MIN_VALUE);

        String q = query == null || query.isBlank() ? null : query.trim();
        Page<FollowRepository.TargetFollowerCount> ranked = followRepository.findRankedTargetFollowerCounts(
                TargetType.COMPANY.name(), excludedIds, "Enterprise Partner #", q, pageable);
        return PageResponse.of(ranked.map(row -> {
            long followers = row.getFollowerCount() != null ? row.getFollowerCount() : 0L;
            return NetworkRecommendationResponse.builder()
                    .id(row.getTargetId())
                    .profileType(ProfileType.COMPANY)
                    .targetType(TargetType.COMPANY)
                    .name("Enterprise Partner #" + row.getTargetId())
                    .headline("Enterprise Technology Partner")
                    .avatarUrl(null)
                    .location("Global")
                    .industry("Technology")
                    .followerCount(followers)
                    .isFollowing(false)
                    .matchHighlights(List.of("Actively Hiring"))
                    .recommendationReason("Leading organization in your industry")
                    .score(60 + (int) Math.min(40, followers * 5))
                    .build();
        }));
    }

}
