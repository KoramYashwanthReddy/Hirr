package com.hyrrapp.modules.recommendation;

import com.hyrrapp.modules.recommendation.enums.RecommendationActivityType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Recommendation Engine - Module 07: Recommendation Activity Type Tests")
class RecommendationActivityTypeTest {

    @Test
    @DisplayName("Should correctly classify positive signals")
    void shouldClassifyPositiveSignals() {
        assertTrue(RecommendationActivityType.RECOMMENDATION_CLICKED.isPositiveSignal());
        assertTrue(RecommendationActivityType.JOB_RECOMMENDATION_CLICKED.isPositiveSignal());
        assertTrue(RecommendationActivityType.JOB_VIEWED.isPositiveSignal());
        assertTrue(RecommendationActivityType.JOB_SAVED.isPositiveSignal());
        assertTrue(RecommendationActivityType.JOB_APPLIED.isPositiveSignal());
        assertTrue(RecommendationActivityType.COMPANY_RECOMMENDATION_CLICKED.isPositiveSignal());
        assertTrue(RecommendationActivityType.COMPANY_VIEWED.isPositiveSignal());
        assertTrue(RecommendationActivityType.COMPANY_FOLLOWED.isPositiveSignal());
        assertTrue(RecommendationActivityType.PEOPLE_RECOMMENDATION_CLICKED.isPositiveSignal());
        assertTrue(RecommendationActivityType.PROFILE_VIEWED.isPositiveSignal());
        assertTrue(RecommendationActivityType.CONNECTION_REQUESTED.isPositiveSignal());
        assertTrue(RecommendationActivityType.CONNECTION_ACCEPTED.isPositiveSignal());
        assertTrue(RecommendationActivityType.SKILL_RECOMMENDATION_CLICKED.isPositiveSignal());
        assertTrue(RecommendationActivityType.CAREER_GROWTH_RECOMMENDATION_CLICKED.isPositiveSignal());
        assertTrue(RecommendationActivityType.LEARNING_RESOURCE_OPENED.isPositiveSignal());
        assertTrue(RecommendationActivityType.RECOMMENDATION_VIEWED.isPositiveSignal());
        assertTrue(RecommendationActivityType.RECOMMENDATION_HELPFUL.isPositiveSignal());

        assertFalse(RecommendationActivityType.RECOMMENDATION_IMPRESSION.isPositiveSignal());
        assertFalse(RecommendationActivityType.JOB_DISMISSED.isPositiveSignal());
    }

    @Test
    @DisplayName("Should correctly classify negative signals")
    void shouldClassifyNegativeSignals() {
        assertTrue(RecommendationActivityType.JOB_DISMISSED.isNegativeSignal());
        assertTrue(RecommendationActivityType.JOB_UNSAVED.isNegativeSignal());
        assertTrue(RecommendationActivityType.COMPANY_UNFOLLOWED.isNegativeSignal());
        assertTrue(RecommendationActivityType.RECOMMENDATION_NOT_HELPFUL.isNegativeSignal());
        assertTrue(RecommendationActivityType.RECOMMENDATION_DISMISSED.isNegativeSignal());

        assertFalse(RecommendationActivityType.JOB_SAVED.isNegativeSignal());
        assertFalse(RecommendationActivityType.RECOMMENDATION_IMPRESSION.isNegativeSignal());
    }

    @Test
    @DisplayName("Should correctly identify impression event")
    void shouldIdentifyImpression() {
        assertTrue(RecommendationActivityType.RECOMMENDATION_IMPRESSION.isImpression());
        assertFalse(RecommendationActivityType.JOB_VIEWED.isImpression());
        assertFalse(RecommendationActivityType.RECOMMENDATION_CLICKED.isImpression());
    }
}
