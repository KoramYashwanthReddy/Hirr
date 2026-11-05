package com.hyrrapp.modules.search.personalization;

import com.hyrrapp.modules.search.dto.CandidateSearchDtos.JobSearchResultDto;
import com.hyrrapp.modules.search.personalization.dto.SearchPreferencesDtos.*;
import com.hyrrapp.modules.search.personalization.service.PersonalizedRelevanceOptimizer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * HirrApp Unified Search Platform (HUSP) — Module 71
 * Monolith Search Preferences and Relevance Optimizer Unit Tests
 */
class PersonalizedSearchPreferencesTest {

    private PersonalizedRelevanceOptimizer optimizer;

    @BeforeEach
    void setUp() {
        optimizer = new PersonalizedRelevanceOptimizer();
    }

    @Test
    @DisplayName("Monolith: Personalization disabled returns 0.0 boost and preserves baseline score")
    void testPersonalizationDisabled() {
        SearchPreferencesDto prefs = SearchPreferencesDto.builder()
                .userId(2001L)
                .personalizationEnabled(false)
                .preferredLocations(List.of("Bengaluru"))
                .locationBoostWeight(0.5)
                .build();

        JobSearchResultDto job = new JobSearchResultDto();
        job.setId(101L);
        job.setTitle("Senior Backend Engineer");
        job.setLocation("Bengaluru, India");

        List<String> reasons = new ArrayList<>();
        double boost = optimizer.calculateJobBoost(job, prefs, null, null, null, reasons);

        assertThat(boost).isEqualTo(0.0);
        assertThat(reasons).isEmpty();
    }

    @Test
    @DisplayName("Monolith: Active preferences calculate bounded boost up to MAX_TOTAL_BOOST")
    void testActivePreferencesBoost() {
        SearchPreferencesDto prefs = SearchPreferencesDto.builder()
                .userId(2002L)
                .personalizationEnabled(true)
                .preferredLocations(List.of("Bengaluru"))
                .locationBoostWeight(0.25)
                .preferredEmploymentTypes(List.of("FULL_TIME"))
                .employmentBoostWeight(0.20)
                .preferredSkills(List.of("Java", "Spring Boot", "Kubernetes"))
                .skillBoostWeight(0.35)
                .build();

        JobSearchResultDto job = new JobSearchResultDto();
        job.setId(102L);
        job.setTitle("Principal Architect");
        job.setLocation("Bengaluru, India");
        job.setEmploymentType("FULL_TIME");
        job.setSkills(List.of("Java", "Spring Boot"));

        List<String> reasons = new ArrayList<>();
        double boost = optimizer.calculateJobBoost(job, prefs, null, null, null, reasons);

        assertThat(boost).isGreaterThan(0.0);
        assertThat(boost).isLessThanOrEqualTo(PersonalizedRelevanceOptimizer.MAX_TOTAL_BOOST);
        assertThat(reasons).anyMatch(r -> r.contains("Preferred location matched"));
        assertThat(reasons).anyMatch(r -> r.contains("Preferred employment type matched"));
        assertThat(reasons).anyMatch(r -> r.contains("preferred skill(s)"));
    }

    @Test
    @DisplayName("Monolith: Explicit query filter suppresses matching preference category")
    void testPrecedenceRule() {
        SearchPreferencesDto prefs = SearchPreferencesDto.builder()
                .userId(2003L)
                .personalizationEnabled(true)
                .preferredLocations(List.of("Bengaluru"))
                .locationBoostWeight(0.5)
                .preferredSkills(List.of("Java", "Go"))
                .skillBoostWeight(0.5)
                .build();

        JobSearchResultDto job = new JobSearchResultDto();
        job.setId(103L);
        job.setLocation("Bengaluru, India");
        job.setSkills(List.of("Java"));

        // When explicit location is provided in query, location preference boost is suppressed
        List<String> reasons = new ArrayList<>();
        double boost = optimizer.calculateJobBoost(job, prefs, "Bengaluru", null, null, reasons);

        assertThat(boost).isGreaterThan(0.0);
        assertThat(reasons).noneMatch(r -> r.contains("Preferred location matched"));
        assertThat(reasons).anyMatch(r -> r.contains("preferred skill(s)"));
    }

    @Test
    @DisplayName("Monolith: Determinism test - identical inputs produce identical boost values")
    void testDeterministicBoost() {
        SearchPreferencesDto prefs = SearchPreferencesDto.builder()
                .userId(2004L)
                .personalizationEnabled(true)
                .preferredLocations(List.of("Bengaluru"))
                .locationBoostWeight(0.25)
                .preferredSkills(List.of("Java"))
                .skillBoostWeight(0.35)
                .build();

        JobSearchResultDto job = new JobSearchResultDto();
        job.setId(104L);
        job.setLocation("Bengaluru");
        job.setSkills(List.of("Java"));

        List<String> reasons1 = new ArrayList<>();
        List<String> reasons2 = new ArrayList<>();

        double boost1 = optimizer.calculateJobBoost(job, prefs, null, null, null, reasons1);
        double boost2 = optimizer.calculateJobBoost(job, prefs, null, null, null, reasons2);

        assertThat(boost1).isEqualTo(boost2);
        assertThat(reasons1).containsExactlyElementsOf(reasons2);
    }
}
