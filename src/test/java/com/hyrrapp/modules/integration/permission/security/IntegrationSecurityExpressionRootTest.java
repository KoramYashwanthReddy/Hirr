package com.hyrrapp.modules.integration.permission.security;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.permission.model.IntegrationPermission;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IntegrationSecurityExpressionRootTest {

    @Mock
    private IntegrationAuthorizationService authorizationService;

    @InjectMocks
    private IntegrationSecurityExpressionRoot securityExpressionRoot;

    private UserPrincipal userPrincipal;
    private Authentication userAuth;

    @BeforeEach
    void setUp() {
        userPrincipal = UserPrincipal.builder()
                .id(10L)
                .email("admin@acme.com")
                .role(Role.USER)
                .authorities(Set.of(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .enabled(true)
                .build();

        userAuth = new UsernamePasswordAuthenticationToken(userPrincipal, "credentials", userPrincipal.getAuthorities());
    }

    @Test
    @DisplayName("hasPermission delegates to IntegrationAuthorizationService when authenticated")
    void testHasPermissionSuccess() {
        when(authorizationService.hasPermission(eq(userPrincipal), eq(IntegrationPermission.INTEGRATION_INSTANCE_READ), eq(IntegrationScope.COMPANY), eq(101L)))
                .thenReturn(true);

        boolean result = securityExpressionRoot.hasPermission(userAuth, "INTEGRATION_INSTANCE_READ", IntegrationScope.COMPANY, 101L);

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("hasPermission returns false when authentication is null or unauthenticated")
    void testHasPermissionUnauthenticated() {
        assertThat(securityExpressionRoot.hasPermission(null, "INTEGRATION_INSTANCE_READ")).isFalse();

        Authentication anonAuth = new AnonymousAuthenticationToken("key", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")));
        assertThat(securityExpressionRoot.hasPermission(anonAuth, "INTEGRATION_INSTANCE_READ")).isFalse();
    }

    @Test
    @DisplayName("hasPermission defaults scope to COMPANY when targetCompanyId is provided")
    void testHasPermissionScopeDefaulting() {
        when(authorizationService.hasPermission(eq(userPrincipal), eq(IntegrationPermission.INTEGRATION_CONNECT), eq(IntegrationScope.COMPANY), eq(101L)))
                .thenReturn(true);

        boolean result = securityExpressionRoot.hasPermission(userAuth, "INTEGRATION_CONNECT", null, 101L);

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("hasCapability delegates to IntegrationAuthorizationService")
    void testHasCapabilitySuccess() {
        when(authorizationService.hasCapability(eq(userPrincipal), eq(IntegrationCapability.TEST_CONNECTION), eq(IntegrationScope.COMPANY), eq(101L)))
                .thenReturn(true);

        boolean result = securityExpressionRoot.hasCapability(userAuth, "TEST_CONNECTION", IntegrationScope.COMPANY, 101L);

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("canAccessCompany evaluates company scope access")
    void testCanAccessCompany() {
        when(authorizationService.canAccessScope(eq(userPrincipal), eq(IntegrationScope.COMPANY), eq(101L)))
                .thenReturn(true);

        boolean result = securityExpressionRoot.canAccessCompany(userAuth, 101L);

        assertThat(result).isTrue();
    }
}
