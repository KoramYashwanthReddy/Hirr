package com.hyrrapp.common.cutover;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@DisplayName("Legacy Monolith API Deprecation Filter Test Suite")
class LegacyMonolithDeprecationFilterTest {

    private final LegacyMonolithDeprecationFilter filter = new LegacyMonolithDeprecationFilter();

    @Test
    @DisplayName("Monolith /api/ endpoints receive RFC 8594 Deprecation, Sunset, and Canonical Headers")
    void testMonolithApiEndpointsReceiveDeprecationHeaders() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/notifications");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        verify(chain, times(1)).doFilter(request, response);
        assertThat(response.getHeader(LegacyMonolithDeprecationFilter.HEADER_DEPRECATION)).isEqualTo("true");
        assertThat(response.getHeader(LegacyMonolithDeprecationFilter.HEADER_SUNSET)).isNotBlank();
        assertThat(response.getHeader(LegacyMonolithDeprecationFilter.HEADER_LINK)).contains("successor-version");
        assertThat(response.getHeader(LegacyMonolithDeprecationFilter.HEADER_ARCH_STATUS)).isEqualTo("DEPRECATED_LEGACY_MONOLITH");
        assertThat(response.getHeader(LegacyMonolithDeprecationFilter.HEADER_CANONICAL_TARGET)).contains("services/*");
    }

    @Test
    @DisplayName("Monolith /internal/ endpoints receive Deprecation Headers")
    void testMonolithInternalEndpointsReceiveDeprecationHeaders() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/internal/v1/billing/reconcile");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        verify(chain, times(1)).doFilter(request, response);
        assertThat(response.getHeader(LegacyMonolithDeprecationFilter.HEADER_DEPRECATION)).isEqualTo("true");
        assertThat(response.getHeader(LegacyMonolithDeprecationFilter.HEADER_ARCH_STATUS)).isEqualTo("DEPRECATED_LEGACY_MONOLITH");
    }

    @Test
    @DisplayName("Static assets or public non-api routes do not attach API deprecation headers")
    void testStaticAssetsDoNotReceiveDeprecationHeaders() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/index.html");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        verify(chain, times(1)).doFilter(request, response);
        assertThat(response.getHeader(LegacyMonolithDeprecationFilter.HEADER_DEPRECATION)).isNull();
    }
}

