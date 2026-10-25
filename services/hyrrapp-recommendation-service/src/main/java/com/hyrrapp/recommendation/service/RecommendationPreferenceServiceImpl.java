package com.hyrrapp.recommendation.service;

import com.hyrrapp.recommendation.dto.UserRecommendationPreferenceDto;
import com.hyrrapp.recommendation.entity.UserRecommendationPreference;
import com.hyrrapp.recommendation.enums.RecommendationCategory;
import com.hyrrapp.recommendation.repository.UserRecommendationPreferenceRepository;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationPreferenceServiceImpl implements RecommendationPreferenceService {

    private final UserRecommendationPreferenceRepository preferenceRepository;

    @Override
    @Transactional(readOnly = true)
    public UserRecommendationPreferenceDto getPreferences(RecommendationPrincipal principal) {
        Long userId = principal.getId();
        Optional<UserRecommendationPreference> existing = preferenceRepository.findByUserId(userId);
        return existing.map(this::toDto).orElseGet(() -> toDto(buildDefaultPreference(userId)));
    }

    @Override
    @Transactional
    public UserRecommendationPreferenceDto updatePreferences(RecommendationPrincipal principal, UserRecommendationPreferenceDto dto) {
        Long userId = principal.getId();
        UserRecommendationPreference pref = preferenceRepository.findByUserId(userId)
                .orElseGet(() -> buildDefaultPreference(userId));

        pref.setDiscoveryPace(dto.getDiscoveryPace() != null ? dto.getDiscoveryPace() : "BALANCED");
        pref.setIncludeRemoteOutsideCountry(Boolean.TRUE.equals(dto.getIncludeRemoteOutsideCountry()));
        pref.setNotifyOnHighConfidenceMatch(dto.getNotifyOnHighConfidenceMatch() != null ? dto.getNotifyOnHighConfidenceMatch() : true);
        pref.setMinMatchScoreThreshold(dto.getMinMatchScoreThreshold() != null ? dto.getMinMatchScoreThreshold() : 70);
        pref.setPreferredJobTypes(joinList(dto.getPreferredJobTypes()));
        pref.setPreferredLocations(joinList(dto.getPreferredLocations()));
        pref.setExcludedCategories(joinList(dto.getExcludedCategories()));

        UserRecommendationPreference saved = preferenceRepository.save(pref);
        return toDto(saved);
    }

    @Override
    @Transactional
    public UserRecommendationPreferenceDto patchPreferences(RecommendationPrincipal principal, UserRecommendationPreferenceDto dto) {
        Long userId = principal.getId();
        UserRecommendationPreference pref = preferenceRepository.findByUserId(userId)
                .orElseGet(() -> buildDefaultPreference(userId));

        if (dto.getDiscoveryPace() != null) pref.setDiscoveryPace(dto.getDiscoveryPace());
        if (dto.getIncludeRemoteOutsideCountry() != null) pref.setIncludeRemoteOutsideCountry(dto.getIncludeRemoteOutsideCountry());
        if (dto.getNotifyOnHighConfidenceMatch() != null) pref.setNotifyOnHighConfidenceMatch(dto.getNotifyOnHighConfidenceMatch());
        if (dto.getMinMatchScoreThreshold() != null) pref.setMinMatchScoreThreshold(dto.getMinMatchScoreThreshold());
        if (dto.getPreferredJobTypes() != null) pref.setPreferredJobTypes(joinList(dto.getPreferredJobTypes()));
        if (dto.getPreferredLocations() != null) pref.setPreferredLocations(joinList(dto.getPreferredLocations()));
        if (dto.getExcludedCategories() != null) pref.setExcludedCategories(joinList(dto.getExcludedCategories()));

        UserRecommendationPreference saved = preferenceRepository.save(pref);
        return toDto(saved);
    }

    @Override
    @Transactional
    public void resetPreferences(RecommendationPrincipal principal) {
        preferenceRepository.deleteByUserId(principal.getId());
    }

    @Override
    public List<String> getSupportedCategories() {
        return Arrays.stream(RecommendationCategory.values())
                .map(Enum::name)
                .collect(Collectors.toList());
    }

    @Override
    public Map<String, Object> getDefaultPreferences() {
        return Map.of(
                "discoveryPace", "BALANCED",
                "includeRemoteOutsideCountry", false,
                "notifyOnHighConfidenceMatch", true,
                "minMatchScoreThreshold", 70,
                "excludedCategories", List.of()
        );
    }

    private UserRecommendationPreference buildDefaultPreference(Long userId) {
        return UserRecommendationPreference.builder()
                .userId(userId)
                .discoveryPace("BALANCED")
                .includeRemoteOutsideCountry(false)
                .notifyOnHighConfidenceMatch(true)
                .minMatchScoreThreshold(70)
                .excludedCategories("")
                .build();
    }

    private UserRecommendationPreferenceDto toDto(UserRecommendationPreference entity) {
        return UserRecommendationPreferenceDto.builder()
                .userId(entity.getUserId())
                .discoveryPace(entity.getDiscoveryPace())
                .includeRemoteOutsideCountry(entity.getIncludeRemoteOutsideCountry())
                .notifyOnHighConfidenceMatch(entity.getNotifyOnHighConfidenceMatch())
                .minMatchScoreThreshold(entity.getMinMatchScoreThreshold())
                .preferredJobTypes(splitString(entity.getPreferredJobTypes()))
                .preferredLocations(splitString(entity.getPreferredLocations()))
                .excludedCategories(splitString(entity.getExcludedCategories()))
                .build();
    }

    private String joinList(List<String> list) {
        if (list == null || list.isEmpty()) return "";
        return String.join(",", list);
    }

    private List<String> splitString(String str) {
        if (str == null || str.isBlank()) return Collections.emptyList();
        return Arrays.stream(str.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }
}
