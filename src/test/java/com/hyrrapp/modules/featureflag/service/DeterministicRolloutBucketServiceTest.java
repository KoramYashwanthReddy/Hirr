package com.hyrrapp.modules.featureflag.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DeterministicRolloutBucketServiceTest {

    private DeterministicRolloutBucketService bucketService;

    @BeforeEach
    void setUp() {
        bucketService = new DeterministicRolloutBucketService();
    }

    @Test
    @DisplayName("calculateBucket is strictly deterministic for identical inputs")
    void calculateBucket_isStrictlyDeterministic() {
        String salt = "test-salt-12345";
        String unit = "USER";
        String subjectId = "user_42";

        int first = bucketService.calculateBucket(salt, unit, subjectId);
        int second = bucketService.calculateBucket(salt, unit, subjectId);
        int third = bucketService.calculateBucket(salt, unit, subjectId);

        assertThat(first).isEqualTo(second);
        assertThat(second).isEqualTo(third);
        assertThat(first).isBetween(0, DeterministicRolloutBucketService.TOTAL_BUCKETS - 1);
    }

    @Test
    @DisplayName("calculateBucket distributes subjects across buckets between 0 and 9999")
    void calculateBucket_producesValidRange() {
        String salt = UUID.randomUUID().toString();
        Set<Integer> buckets = new HashSet<>();

        for (int i = 0; i < 500; i++) {
            int b = bucketService.calculateBucket(salt, "USER", "user_" + i);
            assertThat(b).isGreaterThanOrEqualTo(0);
            assertThat(b).isLessThan(DeterministicRolloutBucketService.TOTAL_BUCKETS);
            buckets.add(b);
        }

        // 500 subjects hashed into 10,000 buckets should yield a diverse spread (> 400 distinct buckets)
        assertThat(buckets.size()).isGreaterThan(400);
    }

    @Test
    @DisplayName("0% rollout admits no buckets")
    void isBucketEligible_zeroPercent_admitsNoOne() {
        for (int b = 0; b < DeterministicRolloutBucketService.TOTAL_BUCKETS; b += 100) {
            assertThat(bucketService.isBucketEligible(b, 0)).isFalse();
        }
    }

    @Test
    @DisplayName("100% rollout admits all valid buckets")
    void isBucketEligible_hundredPercent_admitsEveryone() {
        for (int b = 0; b < DeterministicRolloutBucketService.TOTAL_BUCKETS; b += 100) {
            assertThat(bucketService.isBucketEligible(b, 100)).isTrue();
        }
    }

    @Test
    @DisplayName("Threshold cutoffs align accurately with percentage * 100")
    void isBucketEligible_thresholdAccuracy() {
        // 25% rollout -> threshold is 2500. Buckets 0..2499 eligible, 2500+ not eligible.
        assertThat(bucketService.isBucketEligible(0, 25)).isTrue();
        assertThat(bucketService.isBucketEligible(2499, 25)).isTrue();
        assertThat(bucketService.isBucketEligible(2500, 25)).isFalse();
        assertThat(bucketService.isBucketEligible(9999, 25)).isFalse();
    }

    @Test
    @DisplayName("Monotonic expansion property holds: increasing percentage never unassigns prior subjects")
    void monotonicExpansion_holdsTrue() {
        String salt = "monotonic-test-salt";
        int totalSubjects = 200;

        Set<String> assignedAt10 = new HashSet<>();
        Set<String> assignedAt25 = new HashSet<>();
        Set<String> assignedAt50 = new HashSet<>();

        for (int i = 0; i < totalSubjects; i++) {
            String subject = "user_" + i;
            int bucket = bucketService.calculateBucket(salt, "USER", subject);
            if (bucketService.isBucketEligible(bucket, 10)) {
                assignedAt10.add(subject);
            }
            if (bucketService.isBucketEligible(bucket, 25)) {
                assignedAt25.add(subject);
            }
            if (bucketService.isBucketEligible(bucket, 50)) {
                assignedAt50.add(subject);
            }
        }

        // All users assigned at 10% MUST still be assigned at 25%
        assertThat(assignedAt25).containsAll(assignedAt10);
        // All users assigned at 25% MUST still be assigned at 50%
        assertThat(assignedAt50).containsAll(assignedAt25);
    }
}
