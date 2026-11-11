package com.hyrrapp.modules.referral.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.config.RateLimitService;
import com.hyrrapp.config.RateLimiterProperties;
import com.hyrrapp.config.RateLimitingFilter;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("Module 91: Referral Rate Limiting & Abuse Protection Security Tests")
class ReferralRateLimitingSecurityTest {

    private RateLimiterProperties properties;
    private ObjectMapper objectMapper;
    private RateLimitService rateLimitService;
    private RateLimitingFilter filter;
    private FilterChain filterChain;

    @BeforeEach
    void setUp() {
        properties = new RateLimiterProperties();
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        rateLimitService = mock(RateLimitService.class);
        filterChain = mock(FilterChain.class);

        filter = new RateLimitingFilter(properties, objectMapper, rateLimitService);
    }

    @Test
    @DisplayName("Default referral rate limits are securely configured")
    void testReferralRateLimiterPropertiesDefaults() {
        assertThat(properties.getReferralSubmissionRequestsPerMinute()).isEqualTo(20);
        assertThat(properties.getReferralLinkResolutionRequestsPerMinute()).isEqualTo(60);
        assertThat(properties.getReferralRedemptionRequestsPerMinute()).isEqualTo(10);
        assertThat(properties.getReferralExportRequestsPerMinute()).isEqualTo(5);
        assertThat(properties.getReferralWalletHistoryRequestsPerMinute()).isEqualTo(60);
        assertThat(properties.getReferralCandidateLinkGenerationPerMinute()).isEqualTo(30);
        assertThat(properties.getReferralMaxRequestBodyBytes()).isEqualTo(262_144);
        assertThat(properties.getReferralMaxPageSize()).isEqualTo(100);
        assertThat(properties.getReferralMaxExportRows()).isEqualTo(5000);
    }

    @Test
    @DisplayName("Oversized payload on referral endpoint is rejected with HTTP 413 Payload Too Large")
    void testOversizedReferralPayload_Returns413() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/referrals/submit");
        // Exceed 256 KB
        request.setContent(new byte[300_000]);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(413);
        assertThat(response.getContentAsString()).contains("Payload Too Large");
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("Referral submission within limit passes through filter chain")
    void testReferralSubmission_WithinLimit_Allowed() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/referrals/submit");
        request.setContent("{}".getBytes());
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(rateLimitService.checkLimit(eq("referral_submit"), anyString(), eq(20)))
                .thenReturn(new RateLimitService.RateLimitResult(true, 20, 19, 60));

        filter.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getHeader("X-RateLimit-Limit")).isEqualTo("20");
        assertThat(response.getHeader("X-RateLimit-Remaining")).isEqualTo("19");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Exceeding referral submission rate limit returns HTTP 429 Too Many Requests with Retry-After header")
    void testReferralSubmission_ExceedingLimit_Returns429() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/referrals/submit");
        request.setContent("{}".getBytes());
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(rateLimitService.checkLimit(eq("referral_submit"), anyString(), eq(20)))
                .thenReturn(new RateLimitService.RateLimitResult(false, 20, 0, 45));

        filter.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getHeader("Retry-After")).isEqualTo("45");
        assertThat(response.getHeader("X-RateLimit-Remaining")).isEqualTo("0");
        assertThat(response.getContentAsString()).contains("Rate limit exceeded for referral_submit");
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("Referral credit redemption limit enforcement returns 429 when exhausted")
    void testReferralRedemption_RateLimitExceeded() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/credit-subscription-redemptions");
        request.setContent("{}".getBytes());
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(rateLimitService.checkLimit(eq("referral_redemption"), anyString(), eq(10)))
                .thenReturn(new RateLimitService.RateLimitResult(false, 10, 0, 60));

        filter.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getHeader("Retry-After")).isEqualTo("60");
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("Referral export limit enforcement returns 429 when exhausted")
    void testReferralExport_RateLimitExceeded() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/company/1/referrals/audit/reports/export.csv");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(rateLimitService.checkLimit(eq("referral_export"), anyString(), eq(5)))
                .thenReturn(new RateLimitService.RateLimitResult(false, 5, 0, 60));

        filter.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(429);
        verify(filterChain, never()).doFilter(any(), any());
    }
}
