package com.hyrrapp.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class RateLimitingFilterTest {

    private final RateLimiterProperties properties = new RateLimiterProperties();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RateLimitingFilter filter = new RateLimitingFilter(properties, objectMapper);

    @Test
    @DisplayName("Should allow requests within rate limit threshold")
    void testAllowWithinLimit() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/applications");
        request.setRemoteAddr("192.168.1.100");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(200);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Should return 429 when rate limit exceeded")
    void testRateLimitExceeded() throws ServletException, IOException {
        properties.setRequestsPerMinute(2);

        FilterChain filterChain = mock(FilterChain.class);

        MockHttpServletRequest request1 = new MockHttpServletRequest("GET", "/api/applications");
        request1.setRemoteAddr("192.168.1.200");
        MockHttpServletResponse response1 = new MockHttpServletResponse();
        filter.doFilterInternal(request1, response1, filterChain);

        MockHttpServletRequest request2 = new MockHttpServletRequest("GET", "/api/applications");
        request2.setRemoteAddr("192.168.1.200");
        MockHttpServletResponse response2 = new MockHttpServletResponse();
        filter.doFilterInternal(request2, response2, filterChain);

        MockHttpServletRequest request3 = new MockHttpServletRequest("GET", "/api/applications");
        request3.setRemoteAddr("192.168.1.200");
        MockHttpServletResponse response3 = new MockHttpServletResponse();
        filter.doFilterInternal(request3, response3, filterChain);

        assertThat(response3.getStatus()).isEqualTo(429);
        assertThat(response3.getHeader("Retry-After")).isEqualTo("60");
    }
}
