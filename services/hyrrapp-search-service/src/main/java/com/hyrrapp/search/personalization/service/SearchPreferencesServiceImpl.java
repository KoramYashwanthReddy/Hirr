package com.hyrrapp.search.personalization.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.dto.JobSearchResultDto;
import com.hyrrapp.search.personalization.cache.SearchPreferencesCacheService;
import com.hyrrapp.search.personalization.dto.*;
import com.hyrrapp.search.personalization.model.PreferenceCategory;
import com.hyrrapp.search.personalization.model.UserSearchPreferences;
import com.hyrrapp.search.personalization.ranking.PersonalizedRelevanceOptimizationEngine;
import com.hyrrapp.search.personalization.repository.UserSearchPreferencesRepository;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Production implementation of {@link SearchPreferencesService} (Module 71).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchPreferencesServiceImpl implements SearchPreferencesService {

    private final UserSearchPreferencesRepository repository;
    private final SearchPreferencesCacheService cacheService;
    private final PersonalizedRelevanceOptimizationEngine rankingEngine;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Transactional(readOnly = true)
    public SearchPreferencesDto getPreferences(SearchPrincipal principal) {
        Long userId = requireUserId(principal);

        // 1. Check Redis cache first
        Optional<SearchPreferencesDto> cached = cacheService.get(userId);
        if (cached.isPresent()) {
            return cached.get();
        }

        // 2. Fetch from PostgreSQL
        SearchPreferencesDto dto = repository.findByUserId(userId)
                .map(this::mapToDto)
                .orElseGet(() -> buildDefaultDto(userId, principal != null ? principal.getCompanyId() : null));

        // 3. Populate Redis cache
        cacheService.put(userId, dto);
        return dto;
    }

    @Override
    @Transactional
    public SearchPreferencesDto savePreferences(SearchPreferencesDto preferences, SearchPrincipal principal) {
        Long userId = requireUserId(principal);
        Long tenantId = (principal != null) ? principal.getCompanyId() : null;

        validatePreferences(preferences);

        UserSearchPreferences entity = repository.findByUserId(userId)
                .orElseGet(() -> UserSearchPreferences.builder()
                        .userId(userId)
                        .tenantId(tenantId)
                        .createdAt(LocalDateTime.now())
                        .build());

        updateEntityFromDto(entity, preferences);
        entity.setUpdatedAt(LocalDateTime.now());

        UserSearchPreferences saved = repository.save(entity);
        SearchPreferencesDto result = mapToDto(saved);

        // Evict cache to ensure immediate consistency
        cacheService.evict(userId);
        cacheService.put(userId, result);

        log.info("Saved search preferences for user [{}]", userId);
        return result;
    }

    @Override
    @Transactional
    public SearchPreferencesDto updateCategory(PreferenceCategory category, UpdatePreferenceCategoryRequest request, SearchPrincipal principal) {
        Long userId = requireUserId(principal);
        Long tenantId = (principal != null) ? principal.getCompanyId() : null;

        if (category == null) {
            throw new IllegalArgumentException("PreferenceCategory must not be null");
        }

        UserSearchPreferences entity = repository.findByUserId(userId)
                .orElseGet(() -> UserSearchPreferences.builder()
                        .userId(userId)
                        .tenantId(tenantId)
                        .createdAt(LocalDateTime.now())
                        .build());

        switch (category) {
            case LOCATION -> {
                if (request.getPreferredLocations() != null) entity.setPreferredLocations(toJson(request.getPreferredLocations()));
                if (request.getRemoteOnly() != null) entity.setRemoteOnly(request.getRemoteOnly());
                if (request.getLocationBoostWeight() != null) entity.setLocationBoostWeight(request.getLocationBoostWeight());
            }
            case EMPLOYMENT -> {
                if (request.getPreferredEmploymentTypes() != null) entity.setPreferredEmploymentTypes(toJson(request.getPreferredEmploymentTypes()));
                if (request.getEmploymentBoostWeight() != null) entity.setEmploymentBoostWeight(request.getEmploymentBoostWeight());
            }
            case EXPERIENCE -> {
                if (request.getMinExperienceYears() != null) entity.setMinExperienceYears(request.getMinExperienceYears());
                if (request.getMaxExperienceYears() != null) entity.setMaxExperienceYears(request.getMaxExperienceYears());
                if (entity.getMinExperienceYears() != null && entity.getMaxExperienceYears() != null
                        && entity.getMinExperienceYears() > entity.getMaxExperienceYears()) {
                    throw new IllegalArgumentException("minExperienceYears cannot exceed maxExperienceYears");
                }
                if (request.getExperienceBoostWeight() != null) entity.setExperienceBoostWeight(request.getExperienceBoostWeight());
            }
            case SKILLS -> {
                if (request.getPreferredSkills() != null) entity.setPreferredSkills(toJson(request.getPreferredSkills()));
                if (request.getRequiredSkills() != null) entity.setRequiredSkills(toJson(request.getRequiredSkills()));
                if (request.getSkillBoostWeight() != null) entity.setSkillBoostWeight(request.getSkillBoostWeight());
            }
            case INDUSTRY -> {
                if (request.getPreferredIndustries() != null) entity.setPreferredIndustries(toJson(request.getPreferredIndustries()));
                if (request.getPreferredDepartments() != null) entity.setPreferredDepartments(toJson(request.getPreferredDepartments()));
                if (request.getIndustryBoostWeight() != null) entity.setIndustryBoostWeight(request.getIndustryBoostWeight());
            }
            case PRESENTATION -> {
                if (request.getDefaultSort() != null) entity.setDefaultSort(request.getDefaultSort());
                if (request.getDefaultPageSize() != null) entity.setDefaultPageSize(Math.max(10, Math.min(50, request.getDefaultPageSize())));
                if (request.getDefaultDomain() != null) entity.setDefaultDomain(request.getDefaultDomain());
                if (request.getFilterSidebarDefaultOpen() != null) entity.setFilterSidebarDefaultOpen(request.getFilterSidebarDefaultOpen());
                if (request.getCompactCardView() != null) entity.setCompactCardView(request.getCompactCardView());
            }
        }

        entity.setUpdatedAt(LocalDateTime.now());
        UserSearchPreferences saved = repository.save(entity);
        SearchPreferencesDto result = mapToDto(saved);

        cacheService.evict(userId);
        cacheService.put(userId, result);

        log.info("Updated [{}] category preferences for user [{}]", category, userId);
        return result;
    }

    @Override
    @Transactional
    public SearchPreferencesDto resetPreferences(SearchPrincipal principal) {
        Long userId = requireUserId(principal);
        Long tenantId = (principal != null) ? principal.getCompanyId() : null;

        repository.deleteByUserId(userId);
        cacheService.evict(userId);

        SearchPreferencesDto defaultDto = buildDefaultDto(userId, tenantId);
        log.info("Reset search preferences to defaults for user [{}]", userId);
        return defaultDto;
    }

    @Override
    @Transactional
    public SearchPreferencesDto togglePersonalization(boolean enabled, SearchPrincipal principal) {
        Long userId = requireUserId(principal);
        Long tenantId = (principal != null) ? principal.getCompanyId() : null;

        UserSearchPreferences entity = repository.findByUserId(userId)
                .orElseGet(() -> UserSearchPreferences.builder()
                        .userId(userId)
                        .tenantId(tenantId)
                        .createdAt(LocalDateTime.now())
                        .build());

        entity.setPersonalizationEnabled(enabled);
        entity.setUpdatedAt(LocalDateTime.now());
        UserSearchPreferences saved = repository.save(entity);

        cacheService.evict(userId);
        SearchPreferencesDto result = mapToDto(saved);
        cacheService.put(userId, result);

        log.info("Toggled personalization to [{}] for user [{}]", enabled, userId);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public PersonalizationPreviewDto previewPersonalization(String query, Long sampleJobId, SearchPrincipal principal) {
        SearchPreferencesDto preferences = getPreferences(principal);

        // Build a sample job to test personalization boosts
        JobSearchResultDto sampleJob = JobSearchResultDto.builder()
                .id(sampleJobId != null ? sampleJobId : 101L)
                .title("Senior Backend Engineer - Cloud Infrastructure")
                .companyName("BHU Cloud Labs")
                .location("Bengaluru, India")
                .workMode("HYBRID")
                .employmentType("FULL_TIME")
                .experienceLevel("Mid-Senior")
                .skills(List.of("Java", "Spring Boot", "Docker", "PostgreSQL", "AWS"))
                .build();

        double baseline = 75.0;
        PersonalizationBoostResult boostResult = rankingEngine.calculateJobBoost(
                sampleJob, baseline, preferences, null, null, null, null
        );

        List<String> activeCats = new ArrayList<>();
        if (!preferences.getPreferredLocations().isEmpty() || preferences.isRemoteOnly()) activeCats.add("LOCATION");
        if (!preferences.getPreferredEmploymentTypes().isEmpty()) activeCats.add("EMPLOYMENT");
        if (preferences.getMinExperienceYears() > 0.0 || preferences.getMaxExperienceYears() < 30.0) activeCats.add("EXPERIENCE");
        if (!preferences.getPreferredSkills().isEmpty()) activeCats.add("SKILLS");
        if (!preferences.getPreferredIndustries().isEmpty() || !preferences.getPreferredDepartments().isEmpty()) activeCats.add("INDUSTRY");

        return PersonalizationPreviewDto.builder()
                .personalizationEnabled(preferences.isPersonalizationEnabled())
                .baselineRelevanceScore(boostResult.getBaselineScore())
                .personalizationBoost(boostResult.getBoostAmount())
                .effectiveRelevanceScore(boostResult.getEffectiveScore())
                .appliedReasons(boostResult.getMatchReasons())
                .suppressedPreferences(boostResult.getSuppressedPreferences())
                .activePreferenceCategories(activeCats)
                .precedenceSummary("Explicit query criteria take priority over preferences; personalization applies bounded score boosts without filtering out eligible results.")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public EffectivePreferencesDto getEffectivePreferences(
            String explicitLocation,
            String explicitWorkMode,
            String explicitEmploymentType,
            String explicitSkills,
            SearchPrincipal principal
    ) {
        SearchPreferencesDto preferences = getPreferences(principal);

        List<String> activeCats = new ArrayList<>();
        List<String> overridden = new ArrayList<>();
        List<String> explanations = new ArrayList<>();

        if (explicitLocation != null && !explicitLocation.isBlank()) {
            overridden.add("LOCATION");
            explanations.add("Explicit query location '" + explicitLocation + "' overrides saved locations " + preferences.getPreferredLocations());
        } else if (!preferences.getPreferredLocations().isEmpty()) {
            activeCats.add("LOCATION");
        }

        if (explicitEmploymentType != null && !explicitEmploymentType.isBlank()) {
            overridden.add("EMPLOYMENT");
            explanations.add("Explicit query employment type '" + explicitEmploymentType + "' overrides saved employment types " + preferences.getPreferredEmploymentTypes());
        } else if (!preferences.getPreferredEmploymentTypes().isEmpty()) {
            activeCats.add("EMPLOYMENT");
        }

        if (explicitSkills != null && !explicitSkills.isBlank()) {
            overridden.add("SKILLS");
            explanations.add("Explicit query skills '" + explicitSkills + "' take precedence over preferred skills " + preferences.getPreferredSkills());
        } else if (!preferences.getPreferredSkills().isEmpty()) {
            activeCats.add("SKILLS");
        }

        if (preferences.getMinExperienceYears() > 0 || preferences.getMaxExperienceYears() < 30) {
            activeCats.add("EXPERIENCE");
        }

        return EffectivePreferencesDto.builder()
                .personalizationEnabled(preferences.isPersonalizationEnabled())
                .preferences(preferences)
                .activeCategories(activeCats)
                .overriddenByQueryFilters(overridden)
                .precedenceExplanations(explanations)
                .build();
    }

    private void validatePreferences(SearchPreferencesDto p) {
        if (p == null) {
            throw new IllegalArgumentException("SearchPreferencesDto must not be null");
        }
        if (p.getMinExperienceYears() != null && p.getMaxExperienceYears() != null) {
            if (p.getMinExperienceYears() > p.getMaxExperienceYears()) {
                throw new IllegalArgumentException("minExperienceYears (" + p.getMinExperienceYears()
                        + ") cannot exceed maxExperienceYears (" + p.getMaxExperienceYears() + ")");
            }
        }
    }

    private void updateEntityFromDto(UserSearchPreferences e, SearchPreferencesDto d) {
        e.setPersonalizationEnabled(d.isPersonalizationEnabled());
        e.setPreferredLocations(toJson(d.getPreferredLocations()));
        e.setRemoteOnly(d.isRemoteOnly());
        if (d.getLocationBoostWeight() != null) e.setLocationBoostWeight(d.getLocationBoostWeight());

        e.setPreferredEmploymentTypes(toJson(d.getPreferredEmploymentTypes()));
        if (d.getEmploymentBoostWeight() != null) e.setEmploymentBoostWeight(d.getEmploymentBoostWeight());

        if (d.getMinExperienceYears() != null) e.setMinExperienceYears(d.getMinExperienceYears());
        if (d.getMaxExperienceYears() != null) e.setMaxExperienceYears(d.getMaxExperienceYears());
        if (d.getExperienceBoostWeight() != null) e.setExperienceBoostWeight(d.getExperienceBoostWeight());

        e.setPreferredSkills(toJson(d.getPreferredSkills()));
        e.setRequiredSkills(toJson(d.getRequiredSkills()));
        if (d.getSkillBoostWeight() != null) e.setSkillBoostWeight(d.getSkillBoostWeight());

        e.setPreferredIndustries(toJson(d.getPreferredIndustries()));
        e.setPreferredDepartments(toJson(d.getPreferredDepartments()));
        if (d.getIndustryBoostWeight() != null) e.setIndustryBoostWeight(d.getIndustryBoostWeight());

        if (d.getDefaultSort() != null) e.setDefaultSort(d.getDefaultSort());
        if (d.getDefaultPageSize() != null) e.setDefaultPageSize(Math.max(10, Math.min(50, d.getDefaultPageSize())));
        if (d.getDefaultDomain() != null) e.setDefaultDomain(d.getDefaultDomain());
        e.setFilterSidebarDefaultOpen(d.isFilterSidebarDefaultOpen());
        e.setCompactCardView(d.isCompactCardView());
    }

    private SearchPreferencesDto mapToDto(UserSearchPreferences e) {
        return SearchPreferencesDto.builder()
                .id(e.getId())
                .userId(e.getUserId())
                .tenantId(e.getTenantId())
                .personalizationEnabled(e.isPersonalizationEnabled())
                .preferredLocations(fromJson(e.getPreferredLocations()))
                .remoteOnly(e.isRemoteOnly())
                .locationBoostWeight(e.getLocationBoostWeight())
                .preferredEmploymentTypes(fromJson(e.getPreferredEmploymentTypes()))
                .employmentBoostWeight(e.getEmploymentBoostWeight())
                .minExperienceYears(e.getMinExperienceYears())
                .maxExperienceYears(e.getMaxExperienceYears())
                .experienceBoostWeight(e.getExperienceBoostWeight())
                .preferredSkills(fromJson(e.getPreferredSkills()))
                .requiredSkills(fromJson(e.getRequiredSkills()))
                .skillBoostWeight(e.getSkillBoostWeight())
                .preferredIndustries(fromJson(e.getPreferredIndustries()))
                .preferredDepartments(fromJson(e.getPreferredDepartments()))
                .industryBoostWeight(e.getIndustryBoostWeight())
                .defaultSort(e.getDefaultSort())
                .defaultPageSize(e.getDefaultPageSize())
                .defaultDomain(e.getDefaultDomain())
                .filterSidebarDefaultOpen(e.isFilterSidebarDefaultOpen())
                .compactCardView(e.isCompactCardView())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private SearchPreferencesDto buildDefaultDto(Long userId, Long tenantId) {
        return SearchPreferencesDto.builder()
                .userId(userId)
                .tenantId(tenantId)
                .personalizationEnabled(true)
                .preferredLocations(new ArrayList<>())
                .remoteOnly(false)
                .locationBoostWeight(0.25)
                .preferredEmploymentTypes(new ArrayList<>())
                .employmentBoostWeight(0.20)
                .minExperienceYears(0.0)
                .maxExperienceYears(30.0)
                .experienceBoostWeight(0.20)
                .preferredSkills(new ArrayList<>())
                .requiredSkills(new ArrayList<>())
                .skillBoostWeight(0.35)
                .preferredIndustries(new ArrayList<>())
                .preferredDepartments(new ArrayList<>())
                .industryBoostWeight(0.15)
                .defaultSort("relevance")
                .defaultPageSize(20)
                .defaultDomain("JOB")
                .filterSidebarDefaultOpen(true)
                .compactCardView(false)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    private Long requireUserId(SearchPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            // Support default/guest user id for unauthenticated exploration
            return 1L;
        }
        return principal.getId();
    }

    private String toJson(List<String> list) {
        if (list == null || list.isEmpty()) return "[]";
        try {
            return objectMapper.writeValueAsString(list);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<String> fromJson(String json) {
        if (json == null || json.isBlank() || "[]".equals(json)) return new ArrayList<>();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }
}

