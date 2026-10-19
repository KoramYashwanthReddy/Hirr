package com.hyrrapp.modules.recommendation.cache.service;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RecommendationCacheKeyBuilderTest {

    private RecommendationCacheKeyBuilder keyBuilder;

    @BeforeEach
    void setUp() {
        keyBuilder = new RecommendationCacheKeyBuilder();
    }

    @Test
    @DisplayName("buildPersonalizedKey produces isolated keys for different users")
    void buildPersonalizedKey_ensuresUserIsolation() {
        String key1 = keyBuilder.buildPersonalizedKey(RecommendationCategory.JOBS, 101L, "v1", "control", 0, 10, "filterA");
        String key2 = keyBuilder.buildPersonalizedKey(RecommendationCategory.JOBS, 102L, "v1", "control", 0, 10, "filterA");

        assertNotEquals(key1, key2);
        assertTrue(key1.contains(":u:101:"));
        assertTrue(key2.contains(":u:102:"));
        assertTrue(key1.startsWith("hirr:rec:jobs:"));
    }

    @Test
    @DisplayName("buildTenantKey isolates different companies and recruiters")
    void buildTenantKey_ensuresCompanyRecruiterIsolation() {
        String keyCompany1 = keyBuilder.buildTenantKey(RecommendationCategory.CANDIDATES, 50L, 10L, 501L, 0, 20, "senior");
        String keyCompany2 = keyBuilder.buildTenantKey(RecommendationCategory.CANDIDATES, 60L, 10L, 501L, 0, 20, "senior");

        assertNotEquals(keyCompany1, keyCompany2);
        assertTrue(keyCompany1.contains(":c:50:r:10:j:501:"));
        assertTrue(keyCompany2.contains(":c:60:r:10:j:501:"));
    }

    @Test
    @DisplayName("buildCandidateJobMatchKey produces canonical compatibility key")
    void buildCandidateJobMatchKey_generatesCanonicalKey() {
        String matchKey = keyBuilder.buildCandidateJobMatchKey(77L, 88L);
        assertEquals("hirr:rec:match:u:77:j:88", matchKey);
    }

    @Test
    @DisplayName("validateKey rejects keys containing sensitive tokens and PII")
    void validateKey_rejectsSensitivePatterns() {
        assertThrows(SecurityException.class, () ->
                keyBuilder.validateKey("hirr:rec:jobs:u:user@example.com:p0"));

        assertThrows(SecurityException.class, () ->
                keyBuilder.validateKey("hirr:rec:jobs:u:1:bearer:token123"));

        assertThrows(SecurityException.class, () ->
                keyBuilder.validateKey("hirr:rec:jobs:u:1:password:secret"));
    }

    @Test
    @DisplayName("validateKey rejects keys exceeding max length limit")
    void validateKey_rejectsExcessiveLength() {
        String overlyLongKey = "hirr:rec:jobs:" + "a".repeat(300);
        assertThrows(IllegalArgumentException.class, () -> keyBuilder.validateKey(overlyLongKey));
    }

    @Test
    @DisplayName("hashFilter generates stable 16-character hex hash")
    void hashFilter_isDeterministic() {
        String hash1 = keyBuilder.hashFilter("java|remote|senior");
        String hash2 = keyBuilder.hashFilter("java|remote|senior");
        String hashDiff = keyBuilder.hashFilter("python|remote|senior");

        assertEquals(hash1, hash2);
        assertEquals(16, hash1.length());
        assertNotEquals(hash1, hashDiff);
    }
}
