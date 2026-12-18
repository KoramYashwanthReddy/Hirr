package com.hyrrapp.identity.security;

import com.hyrrapp.common.communication.InternalServiceProperties;
import com.hyrrapp.common.communication.InternalTenantContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class IdentityGatewayIngressFilterTest {

    private IdentityGatewayIngressFilter filter;

    @BeforeEach
    void setUp() {
        InternalServiceProperties properties = new InternalServiceProperties();
        properties.setInternalServiceKey("test-internal-key-that-is-long-enough");
        filter = new IdentityGatewayIngressFilter(properties);
        ReflectionTestUtils.setField(filter, "gatewayOnlyAuth", true);
    }

    @Test
    void rejectsDirectAuthenticationIngress() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void acceptsRequestsForwardedByGatewayWithSharedCredential() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
        request.addHeader(InternalTenantContext.HEADER_INTERNAL_KEY, "test-internal-key-that-is-long-enough");
        request.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, "hyrrapp-gateway");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isSameAs(request);
    }

    @Test
    void rejectsValidKeyFromNonGatewayCaller() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/identity/register");
        request.addHeader(InternalTenantContext.HEADER_INTERNAL_KEY, "test-internal-key-that-is-long-enough");
        request.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, "hyrrapp-core");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(403);
    }
}
