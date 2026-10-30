package com.hyrrapp.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RateLimitingFilterTest {

    private final RateLimiterProperties properties = new RateLimiterProperties();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private RateLimitService rateLimitService;

    private RateLimitingFilter filter;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        objectMapper.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
        when(rateLimitService.checkLimit(anyString(), anyString(), anyInt())).thenCallRealMethod();
        filter = new RateLimitingFilter(properties, objectMapper, rateLimitService);
    }

    @Test
    @DisplayName("Should allow requests within rate limit threshold")
    void testAllowWithinLimit() throws ServletException, IOException {
        when(rateLimitService.tryConsume(anyString(), anyString(), anyInt())).thenReturn(true);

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
        when(rateLimitService.tryConsume(anyString(), anyString(), anyInt())).thenReturn(false);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/applications");
        request.setRemoteAddr("192.168.1.200");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getHeader("Retry-After")).isEqualTo("60");
    }
}
