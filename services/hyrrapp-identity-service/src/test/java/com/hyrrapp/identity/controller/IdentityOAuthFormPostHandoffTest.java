package com.hyrrapp.identity.controller;

import com.hyrrapp.identity.dto.AuthResponse;
import com.hyrrapp.identity.entity.IdentityUser;
import com.hyrrapp.identity.service.IdentityAuthService;
import com.hyrrapp.identity.service.IdentityOAuthHandoffStore;
import com.hyrrapp.identity.service.IdentityOAuthService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class IdentityOAuthFormPostHandoffTest {
    @Test
    void appleLoginCallbackRedirectsWithOnlyFlagAndStoresTokensInOneTimeServerHandoff() throws Exception {
        IdentityOAuthService oauth = mock(IdentityOAuthService.class);
        IdentityAuthService auth = mock(IdentityAuthService.class);
        IdentityOAuthHandoffStore handoffs = mock(IdentityOAuthHandoffStore.class);
        IdentityOAuthController controller = new IdentityOAuthController(oauth, auth, handoffs);
        ReflectionTestUtils.setField(controller, "secureCookie", true);
        ReflectionTestUtils.setField(controller, "refreshCookieMaxAgeMs", 900000L);
        ReflectionTestUtils.setField(controller, "frontendCallbackPath", "/oauth-callback");
        IdentityUser user = IdentityUser.builder().id(11L).email("person@example.test").build();
        when(oauth.completeFormPost(eq("apple"), eq("provider-code"), eq("state_123"), eq("browser-binding")))
                .thenReturn(new IdentityOAuthService.OAuthCompletion("LOGIN", user));
        AuthResponse authResponse = AuthResponse.of("access-token-secret", "refresh-token-secret", 900L, null);
        when(auth.loginWithExternalIdentity(eq(user), any())).thenReturn(authResponse);
        when(handoffs.create(any())).thenReturn("opaque-handoff-handle");
        MockHttpServletRequest request = requestWithBinding("state_123", "browser-binding");
        MockHttpServletResponse response = new MockHttpServletResponse();

        var result = controller.callbackFormPost("apple", "provider-code", "state_123", request, response);

        assertEquals(303, result.getStatusCode().value());
        String location = result.getHeaders().getLocation().toString();
        assertEquals("/oauth-callback?provider=apple&oauth_handoff=1", location);
        assertFalse(location.contains("access-token-secret"));
        assertFalse(location.contains("refresh-token-secret"));
        assertFalse(location.contains("provider-code"));
        assertTrue(response.getHeaders("Set-Cookie").stream().anyMatch(c -> c.startsWith("HYRR_REFRESH_TOKEN=")
                && c.contains("HttpOnly") && c.contains("Secure") && c.contains("SameSite=Lax")));
        assertTrue(response.getHeaders("Set-Cookie").stream().anyMatch(c -> c.startsWith("HYRR_OAUTH_HANDOFF=opaque-handoff-handle") && c.contains("HttpOnly")));
        var payload = org.mockito.ArgumentCaptor.forClass(IdentityOAuthHandoffStore.HandoffResult.class);
        verify(handoffs).create(payload.capture());
        assertEquals("access-token-secret", payload.getValue().authentication().getAccessToken());
        assertNull(payload.getValue().authentication().getRefreshToken());
    }

    @Test
    void appleLinkCallbackHandoffDoesNotIssueOrReturnAuthenticationTokens() throws Exception {
        IdentityOAuthService oauth = mock(IdentityOAuthService.class);
        IdentityAuthService auth = mock(IdentityAuthService.class);
        IdentityOAuthHandoffStore handoffs = mock(IdentityOAuthHandoffStore.class);
        IdentityOAuthController controller = new IdentityOAuthController(oauth, auth, handoffs);
        ReflectionTestUtils.setField(controller, "secureCookie", true);
        ReflectionTestUtils.setField(controller, "frontendCallbackPath", "/oauth-callback");
        when(oauth.completeFormPost(eq("apple"), eq("code"), eq("state_123"), eq("binding")))
                .thenReturn(new IdentityOAuthService.OAuthCompletion("LINK", null));
        when(handoffs.create(any())).thenReturn("opaque-handoff-handle");

        var result = controller.callbackFormPost("apple", "code", "state_123",
                requestWithBinding("state_123", "binding"), new MockHttpServletResponse());

        assertEquals(303, result.getStatusCode().value());
        verifyNoInteractions(auth);
        var payload = org.mockito.ArgumentCaptor.forClass(IdentityOAuthHandoffStore.HandoffResult.class);
        verify(handoffs).create(payload.capture());
        assertEquals("LINK", payload.getValue().intent());
        assertTrue(payload.getValue().linked());
        assertNull(payload.getValue().authentication());
    }

    private MockHttpServletRequest requestWithBinding(String state, String binding) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addParameter("code", "provider-code");
        request.addParameter("state", state);
        String digest = Base64.getUrlEncoder().withoutPadding().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(state.getBytes(StandardCharsets.UTF_8)));
        String name = "HYRR_OAUTH_TX_" + digest;
        request.setCookies(new Cookie(name, binding));
        return request;
    }
}
