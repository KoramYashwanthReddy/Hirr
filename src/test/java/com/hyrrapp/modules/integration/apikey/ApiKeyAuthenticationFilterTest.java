package com.hyrrapp.modules.integration.apikey;

import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.config.RateLimitService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.CustomUserDetailsService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.apikey.entity.PlatformApiKey;
import com.hyrrapp.modules.integration.apikey.model.ApiKeyScopePermission;
import com.hyrrapp.modules.integration.apikey.security.ApiKeyAuthenticationFilter;
import com.hyrrapp.modules.integration.apikey.security.ApiKeyAuthenticationToken;
import com.hyrrapp.modules.integration.apikey.service.PlatformApiKeyService;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ApiKeyAuthenticationFilterTest {
    private final PlatformApiKeyService keys = mock(PlatformApiKeyService.class);
    private final UserRepository users = mock(UserRepository.class);
    private final CustomUserDetailsService details = mock(CustomUserDetailsService.class);
    private final TenantAuthorizationService tenants = mock(TenantAuthorizationService.class);
    private final RateLimitService limits = mock(RateLimitService.class);
    private final ApiKeyAuthenticationFilter filter = new ApiKeyAuthenticationFilter(keys, users, details, tenants, limits);

    @BeforeEach
    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void keyHasOnlyScopeAuthoritiesAndNeverRetainsRawSecret() {
        PlatformApiKey key = key(IntegrationScope.PLATFORM, null);
        UserPrincipal owner = owner(Role.SUPER_ADMIN);
        ApiKeyAuthenticationToken token = new ApiKeyAuthenticationToken(key, owner, "synthetic-secret");

        assertTrue(token.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("SCOPE_MANAGE_INTEGRATIONS")));
        assertTrue(token.getAuthorities().stream().noneMatch(a -> a.getAuthority().startsWith("ROLE_")));
        assertNull(token.getCredentials());
    }

    @Test
    void companyKeyRequiresMatchingHeaderAndCurrentMembership() throws Exception {
        PlatformApiKey key = key(IntegrationScope.COMPANY, 77L);
        prepare(key, owner(Role.USER));
        when(tenants.isUserAuthorizedForTenant(3L, 77L)).thenReturn(true);

        MockHttpServletRequest missing = request();
        MockHttpServletResponse missingResponse = new MockHttpServletResponse();
        FilterChain missingChain = mock(FilterChain.class);
        filter.doFilter(missing, missingResponse, missingChain);
        assertEquals(403, missingResponse.getStatus());
        verifyNoInteractions(missingChain);

        MockHttpServletRequest allowed = request();
        allowed.addHeader("X-Company-ID", "77");
        MockHttpServletResponse allowedResponse = new MockHttpServletResponse();
        FilterChain allowedChain = mock(FilterChain.class);
        filter.doFilter(allowed, allowedResponse, allowedChain);
        assertEquals(200, allowedResponse.getStatus());
        verify(allowedChain).doFilter(any(), any());

        when(tenants.isUserAuthorizedForTenant(3L, 77L)).thenReturn(false);
        MockHttpServletResponse revokedResponse = new MockHttpServletResponse();
        FilterChain revokedChain = mock(FilterChain.class);
        filter.doFilter(allowed, revokedResponse, revokedChain);
        assertEquals(403, revokedResponse.getStatus());
        verifyNoInteractions(revokedChain);
    }

    private void prepare(PlatformApiKey key, UserPrincipal principal) {
        when(keys.authenticateKey("synthetic-key")).thenReturn(Optional.of(key));
        when(users.findById(3L)).thenReturn(Optional.of(User.builder().id(3L).email("owner@example.test").build()));
        when(details.loadUserByUsername("owner@example.test")).thenReturn(principal);
        when(limits.checkLimit(eq("api_key"), eq("key-3"), anyInt()))
                .thenReturn(new RateLimitService.RateLimitResult(true, 60, 59, 60));
    }

    private MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/integrations/adapters");
        request.addHeader("X-API-Key", "synthetic-key");
        return request;
    }

    private PlatformApiKey key(IntegrationScope scope, Long companyId) {
        PlatformApiKey key = PlatformApiKey.builder()
                .keyIdentifier("key-3")
                .ownerUserId(3L)
                .ownershipScope(scope)
                .companyId(companyId)
                .build();
        key.setScopePermissions(Set.of(ApiKeyScopePermission.MANAGE_INTEGRATIONS));
        return key;
    }

    private UserPrincipal owner(Role role) {
        return UserPrincipal.builder().id(3L).email("owner@example.test")
                .role(role).enabled(true).accountNonLocked(true).accountNonExpired(true)
                .authorities(Set.of(new SimpleGrantedAuthority("ROLE_" + role.name()))).build();
    }
}
