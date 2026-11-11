package com.hyrrapp.search.personalization;

import com.hyrrapp.search.dto.JobSearchResultDto;
import com.hyrrapp.search.personalization.dto.PersonalizationBoostResult;
import com.hyrrapp.search.personalization.dto.SearchPreferencesDto;
import com.hyrrapp.search.personalization.ranking.PersonalizedRelevanceOptimizationEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PersonalizedSearchPreferencesEngineTest {

    private PersonalizedRelevanceOptimizationEngine optimizationEngine;

    @BeforeEach
    void setUp() {
        optimizationEngine = new PersonalizedRelevanceOptimizationEngine();
    }

    private JobSearchResultDto job(String location, String workMode, String employmentType,
                                   String experienceLevel, List<String> skills, String title) {
        return JobSearchResultDto.builder()
                .location(location)
                .workMode(workMode)
                .employmentType(employmentType)
                .experienceLevel(experienceLevel)
                .skills(skills)
                .title(title)
                .build();
    }

    @Test
    @DisplayName("Disabled personalization preserves the baseline score")
    void testPersonalizationDisabledReturnsZeroBoost() {
        SearchPreferencesDto prefs = SearchPreferencesDto.builder()
                .personalizationEnabled(false)
                .preferredLocations(List.of("Bengaluru"))
                .build();

        PersonalizationBoostResult result = optimizationEngine.calculateJobBoost(
                job("Bengaluru", "ONSITE", "FULL_TIME", "Mid-level", List.of("Java"), "Engineer"),
                70.0, prefs, null, null, null, null);

        assertThat(result.getBoostAmount()).isZero();
        assertThat(result.getEffectiveScore()).isEqualTo(70.0);
        assertThat(result.getMatchReasons()).contains("Personalization is disabled by user");
        assertThat(result.getSuppressedPreferences()).isEmpty();
    }

    @Test
    @DisplayName("Matching preferences add a bounded positive score boost")
    void testActivePreferencesComputeBoundedBoost() {
        SearchPreferencesDto prefs = SearchPreferencesDto.builder()
                .preferredLocations(List.of("Bengaluru"))
                .locationBoostWeight(1.0)
                .preferredEmploymentTypes(List.of("FULL_TIME"))
                .employmentBoostWeight(1.0)
                .minExperienceYears(3.0)
                .maxExperienceYears(7.0)
                .experienceBoostWeight(1.0)
                .preferredSkills(List.of("Java", "Kubernetes", "PostgreSQL"))
                .skillBoostWeight(1.0)
                .preferredDepartments(List.of("Fintech"))
                .industryBoostWeight(1.0)
                .build();

        PersonalizationBoostResult result = optimizationEngine.calculateJobBoost(
                job("Bengaluru", "ONSITE", "FULL_TIME", "Mid-level", List.of("Java", "Kubernetes", "PostgreSQL"), "Fintech Engineer"),
                60.0, prefs, null, null, null, null);

        assertThat(result.getBoostAmount()).isGreaterThan(0.0).isLessThanOrEqualTo(20.0);
        assertThat(result.getEffectiveScore()).isEqualTo(60.0 + result.getBoostAmount());
        assertThat(result.getMatchReasons()).isNotEmpty();
    }

    @Test
    @DisplayName("Explicit query conditions suppress saved preferences for that condition")
    void testPrecedenceRuleExplicitQueryOverridesPreference() {
        SearchPreferencesDto prefs = SearchPreferencesDto.builder()
                .preferredLocations(List.of("Bengaluru"))
                .locationBoostWeight(0.5)
                .preferredSkills(List.of("Go", "Docker"))
                .skillBoostWeight(0.5)
                .build();

        PersonalizationBoostResult result = optimizationEngine.calculateJobBoost(
                job("Hyderabad", "ONSITE", "FULL_TIME", "Mid-level", List.of("Go"), "Engineer"),
                50.0, prefs, "Hyderabad", null, null, null);

        assertThat(result.getSuppressedPreferences())
                .anyMatch(reason -> reason.contains("location"));
        assertThat(result.getBoostAmount()).isGreaterThan(0.0);
        assertThat(result.getMatchReasons()).anyMatch(reason -> reason.contains("skill"));
    }

    @Test
    @DisplayName("Final score is clamped to 100 points")
    void testFinalScoreClampedTo100() {
        SearchPreferencesDto prefs = SearchPreferencesDto.builder()
                .preferredLocations(List.of("Bengaluru"))
                .locationBoostWeight(1.0)
                .build();

        PersonalizationBoostResult result = optimizationEngine.calculateJobBoost(
                job("Bengaluru", "ONSITE", "FULL_TIME", "Mid-level", List.of(), "Engineer"),
                95.0, prefs, null, null, null, null);

        assertThat(result.getEffectiveScore()).isLessThanOrEqualTo(100.0);
    }

    @Test
    @DisplayName("Remote-only preference boosts a remote job")
    void testRemoteOnlyPreferenceBoost() {
        SearchPreferencesDto prefs = SearchPreferencesDto.builder()
                .remoteOnly(true)
                .preferredLocations(List.of("Office"))
                .locationBoostWeight(0.5)
                .build();

        PersonalizationBoostResult result = optimizationEngine.calculateJobBoost(
                job("Remote - Anywhere", "REMOTE", "FULL_TIME", "Mid-level", List.of(), "Engineer"),
                50.0, prefs, null, null, null, null);

        assertThat(result.getBoostAmount()).isGreaterThan(0.0);
        assertThat(result.getMatchReasons()).anyMatch(reason -> reason.contains("remote-only"));
    }

    @Test
    @DisplayName("Identical inputs produce deterministic scores and explanations")
    void testDeterministicExecution() {
        SearchPreferencesDto prefs = SearchPreferencesDto.builder()
                .preferredLocations(List.of("Delhi", "Mumbai"))
                .locationBoostWeight(0.3)
                .preferredSkills(List.of("Java", "AWS"))
                .skillBoostWeight(0.4)
                .build();
        JobSearchResultDto job = job("Delhi", "REMOTE", "FULL_TIME", "Mid-level", List.of("Java"), "Engineer");

        PersonalizationBoostResult first = optimizationEngine.calculateJobBoost(job, 65.5, prefs, null, null, null, null);
        PersonalizationBoostResult second = optimizationEngine.calculateJobBoost(job, 65.5, prefs, null, null, null, null);

        assertThat(first.getBoostAmount()).isEqualTo(second.getBoostAmount());
        assertThat(first.getEffectiveScore()).isEqualTo(second.getEffectiveScore());
        assertThat(first.getMatchReasons()).containsExactlyElementsOf(second.getMatchReasons());
    }
}
