package com.hyrrapp.search.personalization;

import com.hyrrapp.search.personalization.dto.PersonalizationBoostResult;
import com.hyrrapp.search.personalization.dto.SearchPreferencesDto;
import com.hyrrapp.search.personalization.model.PreferenceCategory;
import com.hyrrapp.search.personalization.ranking.PersonalizedRelevanceOptimizationEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * HirrApp Unified Search Platform (HUSP) — Module 71 Test Suite
 * Personalized Search Preferences and Relevance Optimization Engine Unit Tests
 */
class PersonalizedSearchPreferencesEngineTest {

    private PersonalizedRelevanceOptimizationEngine optimizationEngine;

    @BeforeEach
    void setUp() {
        optimizationEngine = new PersonalizedRelevanceOptimizationEngine();
    }

    @Test
    @DisplayName("1. Personalization disabled returns zero boost and leaves baseline score unchanged")
    void testPersonalizationDisabledReturnsZeroBoost() {
        SearchPreferencesDto prefs = SearchPreferencesDto.builder()
                .userId(1001L)
                .personalizationEnabled(false)
                .preferredLocations(List.of("Bengaluru", "Remote"))
                .locationBoostWeight(0.5)
                .preferredSkills(List.of("Java", "Spring Boot"))
                .skillBoostWeight(0.5)
                .build();

        Map<String, Object> candidate = new HashMap<>();
        candidate.put("baselineScore", 70.0);
        candidate.put("location", "Bengaluru");
        candidate.put("skills", List.of("Java", "Spring Boot"));

        PersonalizationBoostResult result = optimizationEngine.computePersonalizationBoost(prefs, candidate, Collections.emptyMap());

        assertThat(result).isNotNull();
        assertThat(result.getTotalBoost()).isEqualTo(0.0);
        assertThat(result.getFinalAdjustedScore()).isEqualTo(70.0);
        assertThat(result.getAppliedReasons()).contains("Personalization disabled by user");
        assertThat(result.getSuppressedPreferences()).isEmpty();
    }

    @Test
    @DisplayName("2. Active preferences compute bounded positive score boost up to 20.0 points")
    void testActivePreferencesComputeBoundedBoost() {
        SearchPreferencesDto prefs = SearchPreferencesDto.builder()
                .userId(1002L)
                .personalizationEnabled(true)
                .preferredLocations(List.of("Bengaluru"))
                .locationBoostWeight(1.0)
                .preferredEmploymentTypes(List.of("FULL_TIME"))
                .employmentBoostWeight(1.0)
                .minExperienceYears(3)
                .maxExperienceYears(7)
                .experienceBoostWeight(1.0)
                .preferredSkills(List.of("Java", "Kubernetes", "PostgreSQL"))
                .skillBoostWeight(1.0)
                .preferredIndustries(List.of("Fintech", "Cloud"))
                .industryBoostWeight(1.0)
                .build();

        Map<String, Object> candidate = new HashMap<>();
        candidate.put("baselineScore", 60.0);
        candidate.put("location", "Bengaluru");
        candidate.put("employmentType", "FULL_TIME");
        candidate.put("experienceYears", 5);
        candidate.put("skills", List.of("Java", "Kubernetes", "PostgreSQL"));
        candidate.put("industry", "Fintech");

        PersonalizationBoostResult result = optimizationEngine.computePersonalizationBoost(prefs, candidate, Collections.emptyMap());

        assertThat(result).isNotNull();
        assertThat(result.getTotalBoost()).isGreaterThan(0.0);
        assertThat(result.getTotalBoost()).isLessThanOrEqualTo(20.0);
        assertThat(result.getFinalAdjustedScore()).isEqualTo(60.0 + result.getTotalBoost());
        assertThat(result.getAppliedReasons()).isNotEmpty();
    }

    @Test
    @DisplayName("3. Explicit query conditions strictly override and suppress matching saved preferences")
    void testPrecedenceRuleExplicitQueryOverridesPreference() {
        SearchPreferencesDto prefs = SearchPreferencesDto.builder()
                .userId(1003L)
                .personalizationEnabled(true)
                .preferredLocations(List.of("Bengaluru"))
                .locationBoostWeight(0.5)
                .preferredSkills(List.of("Go", "Docker"))
                .skillBoostWeight(0.5)
                .build();

        Map<String, Object> candidate = new HashMap<>();
        candidate.put("baselineScore", 50.0);
        candidate.put("location", "Hyderabad");
        candidate.put("skills", List.of("Go"));

        // User explicitly searched for location=Hyderabad
        Map<String, Object> explicitFilters = new HashMap<>();
        explicitFilters.put("location", "Hyderabad");

        PersonalizationBoostResult result = optimizationEngine.computePersonalizationBoost(prefs, candidate, explicitFilters);

        assertThat(result).isNotNull();
        // Location preference must be suppressed
        assertThat(result.getSuppressedPreferences()).contains("LOCATION");
        // Skill boost still applies
        assertThat(result.getTotalBoost()).isGreaterThan(0.0);
        assertThat(result.getAppliedReasons().stream().anyMatch(r -> r.contains("skills"))).isTrue();
    }

    @Test
    @DisplayName("4. Final score clamping never exceeds 100.0 points")
    void testFinalScoreClampedTo100() {
        SearchPreferencesDto prefs = SearchPreferencesDto.builder()
                .userId(1004L)
                .personalizationEnabled(true)
                .preferredLocations(List.of("Bengaluru"))
                .locationBoostWeight(1.0)
                .build();

        Map<String, Object> candidate = new HashMap<>();
        candidate.put("baselineScore", 95.0);
        candidate.put("location", "Bengaluru");

        PersonalizationBoostResult result = optimizationEngine.computePersonalizationBoost(prefs, candidate, Collections.emptyMap());

        assertThat(result.getFinalAdjustedScore()).isLessThanOrEqualTo(100.0);
    }

    @Test
    @DisplayName("5. Experience range validation rejects min > max")
    void testExperienceRangeValidation() {
        SearchPreferencesDto invalidPrefs = SearchPreferencesDto.builder()
                .userId(1005L)
                .personalizationEnabled(true)
                .minExperienceYears(10)
                .maxExperienceYears(5)
                .build();

        Map<String, Object> candidate = Map.of("baselineScore", 50.0);

        assertThatThrownBy(() -> optimizationEngine.computePersonalizationBoost(invalidPrefs, candidate, Collections.emptyMap()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("minExperienceYears cannot be greater than maxExperienceYears");
    }

    @Test
    @DisplayName("6. Remote-only preference provides boost when candidate is remote")
    void testRemoteOnlyPreferenceBoost() {
        SearchPreferencesDto prefs = SearchPreferencesDto.builder()
                .userId(1006L)
                .personalizationEnabled(true)
                .remoteOnly(true)
                .locationBoostWeight(0.5)
                .build();

        Map<String, Object> remoteJob = new HashMap<>();
        remoteJob.put("baselineScore", 50.0);
        remoteJob.put("location", "Remote - Anywhere");

        PersonalizationBoostResult result = optimizationEngine.computePersonalizationBoost(prefs, remoteJob, Collections.emptyMap());

        assertThat(result.getTotalBoost()).isGreaterThan(0.0);
        assertThat(result.getAppliedReasons()).anyMatch(r -> r.contains("Remote-only preference matched"));
    }

    @Test
    @DisplayName("7. Determinism: identical inputs produce identical boost and applied reasons")
    void testDeterministicExecution() {
        SearchPreferencesDto prefs = SearchPreferencesDto.builder()
                .userId(1007L)
                .personalizationEnabled(true)
                .preferredLocations(List.of("Delhi", "Mumbai"))
                .locationBoostWeight(0.3)
                .preferredSkills(List.of("Java", "AWS"))
                .skillBoostWeight(0.4)
                .build();

        Map<String, Object> candidate = new HashMap<>();
        candidate.put("baselineScore", 65.5);
        candidate.put("location", "Delhi");
        candidate.put("skills", List.of("Java"));

        PersonalizationBoostResult run1 = optimizationEngine.computePersonalizationBoost(prefs, candidate, Collections.emptyMap());
        PersonalizationBoostResult run2 = optimizationEngine.computePersonalizationBoost(prefs, candidate, Collections.emptyMap());

        assertThat(run1.getTotalBoost()).isEqualTo(run2.getTotalBoost());
        assertThat(run1.getFinalAdjustedScore()).isEqualTo(run2.getFinalAdjustedScore());
        assertThat(run1.getAppliedReasons()).containsExactlyElementsOf(run2.getAppliedReasons());
    }
}

