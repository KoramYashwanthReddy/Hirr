package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FeedbackTypeTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @ParameterizedTest
    @ValueSource(strings = {"RELEVANT", "relevant", "Relevant"})
    @DisplayName("Should resolve RELEVANT positive feedback")
    void shouldResolveRelevant(String val) {
        FeedbackType type = FeedbackType.fromString(val);
        assertThat(type).isEqualTo(FeedbackType.RELEVANT);
        assertThat(type.isPositiveSignal()).isTrue();
        assertThat(type.isSuppressTarget()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"NOT_INTERESTED", "not_interested", "not-interested", "Not Interested"})
    @DisplayName("Should resolve NOT_INTERESTED with suppression flag")
    void shouldResolveNotInterested(String val) {
        FeedbackType type = FeedbackType.fromString(val);
        assertThat(type).isEqualTo(FeedbackType.NOT_INTERESTED);
        assertThat(type.isPositiveSignal()).isFalse();
        assertThat(type.isSuppressTarget()).isTrue();
    }

    @Test
    @DisplayName("Should resolve DISMISS with active target suppression")
    void shouldResolveDismiss() {
        FeedbackType type = FeedbackType.fromString("dismiss");
        assertThat(type).isEqualTo(FeedbackType.DISMISS);
        assertThat(type.isSuppressTarget()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ALREADY_APPLIED", "already_applied", "already-applied", "Already Applied"})
    @DisplayName("Should resolve ALREADY_APPLIED with suppression flag")
    void shouldResolveAlreadyApplied(String val) {
        FeedbackType type = FeedbackType.fromString(val);
        assertThat(type).isEqualTo(FeedbackType.ALREADY_APPLIED);
        assertThat(type.isSuppressTarget()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"WRONG_SKILLS", "wrong_skills", "wrong-skills", "Wrong Skills"})
    @DisplayName("Should resolve WRONG_SKILLS with suppression flag")
    void shouldResolveWrongSkills(String val) {
        FeedbackType type = FeedbackType.fromString(val);
        assertThat(type).isEqualTo(FeedbackType.WRONG_SKILLS);
        assertThat(type.isSuppressTarget()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"WRONG_EXPERIENCE_LEVEL", "wrong_experience_level", "Wrong Experience Level"})
    @DisplayName("Should resolve WRONG_EXPERIENCE_LEVEL with suppression flag")
    void shouldResolveWrongExperienceLevel(String val) {
        FeedbackType type = FeedbackType.fromString(val);
        assertThat(type).isEqualTo(FeedbackType.WRONG_EXPERIENCE_LEVEL);
        assertThat(type.isSuppressTarget()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"WRONG_LOCATION", "wrong_location", "Wrong Location"})
    @DisplayName("Should resolve WRONG_LOCATION with suppression flag")
    void shouldResolveWrongLocation(String val) {
        FeedbackType type = FeedbackType.fromString(val);
        assertThat(type).isEqualTo(FeedbackType.WRONG_LOCATION);
        assertThat(type.isSuppressTarget()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"DUPLICATE_RECOMMENDATION", "duplicate_recommendation", "Duplicate Recommendation"})
    @DisplayName("Should resolve DUPLICATE_RECOMMENDATION with suppression flag")
    void shouldResolveDuplicateRecommendation(String val) {
        FeedbackType type = FeedbackType.fromString(val);
        assertThat(type).isEqualTo(FeedbackType.DUPLICATE_RECOMMENDATION);
        assertThat(type.isSuppressTarget()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"LOW_QUALITY", "low_quality", "Low Quality"})
    @DisplayName("Should resolve LOW_QUALITY with suppression flag")
    void shouldResolveLowQuality(String val) {
        FeedbackType type = FeedbackType.fromString(val);
        assertThat(type).isEqualTo(FeedbackType.LOW_QUALITY);
        assertThat(type.isSuppressTarget()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"HIDE_RECOMMENDATION", "hide_recommendation", "Hide Recommendation"})
    @DisplayName("Should resolve HIDE_RECOMMENDATION with suppression flag")
    void shouldResolveHideRecommendation(String val) {
        FeedbackType type = FeedbackType.fromString(val);
        assertThat(type).isEqualTo(FeedbackType.HIDE_RECOMMENDATION);
        assertThat(type.isSuppressTarget()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"POSITIVE_FEEDBACK", "positive_feedback", "Positive Feedback"})
    @DisplayName("Should resolve POSITIVE_FEEDBACK with positive signal and no suppression")
    void shouldResolvePositiveFeedback(String val) {
        FeedbackType type = FeedbackType.fromString(val);
        assertThat(type).isEqualTo(FeedbackType.POSITIVE_FEEDBACK);
        assertThat(type.isPositiveSignal()).isTrue();
        assertThat(type.isSuppressTarget()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"OTHER", "other", "Other"})
    @DisplayName("Should resolve OTHER")
    void shouldResolveOther(String val) {
        FeedbackType type = FeedbackType.fromString(val);
        assertThat(type).isEqualTo(FeedbackType.OTHER);
        assertThat(type.isPositiveSignal()).isFalse();
        assertThat(type.isSuppressTarget()).isFalse();
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException on invalid feedback value")
    void shouldThrowOnInvalidFeedback() {
        assertThatThrownBy(() -> FeedbackType.fromString("UNKNOWN_FEEDBACK"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown feedback type");
    }

    @Test
    @DisplayName("Should serialize and deserialize consistently via Jackson")
    void shouldSerializeAndDeserializeViaJackson() throws Exception {
        String json = objectMapper.writeValueAsString(FeedbackType.APPLIED);
        assertThat(json).isEqualTo("\"APPLIED\"");

        FeedbackType deserialized = objectMapper.readValue(json, FeedbackType.class);
        assertThat(deserialized).isEqualTo(FeedbackType.APPLIED);
    }
}
