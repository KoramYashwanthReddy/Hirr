package com.hyrrapp.identity.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class IdentityAuthAuthorityFilterTest {

    @Test
    void authIngressIsUnavailableWhileIdentityWriterIsDisabled() throws Exception {
        IdentityAuthAuthorityFilter filter = new IdentityAuthAuthorityFilter();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean reached = new AtomicBoolean();

        filter.doFilter(new MockHttpServletRequest("POST", "/api/v1/identity/register"), response,
                (request, result) -> reached.set(true));

        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(response.getContentAsString()).contains("IDENTITY_WRITER_DISABLED");
        assertThat(reached).isFalse();
    }

    @Test
    void authIngressPassesOnlyWhenIdentityWriterIsExplicitlyEnabled() throws Exception {
        IdentityAuthAuthorityFilter filter = new IdentityAuthAuthorityFilter();
        ReflectionTestUtils.setField(filter, "authoritativeWriteEnabled", true);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean reached = new AtomicBoolean();

        filter.doFilter(new MockHttpServletRequest("POST", "/api/auth/login"), response,
                (request, result) -> reached.set(true));

        assertThat(reached).isTrue();
        assertThat(response.getStatus()).isEqualTo(200);
    }
}
