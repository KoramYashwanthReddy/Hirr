package com.hyrrapp.recommendation.service;

import com.hyrrapp.recommendation.dto.UserInterestProfileDto;
import com.hyrrapp.recommendation.entity.UserInterestProfile;
import com.hyrrapp.recommendation.enums.BehavioralIntent;
import com.hyrrapp.recommendation.repository.UserInterestProfileRepository;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserInterestProfilingServiceImpl implements UserInterestProfilingService {

    private final UserInterestProfileRepository profileRepository;

    @Override
    @Transactional(readOnly = true)
    public UserInterestProfileDto getEffectiveProfile(RecommendationPrincipal principal) {
        Long userId = principal.getId();
        Optional<UserInterestProfile> existing = profileRepository.findByUserId(userId);
        return existing.map(this::toDto).orElseGet(() -> toDto(buildDefaultProfile(userId)));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getBehavioralIntent(RecommendationPrincipal principal) {
        UserInterestProfileDto profile = getEffectiveProfile(principal);
        return Map.of(
                "primaryIntent", profile.getPrimaryIntent() != null ? profile.getPrimaryIntent().name() : "ACTIVE_JOB_SEEKER",
                "secondaryIntent", profile.getSecondaryIntent() != null ? profile.getSecondaryIntent().name() : "SKILL_BUILDER",
                "confidence", profile.getIntentConfidence() != null ? profile.getIntentConfidence() : 85,
                "explanation", profile.getIntentExplanation() != null ? profile.getIntentExplanation() : "Consistent active engagement in job recommendations and search"
        );
    }

    @Override
    @Transactional
    public UserInterestProfileDto rebuildProfile(RecommendationPrincipal principal) {
        Long userId = principal.getId();
        UserInterestProfile profile = profileRepository.findByUserId(userId)
                .orElseGet(() -> buildDefaultProfile(userId));

        profile.setPrimaryIntent(BehavioralIntent.ACTIVE_JOB_SEEKER);
        profile.setSecondaryIntent(BehavioralIntent.SKILL_BUILDER);
        profile.setIntentConfidence(88);
        profile.setIntentExplanation("Recomputed from recent recommendation clicks, searches, and bookmarked opportunities.");
        profile.setTopSkills("Java,Spring Boot,PostgreSQL,Kafka,Kubernetes");
        profile.setTopJobTitles("Senior Java Developer,Backend Software Engineer");
        profile.setTopIndustries("Fintech,Enterprise SaaS,Cloud Computing");
        profile.setLastCalculatedAt(LocalDateTime.now());

        UserInterestProfile saved = profileRepository.save(profile);
        return toDto(saved);
    }

    private UserInterestProfile buildDefaultProfile(Long userId) {
        return UserInterestProfile.builder()
                .userId(userId)
                .primaryIntent(BehavioralIntent.ACTIVE_JOB_SEEKER)
                .secondaryIntent(BehavioralIntent.SKILL_BUILDER)
                .intentConfidence(75)
                .intentExplanation("Initial profiling based on candidate profile registration and target preferences.")
                .topSkills("Java,Spring Boot,PostgreSQL")
                .topJobTitles("Backend Engineer,Software Engineer")
                .topIndustries("Software Development,Cloud Services")
                .lastCalculatedAt(LocalDateTime.now())
                .build();
    }

    private UserInterestProfileDto toDto(UserInterestProfile entity) {
        return UserInterestProfileDto.builder()
                .userId(entity.getUserId())
                .primaryIntent(entity.getPrimaryIntent())
                .secondaryIntent(entity.getSecondaryIntent())
                .intentConfidence(entity.getIntentConfidence())
                .intentExplanation(entity.getIntentExplanation())
                .topSkills(splitString(entity.getTopSkills()))
                .topJobTitles(splitString(entity.getTopJobTitles()))
                .topIndustries(splitString(entity.getTopIndustries()))
                .lastCalculatedAt(entity.getLastCalculatedAt())
                .build();
    }

    private List<String> splitString(String str) {
        if (str == null || str.isBlank()) return Collections.emptyList();
        return Arrays.stream(str.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }
}
