package com.hyrrapp.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class CorrelationFilterTest {

    private final CorrelationFilter filter = new CorrelationFilter();

    @Test
    @DisplayName("Should generate request ID when header is missing")
    void testGenerateRequestId() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/applications");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, filterChain);

        String requestId = response.getHeader("X-Request-ID");
        assertThat(requestId).isNotNull().isNotBlank();
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Should preserve valid incoming request ID")
    void testPreserveIncomingRequestId() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/applications");
        request.addHeader("X-Request-ID", "custom-client-request-id-12345");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, filterChain);

        String requestId = response.getHeader("X-Request-ID");
        assertThat(requestId).isEqualTo("custom-client-request-id-12345");
    }
}
