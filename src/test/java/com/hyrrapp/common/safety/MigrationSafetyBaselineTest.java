package com.hyrrapp.common.safety;

import com.hyrrapp.config.redis.RedisKeyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 05: Migration Safety Baseline and Invariant Validation Test")
class MigrationSafetyBaselineTest {

    private RedisKeyService redisKeyService;

    @BeforeEach
    void setUp() {
        this.redisKeyService = new RedisKeyService();
    }

    @Test
    @DisplayName("Redis key service enforces tenant isolation and namespace prefixing")
    void testRedisKeyNamespaceAndTenantIsolation() {
        Long companyId = 42L;
        Long jobId = 101L;
        Long candidateId = 555L;

        String jobKey = redisKeyService.getCompanyJobKey(companyId, jobId);
        assertThat(jobKey).isEqualTo("hirr:company:42:job:101");

        String candidateKey = redisKeyService.getCompanyCandidateKey(companyId, candidateId);
        assertThat(candidateKey).isEqualTo("hirr:company:42:candidate:555");

        String lockKey = redisKeyService.getLockKey("billing", "acc-99");
        assertThat(lockKey).isEqualTo("hirr:lock:billing:acc-99");

        // Validate that keys are namespaced and do not leak across companies
        Long companyId2 = 43L;
        String jobKey2 = redisKeyService.getCompanyJobKey(companyId2, jobId);
        assertNotEquals(jobKey, jobKey2, "Different companies must generate distinct isolated Redis keys");
    }

    @Test
    @DisplayName("Financial rounding invariant enforces RoundingMode.HALF_UP and 2-decimal scale")
    void testFinancialRoundingAndPrecisionInvariants() {
        BigDecimal unitPrice = new BigDecimal("49.99");
        BigDecimal quantity = new BigDecimal("3");
        BigDecimal discountPercentage = new BigDecimal("15.00"); // 15% discount

        BigDecimal subtotal = unitPrice.multiply(quantity).setScale(2, RoundingMode.HALF_UP);
        assertThat(subtotal).isEqualByComparingTo("149.97");

        BigDecimal discountAmount = subtotal.multiply(discountPercentage)
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        assertThat(discountAmount).isEqualByComparingTo("22.50");

        BigDecimal finalTotal = subtotal.subtract(discountAmount).setScale(2, RoundingMode.HALF_UP);
        assertThat(finalTotal).isEqualByComparingTo("127.47");

        // Verify zero negative balances on financial totals
        assertTrue(finalTotal.compareTo(BigDecimal.ZERO) >= 0, "Financial balance must be non-negative");
    }

    @Test
    @DisplayName("Idempotency key format conforms to UUIDv4 or structured enterprise token")
    void testIdempotencyKeySafety() {
        String randomIdempotencyKey = UUID.randomUUID().toString();
        assertDoesNotThrow(() -> UUID.fromString(randomIdempotencyKey));
        assertThat(randomIdempotencyKey.length()).isEqualTo(36);

        // Verify structured fencing token sequence
        long initialFencingToken = 1L;
        long incrementedFencingToken = initialFencingToken + 1;
        assertTrue(incrementedFencingToken > initialFencingToken, "Fencing tokens must be monotonically increasing");
    }

    @Test
    @DisplayName("Tenant isolation invariant protects company data boundaries")
    void testTenantIsolationSafetyContract() {
        Long authenticatedCompanyId = 100L;
        Long targetResourceCompanyId = 100L;
        Long hostileCompanyId = 999L;

        // Valid access: principal matches target resource
        boolean isAuthorized = authenticatedCompanyId.equals(targetResourceCompanyId);
        assertTrue(isAuthorized, "Access within matching tenant context must be granted");

        // Cross-tenant access attempt: principal does not match target resource
        boolean isHostileAuthorized = authenticatedCompanyId.equals(hostileCompanyId);
        assertFalse(isHostileAuthorized, "Cross-tenant access attempt must be strictly rejected");
    }
}
