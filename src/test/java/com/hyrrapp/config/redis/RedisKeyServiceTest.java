package com.hyrrapp.config.redis;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RedisKeyServiceTest {

    private RedisKeyService keyService;

    @BeforeEach
    void setUp() {
        keyService = new RedisKeyService();
    }

    @Test
    @DisplayName("Should generate proper OTP keys with lowercase email normalization")
    void testOtpKeys() {
        String key = keyService.getOtpKey("Test.User@Example.COM");
        assertTrue(key.startsWith("hirr:otp:email_verification:email:"));
        assertFalse(key.contains("test.user@example.com"));
        assertEquals(64, key.substring(key.lastIndexOf(':') + 1).length());
        assertEquals(keyService.getOtpKey("test.user@example.com"), key);

        String attemptsKey = keyService.getOtpAttemptsKey("Test.User@Example.COM");
        assertTrue(attemptsKey.startsWith("hirr:otp:email_verification:attempts:"));
        assertFalse(attemptsKey.contains("test.user@example.com"));
        assertEquals(keyService.getOtpAttemptsKey("test.user@example.com"), attemptsKey);

        String cooldownKey = keyService.getOtpCooldownKey("Test.User@Example.COM");
        assertTrue(cooldownKey.startsWith("hirr:otp:email_verification:cooldown:"));
        assertFalse(cooldownKey.contains("test.user@example.com"));
        assertEquals(keyService.getOtpCooldownKey("test.user@example.com"), cooldownKey);
    }

    @Test
    @DisplayName("Should hash two-factor challenge tokens before using them in cache keys")
    void testTwoFactorChallengeKeyDoesNotContainSecret() {
        String rawToken = "high-entropy-two-factor-token";

        String key = keyService.getTwoFactorChallengeKey(rawToken);

        assertTrue(key.startsWith("hirr:auth:2fa:challenge:"));
        assertFalse(key.contains(rawToken));
        assertEquals(64, key.substring(key.lastIndexOf(':') + 1).length());
    }

    @Test
    @DisplayName("Should enforce tenant isolation in cached job and candidate keys")
    void testTenantIsolationKeys() {
        String companyAJobKey = keyService.getCompanyJobKey(100L, 5L);
        String companyBJobKey = keyService.getCompanyJobKey(200L, 5L);

        assertNotEquals(companyAJobKey, companyBJobKey);
        assertEquals("hirr:company:100:job:5", companyAJobKey);
        assertEquals("hirr:company:200:job:5", companyBJobKey);

        String candidateKey = keyService.getCompanyCandidateKey(100L, 12L);
        assertEquals("hirr:company:100:candidate:12", candidateKey);
    }

    @Test
    @DisplayName("Should format dashboard keys properly for roles")
    void testDashboardKeys() {
        assertEquals("hirr:dashboard:recruiter:42", keyService.getRecruiterDashboardKey(42L));
        assertEquals("hirr:dashboard:interviewer:15", keyService.getInterviewerDashboardKey(15L));
        assertEquals("hirr:dashboard:hiringmanager:99", keyService.getHiringManagerDashboardKey(99L));
        assertEquals("hirr:dashboard:superadmin", keyService.getSuperAdminDashboardKey());
    }

    @Test
    @DisplayName("Should generate lock keys with domain prefix")
    void testLockKeys() {
        String lockKey = keyService.getLockKey("interview", "789");
        assertEquals("hirr:lock:interview:789", lockKey);
    }
}
