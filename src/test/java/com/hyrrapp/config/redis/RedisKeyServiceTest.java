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
        assertEquals("hirr:otp:email:test.user@example.com", key);

        String attemptsKey = keyService.getOtpAttemptsKey("Test.User@Example.COM");
        assertEquals("hirr:otp:attempts:test.user@example.com", attemptsKey);

        String cooldownKey = keyService.getOtpCooldownKey("Test.User@Example.COM");
        assertEquals("hirr:otp:cooldown:test.user@example.com", cooldownKey);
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
