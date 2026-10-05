package com.hyrrapp.config.redis;

import com.hyrrapp.config.NoOpRateLimitService;
import com.hyrrapp.config.RateLimitService;
import com.hyrrapp.modules.auth.service.DevelopmentOtpStore;
import com.hyrrapp.modules.auth.service.InMemoryTokenBlacklistStore;
import com.hyrrapp.modules.auth.service.OtpStore;
import com.hyrrapp.modules.auth.service.TokenBlacklistStore;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "app.redis.enabled=false",
    "spring.cache.type=none",
    "spring.sql.init.mode=never"
})
class RedisDisabledIntegrationTest {

    @Autowired
    private CacheService cacheService;

    @Autowired
    private OtpStore otpStore;

    @Autowired
    private RateLimitService rateLimitService;

    @Autowired
    private TokenBlacklistStore tokenBlacklistStore;

    @Autowired
    private LockService lockService;

    @Test
    @DisplayName("Verify Spring Boot context loads with Redis disabled and NoOp/InMemory fallback beans initialized")
    void testRedisDisabledContextLoads() {
        assertNotNull(cacheService, "CacheService abstraction must be present");
        assertTrue(cacheService instanceof NoOpCacheService, "NoOpCacheService must be injected when Redis is disabled");
        assertFalse(cacheService.isAvailable(), "CacheService must report unavailable safely without throwing exceptions");

        assertNotNull(otpStore, "OtpStore abstraction must be present");
        assertTrue(otpStore instanceof DevelopmentOtpStore, "DevelopmentOtpStore must be injected when Redis is disabled");

        assertNotNull(rateLimitService, "RateLimitService abstraction must be present");
        assertTrue(rateLimitService instanceof NoOpRateLimitService, "NoOpRateLimitService must be injected when Redis is disabled");

        assertNotNull(tokenBlacklistStore, "TokenBlacklistStore abstraction must be present");
        assertTrue(tokenBlacklistStore instanceof InMemoryTokenBlacklistStore, "InMemoryTokenBlacklistStore must be injected when Redis is disabled");

        assertNotNull(lockService, "LockService abstraction must be present");
        assertTrue(lockService instanceof NoOpLockService, "NoOpLockService must be injected when Redis is disabled");
    }

    @Test
    @DisplayName("Verify NoOpCacheService safely handles set, get, delete, and increment without Redis server")
    void testNoOpCacheServiceOperations() {
        assertFalse(cacheService.set("test_key", "test_val", 60));
        assertTrue(cacheService.get("test_key", String.class).isEmpty());
        assertFalse(cacheService.delete("test_key"));
        assertNull(cacheService.increment("test_key", 1, 60));
    }

    @Test
    @DisplayName("Verify DevelopmentOtpStore works correctly for local development OTP flow")
    void testDevelopmentOtpStore() {
        String email = "devtest@careertrack.io";
        String otpCode = "123456";

        assertTrue(otpStore.storeOtp(email, otpCode, 300));
        assertTrue(otpStore.getOtp(email).isPresent());
        assertEquals(otpCode, otpStore.getOtp(email).get());

        otpStore.removeOtp(email);
        assertTrue(otpStore.getOtp(email).isEmpty());
    }
}
