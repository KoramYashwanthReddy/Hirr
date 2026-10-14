package com.hyrrapp.modules.featureflag.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

@Slf4j
@Component
public class DeterministicRolloutBucketService {

    public static final int TOTAL_BUCKETS = 10000; // 0 to 9999 (0.01% resolution)

    /**
     * Calculates the deterministic bucket [0..9999] for a subject given a stable salt and unit.
     */
    public int calculateBucket(String salt, String unit, String subjectId) {
        if (salt == null || unit == null || subjectId == null) {
            return -1;
        }

        String canonicalInput = String.format("%s:%s:%s", salt.trim(), unit.trim().toUpperCase(), subjectId.trim());

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(canonicalInput.getBytes(StandardCharsets.UTF_8));

            // Extract positive 64-bit long integer from first 8 bytes
            long value = 0;
            for (int i = 0; i < 8; i++) {
                value = (value << 8) | (hash[i] & 0xFF);
            }
            if (value < 0) {
                value = value & Long.MAX_VALUE;
            }

            return (int) (value % TOTAL_BUCKETS);
        } catch (NoSuchAlgorithmException e) {
            log.error("SHA-256 algorithm not available in JVM: {}", e.getMessage());
            int hash = Math.abs(canonicalInput.hashCode());
            return hash % TOTAL_BUCKETS;
        }
    }

    /**
     * Determines whether a bucket is within the given rollout percentage.
     * Bucket is [0..9999].
     * Example: rolloutPercentage = 10% -> threshold = 1000 buckets (0..999).
     */
    public boolean isBucketEligible(int bucket, int rolloutPercentage) {
        if (rolloutPercentage <= 0) return false;
        if (rolloutPercentage >= 100) return true;
        if (bucket < 0) return false;

        int threshold = rolloutPercentage * 100; // e.g. 10 * 100 = 1000
        return bucket < threshold;
    }
}
