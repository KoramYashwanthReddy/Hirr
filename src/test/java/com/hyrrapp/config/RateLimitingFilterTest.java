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
import java.util.List;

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

    @Test
    @DisplayName("Applies the shared auth rate limit to the API login endpoint")
    void testApiLoginIsRateLimited() throws ServletException, IOException {
        properties.setAuthRequestsPerMinute(15);
        when(rateLimitService.tryConsume("auth", "192.0.2.24", 15)).thenReturn(true);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
        request.setRemoteAddr("192.0.2.24");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = mock(FilterChain.class);

        filter.doFilter(request, response, filterChain);

        verify(rateLimitService).checkLimit("auth", "192.0.2.24", 15);
        verify(filterChain).doFilter(request, response);
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("Rejects API login requests after the auth rate limit is exhausted")
    void testApiLoginRateLimitReturns429() throws ServletException, IOException {
        properties.setAuthRequestsPerMinute(15);
        when(rateLimitService.tryConsume("auth", "192.0.2.25", 15)).thenReturn(false);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
        request.setRemoteAddr("192.0.2.25");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = mock(FilterChain.class);

        filter.doFilter(request, response, filterChain);

        verify(rateLimitService).checkLimit("auth", "192.0.2.25", 15);
        verify(filterChain, never()).doFilter(any(), any());
        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getHeader("Retry-After")).isNotBlank();
    }

    @Test
    @DisplayName("Uses the first untrusted proxy hop instead of a client-supplied leftmost forwarded address")
    void testForwardedAddressChainCannotSpoofTheRateLimitIdentity() throws ServletException, IOException {
        properties.setTrustedProxies(List.of("10.0.0.10"));
        properties.setTrustForwardedHeaders(true);
        when(rateLimitService.tryConsume(anyString(), anyString(), anyInt())).thenReturn(true);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/applications");
        request.setRemoteAddr("10.0.0.10");
        request.addHeader("X-Forwarded-For", "198.51.100.99, 203.0.113.7");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, mock(FilterChain.class));

        verify(rateLimitService).checkLimit("job_apply", "203.0.113.7", properties.getJobApplicationRequestsPerMinute());
    }

    @Test
    @DisplayName("Ignores malformed forwarded addresses and rate limits the trusted proxy address")
    void testMalformedForwardedAddressFallsBackToTrustedPeer() throws ServletException, IOException {
        properties.setTrustedProxies(List.of("10.0.0.10"));
        properties.setTrustForwardedHeaders(true);
        when(rateLimitService.tryConsume(anyString(), anyString(), anyInt())).thenReturn(true);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/applications");
        request.setRemoteAddr("10.0.0.10");
        request.addHeader("X-Forwarded-For", "spoofed-value");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, mock(FilterChain.class));

        verify(rateLimitService).checkLimit("job_apply", "10.0.0.10", properties.getJobApplicationRequestsPerMinute());
    }

    @Test
    void referralEvaluationRoutesUseDedicatedBoundedRateLimit() throws Exception {
        properties.setReferralSubmissionRequestsPerMinute(100);
        when(rateLimitService.tryConsume(anyString(), anyString(), anyInt())).thenReturn(true);
        for (String path : List.of("/api/v1/referrals/velocity/check", "/api/referrals/velocity/check",
                "/api/v1/referrals/anomalies/evaluate", "/api/referrals/anomalies/evaluate")) {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
            request.setRemoteAddr("192.0.2.24");
            filter.doFilter(request, new MockHttpServletResponse(), mock(FilterChain.class));
        }
        verify(rateLimitService, times(4)).checkLimit("referral_evaluation", "192.0.2.24", 10);
    }
}
