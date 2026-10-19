package com.hyrrapp.modules.recommendation;

import com.hyrrapp.modules.recommendation.enums.BehavioralIntent;
import com.hyrrapp.modules.recommendation.enums.InterestDimension;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Recommendation Engine - Module 08: Behavioral Intent & Dimension Enum Tests")
class BehavioralIntentAndDimensionTest {

    @Test
    @DisplayName("Should contain all required BehavioralIntent classifications")
    void shouldContainAllRequiredBehavioralIntents() {
        assertEquals(8, BehavioralIntent.values().length);
        assertNotNull(BehavioralIntent.valueOf("ACTIVELY_JOB_SEEKING"));
        assertNotNull(BehavioralIntent.valueOf("EXPLORING_OPPORTUNITIES"));
        assertNotNull(BehavioralIntent.valueOf("CAREER_GROWTH"));
        assertNotNull(BehavioralIntent.valueOf("SKILL_DEVELOPMENT"));
        assertNotNull(BehavioralIntent.valueOf("COMPANY_EXPLORATION"));
        assertNotNull(BehavioralIntent.valueOf("PROFESSIONAL_DISCOVERY"));
        assertNotNull(BehavioralIntent.valueOf("LOW_RECENT_ACTIVITY"));
        assertNotNull(BehavioralIntent.valueOf("INSUFFICIENT_DATA"));
    }

    @Test
    @DisplayName("Should contain all required InterestDimension types")
    void shouldContainAllRequiredInterestDimensions() {
        assertEquals(9, InterestDimension.values().length);
        assertNotNull(InterestDimension.valueOf("JOB_CATEGORY"));
        assertNotNull(InterestDimension.valueOf("SKILL"));
        assertNotNull(InterestDimension.valueOf("JOB_TITLE"));
        assertNotNull(InterestDimension.valueOf("INDUSTRY"));
        assertNotNull(InterestDimension.valueOf("LOCATION"));
        assertNotNull(InterestDimension.valueOf("WORK_MODE"));
        assertNotNull(InterestDimension.valueOf("EMPLOYMENT_TYPE"));
        assertNotNull(InterestDimension.valueOf("COMPANY"));
        assertNotNull(InterestDimension.valueOf("RECOMMENDATION_CATEGORY"));
    }
}
