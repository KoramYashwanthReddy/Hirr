package com.hyrrapp.common.exception;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerServiceUnavailableTest {

    @Test
    void mapsUnavailableVelocityCounterTo503() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/referrals/velocity/check");
        var result = new GlobalExceptionHandler().handleServiceUnavailableException(
                new ServiceUnavailableException("Referral velocity counter is unavailable"), request);

        assertEquals(503, result.getStatusCode().value());
        assertNotNull(result.getBody());
        assertEquals(ErrorCode.SERVICE_UNAVAILABLE.name(), result.getBody().getCode());
    }
}
