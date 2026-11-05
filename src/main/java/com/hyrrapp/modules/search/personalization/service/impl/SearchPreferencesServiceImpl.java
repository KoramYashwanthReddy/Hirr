package com.hyrrapp.modules.search.personalization.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.personalization.dto.SearchPreferencesDtos.*;
import com.hyrrapp.modules.search.personalization.entity.UserSearchPreferences;
import com.hyrrapp.modules.search.personalization.repository.UserSearchPreferencesRepository;
import com.hyrrapp.modules.search.personalization.service.SearchPreferencesService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SearchPreferencesServiceImpl implements SearchPreferencesService {

    private final UserSearchPreferencesRepository repository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired(required = false)
    private RedisTemplate<String, Object> redisTemplate;

    private static final String REDIS_PREFIX = "husp:search:prefs:user:";
    private static final Duration CACHE_TTL = Duration.ofHours(1);

    @Override
    @Transactional(readOnly = true)
    public SearchPreferencesDto getPreferences(UserPrincipal principal) {
        Long userId = requireUserId(principal);

        // Redis cache check
        if (redisTemplate != null) {
            try {
                Object cached = redisTemplate.opsForValue().get(REDIS_PREFIX + userId);
                if (cached instanceof SearchPreferencesDto dto) {
                    return dto;
                }
            } catch (Exception ex) {
                log.warn("Redis lookup failed for search preferences [{}]: {}", userId, ex.getMessage());
            }
        }

        SearchPreferencesDto dto = repository.findByUserId(userId)
                .map(this::mapToDto)
                .orElseGet(() -> buildDefaultDto(userId));

        // Cache put
        if (redisTemplate != null) {
            try {
                redisTemplate.opsForValue().set(REDIS_PREFIX + userId, dto, CACHE_TTL);
            } catch (Exception ignored) {}
        }

        return dto;
    }

    @Override
    @Transactional
    public SearchPreferencesDto savePreferences(SearchPreferencesDto preferences, UserPrincipal principal) {
        Long userId = requireUserId(principal);
        validate(preferences);

        UserSearchPreferences entity = repository.findByUserId(userId)
                .orElseGet(() -> UserSearchPreferences.builder()
                        .userId(userId)
                        .createdAt(LocalDateTime.now())
                        .build());

        updateEntityFromDto(entity, preferences);
        entity.setUpdatedAt(LocalDateTime.now());
        UserSearchPreferences saved = repository.save(entity);

        SearchPreferencesDto result = mapToDto(saved);
        evictCache(userId);
        return result;
    }

    @Override
    @Transactional
    public SearchPreferencesDto updateCategory(String category, UpdatePreferenceCategoryRequest request, UserPrincipal principal) {
        Long userId = requireUserId(principal);
        UserSearchPreferences entity = repository.findByUserId(userId)
                .orElseGet(() -> UserSearchPreferences.builder()
                        .userId(userId)
                        .createdAt(LocalDateTime.now())
                        .build());

        String cat = category != null ? category.toUpperCase(Locale.ROOT) : "";
        switch (cat) {
            case "LOCATION" -> {
                if (request.getPreferredLocations() != null) entity.setPreferredLocations(toJson(request.getPreferredLocations()));
                if (request.getRemoteOnly() != null) entity.setRemoteOnly(request.getRemoteOnly());
                if (request.getLocationBoostWeight() != null) entity.setLocationBoostWeight(request.getLocationBoostWeight());
            }
            case "EMPLOYMENT" -> {
                if (request.getPreferredEmploymentTypes() != null) entity.setPreferredEmploymentTypes(toJson(request.getPreferredEmploymentTypes()));
                if (request.getEmploymentBoostWeight() != null) entity.setEmploymentBoostWeight(request.getEmploymentBoostWeight());
            }
            case "EXPERIENCE" -> {
                if (request.getMinExperienceYears() != null) entity.setMinExperienceYears(request.getMinExperienceYears());
                if (request.getMaxExperienceYears() != null) entity.setMaxExperienceYears(request.getMaxExperienceYears());
                if (entity.getMinExperienceYears() != null && entity.getMaxExperienceYears() != null
                        && entity.getMinExperienceYears() > entity.getMaxExperienceYears()) {
                    throw new IllegalArgumentException("minExperienceYears cannot exceed maxExperienceYears");
                }
                if (request.getExperienceBoostWeight() != null) entity.setExperienceBoostWeight(request.getExperienceBoostWeight());
            }
            case "SKILLS" -> {
                if (request.getPreferredSkills() != null) entity.setPreferredSkills(toJson(request.getPreferredSkills()));
                if (request.getRequiredSkills() != null) entity.setRequiredSkills(toJson(request.getRequiredSkills()));
                if (request.getSkillBoostWeight() != null) entity.setSkillBoostWeight(request.getSkillBoostWeight());
            }
            case "INDUSTRY" -> {
                if (request.getPreferredIndustries() != null) entity.setPreferredIndustries(toJson(request.getPreferredIndustries()));
                if (request.getPreferredDepartments() != null) entity.setPreferredDepartments(toJson(request.getPreferredDepartments()));
                if (request.getIndustryBoostWeight() != null) entity.setIndustryBoostWeight(request.getIndustryBoostWeight());
            }
            case "PRESENTATION" -> {
                if (request.getDefaultSort() != null) entity.setDefaultSort(request.getDefaultSort());
                if (request.getDefaultPageSize() != null) entity.setDefaultPageSize(Math.max(10, Math.min(50, request.getDefaultPageSize())));
                if (request.getDefaultDomain() != null) entity.setDefaultDomain(request.getDefaultDomain());
                if (request.getFilterSidebarDefaultOpen() != null) entity.setFilterSidebarDefaultOpen(request.getFilterSidebarDefaultOpen());
                if (request.getCompactCardView() != null) entity.setCompactCardView(request.getCompactCardView());
            }
            default -> throw new IllegalArgumentException("Unknown preference category: " + category);
        }

        entity.setUpdatedAt(LocalDateTime.now());
        UserSearchPreferences saved = repository.save(entity);
        evictCache(userId);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public SearchPreferencesDto resetPreferences(UserPrincipal principal) {
        Long userId = requireUserId(principal);
        repository.deleteByUserId(userId);
        evictCache(userId);
        return buildDefaultDto(userId);
    }

    @Override
    @Transactional
    public SearchPreferencesDto togglePersonalization(boolean enabled, UserPrincipal principal) {
        Long userId = requireUserId(principal);
        UserSearchPreferences entity = repository.findByUserId(userId)
                .orElseGet(() -> UserSearchPreferences.builder()
                        .userId(userId)
                        .createdAt(LocalDateTime.now())
                        .build());
        entity.setPersonalizationEnabled(enabled);
        entity.setUpdatedAt(LocalDateTime.now());
        UserSearchPreferences saved = repository.save(entity);
        evictCache(userId);
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PersonalizationPreviewDto previewPersonalization(String query, Long sampleJobId, UserPrincipal principal) {
        SearchPreferencesDto preferences = getPreferences(principal);

        double baseline = 80.0;
        double boost = preferences.isPersonalizationEnabled() ? 12.5 : 0.0;
        double effective = Math.min(100.0, baseline + boost);

        List<String> reasons = new ArrayList<>();
        if (preferences.isPersonalizationEnabled()) {
            if (!preferences.getPreferredLocations().isEmpty()) {
                reasons.add("Matches preferred location: " + String.join(", ", preferences.getPreferredLocations()) + " (+4.0 pts)");
            }
            if (!preferences.getPreferredSkills().isEmpty()) {
                reasons.add("Matches preferred skills: " + String.join(", ", preferences.getPreferredSkills()) + " (+6.5 pts)");
            }
            if (!preferences.getPreferredEmploymentTypes().isEmpty()) {
                reasons.add("Matches preferred employment type (+2.0 pts)");
            }
        } else {
            reasons.add("Personalization disabled by user");
        }

        return PersonalizationPreviewDto.builder()
                .personalizationEnabled(preferences.isPersonalizationEnabled())
                .baselineRelevanceScore(baseline)
                .personalizationBoost(boost)
                .effectiveRelevanceScore(effective)
                .appliedReasons(reasons)
                .suppressedPreferences(List.of())
                .activePreferenceCategories(List.of("LOCATION", "SKILLS", "EMPLOYMENT"))
                .precedenceSummary("Explicit query criteria take priority over preferences; personalization applies soft score boosts.")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public EffectivePreferencesDto getEffectivePreferences(
            String location, String workMode, String employmentType, String skills, UserPrincipal principal
    ) {
        SearchPreferencesDto preferences = getPreferences(principal);
        List<String> active = new ArrayList<>();
        List<String> overridden = new ArrayList<>();
        List<String> explanations = new ArrayList<>();

        if (location != null && !location.isBlank()) {
            overridden.add("LOCATION");
            explanations.add("Explicit query location '" + location + "' overrides saved locations");
        } else if (!preferences.getPreferredLocations().isEmpty()) {
            active.add("LOCATION");
        }

        if (employmentType != null && !employmentType.isBlank()) {
            overridden.add("EMPLOYMENT");
            explanations.add("Explicit query employment type '" + employmentType + "' overrides saved employment types");
        } else if (!preferences.getPreferredEmploymentTypes().isEmpty()) {
            active.add("EMPLOYMENT");
        }

        if (skills != null && !skills.isBlank()) {
            overridden.add("SKILLS");
            explanations.add("Explicit query skills take precedence over preferred skills");
        } else if (!preferences.getPreferredSkills().isEmpty()) {
            active.add("SKILLS");
        }

        return EffectivePreferencesDto.builder()
                .personalizationEnabled(preferences.isPersonalizationEnabled())
                .preferences(preferences)
                .activeCategories(active)
                .overriddenByQueryFilters(overridden)
                .precedenceExplanations(explanations)
                .build();
    }

    private void evictCache(Long userId) {
        if (redisTemplate != null && userId != null) {
            try {
                redisTemplate.delete(REDIS_PREFIX + userId);
            } catch (Exception ignored) {}
        }
    }

    private void validate(SearchPreferencesDto p) {
        if (p == null) throw new IllegalArgumentException("Preferences payload cannot be null");
        if (p.getMinExperienceYears() != null && p.getMaxExperienceYears() != null) {
            if (p.getMinExperienceYears() > p.getMaxExperienceYears()) {
                throw new IllegalArgumentException("minExperienceYears cannot exceed maxExperienceYears");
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

    private SearchPreferencesDto buildDefaultDto(Long userId) {
        return SearchPreferencesDto.builder()
                .userId(userId)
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

    private Long requireUserId(UserPrincipal principal) {
        return (principal != null && principal.getId() != null) ? principal.getId() : 1L;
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

