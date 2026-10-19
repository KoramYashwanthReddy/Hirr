package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto;
import com.hyrrapp.modules.recommendation.entity.UserRecommendationPreference;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.UserRecommendationPreferenceRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.RecommendationPreferenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationPreferenceServiceImpl implements RecommendationPreferenceService {

    private static final List<String> SUPPORTED_CATEGORIES = List.of(
            RecommendationCategory.JOBS.name(),
            RecommendationCategory.COMPANIES.name(),
            RecommendationCategory.PEOPLE.name(),
            RecommendationCategory.SKILLS.name(),
            RecommendationCategory.CAREER_GROWTH.name(),
            RecommendationCategory.SIMILAR_JOBS.name()
    );

    private final UserRecommendationPreferenceRepository preferenceRepository;
    private final RecommendationSecurityValidator securityValidator;
    private final ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;

    @Override
    @Transactional(readOnly = true)
    public RecommendationPreferencesDto getPreferences(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access recommendation preferences");
        }
        securityValidator.assertUserNotAdmin(principal);
        return getPreferences(principal.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public RecommendationPreferencesDto getPreferences(Long userId) {
        if (userId == null) {
            return buildDefaultPreferences();
        }

        return preferenceRepository.findByUserId(userId)
                .map(this::mapToDto)
                .orElseGet(this::buildDefaultPreferences);
    }

    @Override
    @Transactional
    public RecommendationPreferencesDto updatePreferences(UserPrincipal principal, RecommendationPreferencesDto dto) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to update recommendation preferences");
        }
        securityValidator.assertUserNotAdmin(principal);

        if (dto == null) {
            throw new IllegalArgumentException("Preferences payload cannot be null");
        }

        validatePreferences(dto, false);

        Long userId = principal.getId();
        UserRecommendationPreference entity = preferenceRepository.findByUserId(userId)
                .orElseGet(() -> UserRecommendationPreference.builder()
                        .userId(userId)
                        .build());

        applyFullDtoToEntity(dto, entity);
        UserRecommendationPreference saved = preferenceRepository.save(entity);

        invalidateUserCache(userId);
        log.info("Updated recommendation preferences for user #{}", userId);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public RecommendationPreferencesDto patchPreferences(UserPrincipal principal, RecommendationPreferencesDto patchDto) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to update recommendation preferences");
        }
        securityValidator.assertUserNotAdmin(principal);

        if (patchDto == null) {
            throw new IllegalArgumentException("Preferences patch payload cannot be null");
        }

        validatePreferences(patchDto, true);

        Long userId = principal.getId();
        UserRecommendationPreference entity = preferenceRepository.findByUserId(userId)
                .orElseGet(() -> UserRecommendationPreference.builder()
                        .userId(userId)
                        .build());

        applyPatchDtoToEntity(patchDto, entity);
        UserRecommendationPreference saved = preferenceRepository.save(entity);

        invalidateUserCache(userId);
        log.info("Partially updated recommendation preferences for user #{}", userId);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public void resetPreferences(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to reset recommendation preferences");
        }
        securityValidator.assertUserNotAdmin(principal);

        Long userId = principal.getId();
        preferenceRepository.findByUserId(userId).ifPresent(entity -> {
            preferenceRepository.delete(entity);
            log.info("Reset recommendation preferences to default for user #{}", userId);
        });
        invalidateUserCache(userId);
    }

    @Override
    public List<String> getSupportedCategories() {
        return SUPPORTED_CATEGORIES;
    }

    @Override
    public RecommendationPreferencesDto getDefaultPreferences() {
        return buildDefaultPreferences();
    }

    private void validatePreferences(RecommendationPreferencesDto dto, boolean isPatch) {
        if (dto.getDiscoveryPace() != null && !dto.getDiscoveryPace().isBlank()) {
            String pace = dto.getDiscoveryPace().trim().toUpperCase();
            if (!pace.equals("EXPLORATORY") && !pace.equals("BALANCED") && !pace.equals("STRICT")) {
                throw new IllegalArgumentException("Discovery pace must be EXPLORATORY, BALANCED, or STRICT");
            }
        } else if (!isPatch && dto.getDiscoveryPace() != null && dto.getDiscoveryPace().isBlank()) {
            throw new IllegalArgumentException("Discovery pace cannot be blank");
        }

        if (dto.getMinMatchScoreThreshold() != null) {
            int score = dto.getMinMatchScoreThreshold();
            if (score < 50 || score > 95) {
                throw new IllegalArgumentException("Minimum match score threshold must be between 50 and 95");
            }
        }

        if (dto.getEnabledCategories() != null) {
            validateCategoryList(dto.getEnabledCategories());
        }
        if (dto.getExcludedCategories() != null) {
            validateCategoryList(dto.getExcludedCategories());
        }
    }

    private void validateCategoryList(List<String> categories) {
        for (String cat : categories) {
            if (cat == null || cat.isBlank()) continue;
            String upper = cat.trim().toUpperCase();
            if (!SUPPORTED_CATEGORIES.contains(upper)) {
                throw new IllegalArgumentException("Unsupported recommendation category: " + cat);
            }
        }
    }

    private RecommendationPreferencesDto mapToDto(UserRecommendationPreference entity) {
        List<String> excluded = parseDelimited(entity.getExcludedCategories());
        List<String> enabled = SUPPORTED_CATEGORIES.stream()
                .filter(cat -> !excluded.contains(cat))
                .collect(Collectors.toList());

        return RecommendationPreferencesDto.builder()
                .discoveryPace(entity.getDiscoveryPace() != null ? entity.getDiscoveryPace() : "BALANCED")
                .includeRemoteOutsideCountry(Boolean.TRUE.equals(entity.getIncludeRemoteOutsideCountry()))
                .notifyOnHighConfidenceMatch(Boolean.TRUE.equals(entity.getNotifyOnHighConfidenceMatch()))
                .minMatchScoreThreshold(entity.getMinMatchScoreThreshold() != null ? entity.getMinMatchScoreThreshold() : 70)
                .preferredJobTypes(parseDelimited(entity.getPreferredJobTypes()))
                .preferredLocations(parseDelimited(entity.getPreferredLocations()))
                .excludedCategories(excluded)
                .enabledCategories(enabled)
                .build();
    }

    private void applyFullDtoToEntity(RecommendationPreferencesDto dto, UserRecommendationPreference entity) {
        if (dto.getDiscoveryPace() != null && !dto.getDiscoveryPace().isBlank()) {
            entity.setDiscoveryPace(dto.getDiscoveryPace().trim().toUpperCase());
        }
        if (dto.getIncludeRemoteOutsideCountry() != null) {
            entity.setIncludeRemoteOutsideCountry(dto.getIncludeRemoteOutsideCountry());
        }
        if (dto.getNotifyOnHighConfidenceMatch() != null) {
            entity.setNotifyOnHighConfidenceMatch(dto.getNotifyOnHighConfidenceMatch());
        }
        if (dto.getMinMatchScoreThreshold() != null) {
            entity.setMinMatchScoreThreshold(dto.getMinMatchScoreThreshold());
        }
        entity.setPreferredJobTypes(formatDelimited(dto.getPreferredJobTypes()));
        entity.setPreferredLocations(formatDelimited(dto.getPreferredLocations()));

        if (dto.getEnabledCategories() != null) {
            List<String> enabledUpper = dto.getEnabledCategories().stream()
                    .map(String::trim)
                    .map(String::toUpperCase)
                    .collect(Collectors.toList());
            List<String> excluded = SUPPORTED_CATEGORIES.stream()
                    .filter(c -> !enabledUpper.contains(c))
                    .collect(Collectors.toList());
            entity.setExcludedCategories(formatDelimited(excluded));
        } else {
            entity.setExcludedCategories(formatDelimited(dto.getExcludedCategories()));
        }
    }

    private void applyPatchDtoToEntity(RecommendationPreferencesDto patchDto, UserRecommendationPreference entity) {
        if (patchDto.getDiscoveryPace() != null && !patchDto.getDiscoveryPace().isBlank()) {
            entity.setDiscoveryPace(patchDto.getDiscoveryPace().trim().toUpperCase());
        }
        if (patchDto.getIncludeRemoteOutsideCountry() != null) {
            entity.setIncludeRemoteOutsideCountry(patchDto.getIncludeRemoteOutsideCountry());
        }
        if (patchDto.getNotifyOnHighConfidenceMatch() != null) {
            entity.setNotifyOnHighConfidenceMatch(patchDto.getNotifyOnHighConfidenceMatch());
        }
        if (patchDto.getMinMatchScoreThreshold() != null) {
            entity.setMinMatchScoreThreshold(patchDto.getMinMatchScoreThreshold());
        }
        if (patchDto.getPreferredJobTypes() != null) {
            entity.setPreferredJobTypes(formatDelimited(patchDto.getPreferredJobTypes()));
        }
        if (patchDto.getPreferredLocations() != null) {
            entity.setPreferredLocations(formatDelimited(patchDto.getPreferredLocations()));
        }
        if (patchDto.getEnabledCategories() != null) {
            List<String> enabledUpper = patchDto.getEnabledCategories().stream()
                    .map(String::trim)
                    .map(String::toUpperCase)
                    .collect(Collectors.toList());
            List<String> excluded = SUPPORTED_CATEGORIES.stream()
                    .filter(c -> !enabledUpper.contains(c))
                    .collect(Collectors.toList());
            entity.setExcludedCategories(formatDelimited(excluded));
        } else if (patchDto.getExcludedCategories() != null) {
            entity.setExcludedCategories(formatDelimited(patchDto.getExcludedCategories()));
        }
    }

    private RecommendationPreferencesDto buildDefaultPreferences() {
        return RecommendationPreferencesDto.builder()
                .discoveryPace("BALANCED")
                .includeRemoteOutsideCountry(false)
                .notifyOnHighConfidenceMatch(true)
                .minMatchScoreThreshold(70)
                .preferredJobTypes(new ArrayList<>())
                .preferredLocations(new ArrayList<>())
                .excludedCategories(new ArrayList<>())
                .enabledCategories(new ArrayList<>(SUPPORTED_CATEGORIES))
                .build();
    }

    private List<String> parseDelimited(String value) {
        if (value == null || value.isBlank()) {
            return new ArrayList<>();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    private String formatDelimited(List<String> list) {
        if (list == null || list.isEmpty()) {
            return null;
        }
        return list.stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .collect(Collectors.joining(","));
    }

    private void invalidateUserCache(Long userId) {
        CacheInvalidationService cacheService = cacheInvalidationServiceProvider.getIfAvailable();
        if (cacheService != null && userId != null) {
            cacheService.invalidateUserDashboard(userId);
            cacheService.invalidateJobRecommendations(userId);
            cacheService.invalidateCompanyRecommendations(userId);
            cacheService.invalidatePeopleRecommendations(userId);
            cacheService.invalidateSkillRecommendations(userId);
            cacheService.invalidateUnifiedFeed(userId);
            cacheService.invalidateUserInterestProfile(userId);
        }
    }
}
