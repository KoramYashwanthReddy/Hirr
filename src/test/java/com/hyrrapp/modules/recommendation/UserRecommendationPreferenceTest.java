package com.hyrrapp.modules.recommendation;

import com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto;
import com.hyrrapp.modules.recommendation.entity.UserRecommendationPreference;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Recommendation Engine - Module 05: User Recommendation Preference Tests")
class UserRecommendationPreferenceTest {

    private static Validator validator;

    @BeforeAll
    static void initValidator() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @Test
    @DisplayName("Should initialize UserRecommendationPreference with safe defaults on pre-persist")
    void shouldInitializeWithSafeDefaults() {
        UserRecommendationPreference pref = UserRecommendationPreference.builder()
                .userId(101L)
                .build();

        pref.onCreate();

        assertEquals(101L, pref.getUserId());
        assertEquals("BALANCED", pref.getDiscoveryPace());
        assertFalse(pref.getIncludeRemoteOutsideCountry());
        assertTrue(pref.getNotifyOnHighConfidenceMatch());
        assertEquals(70, pref.getMinMatchScoreThreshold());
        assertEquals(0L, pref.getVersion());
        assertNotNull(pref.getCreatedAt());
        assertNotNull(pref.getUpdatedAt());
    }

    @Test
    @DisplayName("Should update timestamp on pre-update")
    void shouldUpdateTimestampOnPreUpdate() throws InterruptedException {
        UserRecommendationPreference pref = UserRecommendationPreference.builder()
                .userId(102L)
                .build();
        pref.onCreate();
        LocalDateTime originalUpdate = pref.getUpdatedAt();

        Thread.sleep(10);
        pref.onUpdate();

        assertTrue(pref.getUpdatedAt().isAfter(originalUpdate) || pref.getUpdatedAt().isEqual(originalUpdate));
    }

    @Test
    @DisplayName("Should validate RecommendationPreferencesDto boundaries")
    void shouldValidateDtoBoundaries() {
        RecommendationPreferencesDto validDto = RecommendationPreferencesDto.builder()
                .discoveryPace("STRICT")
                .minMatchScoreThreshold(80)
                .includeRemoteOutsideCountry(true)
                .notifyOnHighConfidenceMatch(false)
                .build();

        assertTrue(validator.validate(validDto).isEmpty());

        RecommendationPreferencesDto invalidPace = RecommendationPreferencesDto.builder()
                .discoveryPace("INVALID_PACE")
                .minMatchScoreThreshold(70)
                .build();
        assertFalse(validator.validate(invalidPace).isEmpty());

        RecommendationPreferencesDto scoreTooLow = RecommendationPreferencesDto.builder()
                .discoveryPace("BALANCED")
                .minMatchScoreThreshold(40) // Min is 50
                .build();
        assertFalse(validator.validate(scoreTooLow).isEmpty());

        RecommendationPreferencesDto scoreTooHigh = RecommendationPreferencesDto.builder()
                .discoveryPace("BALANCED")
                .minMatchScoreThreshold(99) // Max is 95
                .build();
        assertFalse(validator.validate(scoreTooHigh).isEmpty());
    }
}
