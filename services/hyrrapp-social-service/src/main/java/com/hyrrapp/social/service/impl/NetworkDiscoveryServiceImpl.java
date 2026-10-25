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

        // Aggregate unique user target IDs across the entire social graph
        List<Follow> allFollows = followRepository.findAll();
        Map<Long, Long> userFollowerCounts = allFollows.stream()
                .filter(f -> f.getTargetType() == TargetType.USER)
                .collect(Collectors.groupingBy(Follow::getTargetId, Collectors.counting()));

        List<NetworkRecommendationResponse> candidates = new ArrayList<>();
        String qLower = (query != null && !query.isBlank()) ? query.trim().toLowerCase() : null;

        for (Map.Entry<Long, Long> entry : userFollowerCounts.entrySet()) {
            Long candidateId = entry.getKey();
            if (viewerId != null && candidateId.equals(viewerId)) continue;
            if (followedUserIds.contains(candidateId)) continue;
            if (blockedUserIds.contains(candidateId)) continue;

            String name = "Professional Member #" + candidateId;
            if (qLower != null && !name.toLowerCase().contains(qLower)) continue;

            int score = 50 + (int) Math.min(50, entry.getValue() * 5);

            candidates.add(NetworkRecommendationResponse.builder()
                    .id(candidateId)
                    .profileType(ProfileType.USER)
                    .targetType(TargetType.USER)
                    .name(name)
                    .headline("Technology Professional")
                    .avatarUrl(null)
                    .location("Global")
                    .industry("Technology")
                    .followerCount(entry.getValue())
                    .isFollowing(false)
                    .matchHighlights(List.of("Active Network Member"))
                    .recommendationReason("Popular in your professional network")
                    .score(score)
                    .build());
        }

        candidates.sort((a, b) -> {
            int cmp = Integer.compare(b.getScore(), a.getScore());
            return cmp != 0 ? cmp : Long.compare(a.getId(), b.getId());
        });

        return paginate(candidates, pageable);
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

        List<Follow> allFollows = followRepository.findAll();
        Map<Long, Long> companyFollowerCounts = allFollows.stream()
                .filter(f -> f.getTargetType() == TargetType.COMPANY)
                .collect(Collectors.groupingBy(Follow::getTargetId, Collectors.counting()));

        List<NetworkRecommendationResponse> candidates = new ArrayList<>();
        String qLower = (query != null && !query.isBlank()) ? query.trim().toLowerCase() : null;

        for (Map.Entry<Long, Long> entry : companyFollowerCounts.entrySet()) {
            Long companyId = entry.getKey();
            if (followedCompanyIds.contains(companyId)) continue;
            if (blockedCompanyIds.contains(companyId)) continue;

            String name = "Enterprise Partner #" + companyId;
            if (qLower != null && !name.toLowerCase().contains(qLower)) continue;

            int score = 60 + (int) Math.min(40, entry.getValue() * 5);

            candidates.add(NetworkRecommendationResponse.builder()
                    .id(companyId)
                    .profileType(ProfileType.COMPANY)
                    .targetType(TargetType.COMPANY)
                    .name(name)
                    .headline("Enterprise Technology Partner")
                    .avatarUrl(null)
                    .location("Global")
                    .industry("Technology")
                    .followerCount(entry.getValue())
                    .isFollowing(false)
                    .matchHighlights(List.of("Actively Hiring"))
                    .recommendationReason("Leading organization in your industry")
                    .score(score)
                    .build());
        }

        candidates.sort((a, b) -> {
            int cmp = Integer.compare(b.getScore(), a.getScore());
            return cmp != 0 ? cmp : Long.compare(a.getId(), b.getId());
        });

        return paginate(candidates, pageable);
    }

    private <T> PageResponse<T> paginate(List<T> items, Pageable pageable) {
        int page = pageable.getPageNumber();
        int size = pageable.getPageSize();
        int fromIndex = Math.min(page * size, items.size());
        int toIndex = Math.min(fromIndex + size, items.size());
        List<T> content = (fromIndex <= toIndex) ? items.subList(fromIndex, toIndex) : Collections.emptyList();

        Page<T> p = new PageImpl<>(content, pageable, items.size());
        return PageResponse.of(p);
    }
}
