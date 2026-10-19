package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecommendationCategoryTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @ParameterizedTest
    @ValueSource(strings = {"JOBS", "jobs", "Jobs"})
    @DisplayName("Should parse JOBS category regardless of case")
    void shouldParseJobsCategory(String raw) {
        RecommendationCategory cat = RecommendationCategory.fromString(raw);
        assertThat(cat).isEqualTo(RecommendationCategory.JOBS);
        assertThat(cat.isJobSeekerAccessible()).isTrue();
        assertThat(cat.isRecruiterAccessible()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"SIMILAR_JOBS", "similar_jobs", "similar-jobs", "Similar Jobs"})
    @DisplayName("Should parse SIMILAR_JOBS with hyphen or space normalization")
    void shouldParseSimilarJobsCategory(String raw) {
        RecommendationCategory cat = RecommendationCategory.fromString(raw);
        assertThat(cat).isEqualTo(RecommendationCategory.SIMILAR_JOBS);
    }

    @Test
    @DisplayName("Should parse CANDIDATES category with proper role flags")
    void shouldParseCandidatesCategory() {
        RecommendationCategory cat = RecommendationCategory.fromString("candidates");
        assertThat(cat).isEqualTo(RecommendationCategory.CANDIDATES);
        assertThat(cat.isRecruiterAccessible()).isTrue();
        assertThat(cat.isCompanyTenantRestricted()).isTrue();
        assertThat(cat.isJobSeekerAccessible()).isFalse();
    }

    @Test
    @DisplayName("Should parse INTERVIEW_PREPARATION category")
    void shouldParseInterviewPrepCategory() {
        RecommendationCategory cat = RecommendationCategory.fromString("Interview Preparation");
        assertThat(cat).isEqualTo(RecommendationCategory.INTERVIEW_PREPARATION);
        assertThat(cat.isCompanyTenantRestricted()).isTrue();
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException on unknown category")
    void shouldThrowOnUnknownCategory() {
        assertThatThrownBy(() -> RecommendationCategory.fromString("INVALID_CATEGORY"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown recommendation category");
    }

    @Test
    @DisplayName("Should serialize and deserialize consistently via Jackson")
    void shouldSerializeAndDeserializeViaJackson() throws Exception {
        String json = objectMapper.writeValueAsString(RecommendationCategory.CANDIDATES);
        assertThat(json).isEqualTo("\"CANDIDATES\"");

        RecommendationCategory deserialized = objectMapper.readValue(json, RecommendationCategory.class);
        assertThat(deserialized).isEqualTo(RecommendationCategory.CANDIDATES);
    }
}
