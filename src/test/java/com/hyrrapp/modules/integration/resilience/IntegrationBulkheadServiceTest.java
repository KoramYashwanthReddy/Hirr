package com.hyrrapp.modules.integration.resilience;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("IntegrationBulkheadService Concurrency Limits Tests")
class IntegrationBulkheadServiceTest {

    private IntegrationBulkheadService bulkheadService;

    @BeforeEach
    void setUp() {
        // Bulkhead with max 2 concurrent calls
        bulkheadService = new IntegrationBulkheadService(2);
    }

    @Test
    @DisplayName("Allows requests when below concurrency limit")
    void allowsWithinLimit() {
        String result = bulkheadService.execute("greenhouse", () -> "success");
        assertEquals("success", result);
        assertEquals(2, bulkheadService.getAvailablePermits("greenhouse"));
    }

    @Test
    @DisplayName("Rejects requests when concurrency limit is saturated")
    void rejectsWhenSaturated() {
        // Acquire 2 permits to saturate
        assertTrue(bulkheadService.tryAcquire("greenhouse"));
        assertTrue(bulkheadService.tryAcquire("greenhouse"));
        assertEquals(0, bulkheadService.getAvailablePermits("greenhouse"));

        // 3rd request should fail fast with BulkheadFullException
        BulkheadFullException ex = assertThrows(BulkheadFullException.class, () ->
                bulkheadService.execute("greenhouse", () -> "should-fail"));
        assertEquals("greenhouse", ex.getBulkheadKey());
        assertEquals(2, ex.getMaxConcurrency());

        // Release one permit
        bulkheadService.release("greenhouse");
        assertEquals(1, bulkheadService.getAvailablePermits("greenhouse"));

        // Now should succeed
        String success = bulkheadService.execute("greenhouse", () -> "now-allowed");
        assertEquals("now-allowed", success);
    }
}
