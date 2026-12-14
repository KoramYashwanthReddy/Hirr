package com.hyrrapp.modules.auth;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.common.tenant.TenantDataIsolationGuard;
import com.hyrrapp.config.ConfigurationSafetyValidator;
import com.hyrrapp.gateway.SanitizedHeaderHttpServletRequestWrapper;
import com.hyrrapp.modules.auth.dto.ForgotPasswordRequest;
import com.hyrrapp.modules.auth.dto.ForgotPasswordResponse;
import com.hyrrapp.modules.auth.dto.LoginRequest;
import com.hyrrapp.modules.auth.dto.ResetPasswordRequest;
import com.hyrrapp.modules.auth.entity.RefreshToken;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.RefreshTokenRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.AuthService;
import com.hyrrapp.modules.auth.service.RefreshTokenService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.dto.CreateUserRequest;
import com.hyrrapp.modules.superadmin.dto.UpdateUserRequest;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * MODULE 41 — ENTERPRISE SECURITY, RBAC, TENANT ISOLATION & SECRETS MANAGEMENT
 * Comprehensive Automated Verification Test Suite
 */
@SpringBootTest
@ActiveProfiles("test")
public class Module41EnterpriseSecurityIntegrationTest {

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private AuthService authService;

    @MockitoBean
    private com.hyrrapp.modules.auth.service.RedisPasswordResetStore passwordResetStore;

    @MockitoBean
    private com.hyrrapp.modules.email.service.EmailCommunicationService emailCommunicationService;

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private TenantAuthorizationService tenantAuthorizationService;

    @Autowired
    private TenantDataIsolationGuard tenantDataIsolationGuard;

    @Autowired
    private SuperAdminService superAdminService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ConfigurationSafetyValidator configurationSafetyValidator;

    private User regularUser;
    private User superAdminUser;
    private User adminUser;
    private Company companyA;
    private Company companyB;

    private static final String DEFAULT_PASSWORD = "EnterpriseSecurePass123!";

    @BeforeEach
    public void setUp() {
        refreshTokenRepository.deleteAll();

        // 1. Setup Company A & B
        companyA = companyRepository.save(Company.builder()
                .name("Company Alpha " + System.currentTimeMillis())
                .domain("alpha-" + System.currentTimeMillis() + ".com")
                .status("ACTIVE")
                .deleted(false)
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Company Beta " + System.currentTimeMillis())
                .domain("beta-" + System.currentTimeMillis() + ".com")
                .status("ACTIVE")
                .deleted(false)
                .build());

        // 2. Setup Super Admin
        superAdminUser = userRepository.save(User.builder()
                .name("Super Administrator")
                .firstName("Super")
                .lastName("Admin")
                .email("superadmin-" + System.currentTimeMillis() + "@hyrrapp.com")
                .password(passwordEncoder.encode(DEFAULT_PASSWORD))
                .role(Role.SUPER_ADMIN)
                .status("ACTIVE")
                .active(true)
                .build());

        // 3. Setup Standard Admin
        adminUser = userRepository.save(User.builder()
                .name("Platform Admin")
                .firstName("Platform")
                .lastName("Admin")
                .email("admin-" + System.currentTimeMillis() + "@hyrrapp.com")
                .password(passwordEncoder.encode(DEFAULT_PASSWORD))
                .role(Role.ADMIN)
                .status("ACTIVE")
                .active(true)
                .build());

        // 4. Setup Regular User (Recruiter in Company A)
        regularUser = userRepository.save(User.builder()
                .name("Alpha Recruiter")
                .firstName("Alpha")
                .lastName("Recruiter")
                .email("recruiter-" + System.currentTimeMillis() + "@alpha.com")
                .password(passwordEncoder.encode(DEFAULT_PASSWORD))
                .role(Role.USER)
                .status("ACTIVE")
                .active(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(regularUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
    }

    @AfterEach
    public void tearDown() {
        TenantContextHolder.clear();
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    // =========================================================================
    // SECTION 1: AUTHENTICATION & ACCOUNT STATUS ENFORCEMENT
    // =========================================================================

    @Test
    @DisplayName("SEC-AUTH-01: Valid credentials produce JWT and refresh token")
    public void testSuccessfulAuthentication() {
        LoginRequest request = new LoginRequest(regularUser.getEmail(), DEFAULT_PASSWORD);
        var response = authService.login(request);

        assertThat(response).isNotNull();
        assertThat(response.getAccessToken()).isNotBlank();
        assertThat(response.getRefreshToken()).isNotBlank();
        assertThat(jwtTokenProvider.validateToken(response.getAccessToken())).isTrue();
        assertThat(jwtTokenProvider.getUsernameFromToken(response.getAccessToken())).isEqualTo(regularUser.getEmail());
    }

    @Test
    @DisplayName("SEC-AUTH-02: Invalid credentials throw BadCredentialsException without disclosing details")
    public void testInvalidPasswordFailure() {
        LoginRequest request = new LoginRequest(regularUser.getEmail(), "WrongPassword999!");
        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    @DisplayName("SEC-AUTH-03: Suspended or disabled user account is marked locked and non-enabled")
    public void testDisabledAccountSecurityEnforcement() {
        regularUser.setActive(false);
        regularUser.setStatus("SUSPENDED");
        userRepository.save(regularUser);

        UserPrincipal principal = UserPrincipal.create(regularUser);
        assertThat(principal.isEnabled()).isFalse();
        assertThat(principal.isAccountNonLocked()).isFalse();
    }

    // =========================================================================
    // SECTION 2: JWT VALIDATION, SIGNATURE & ALGORITHM HARDENING
    // =========================================================================

    @Test
    @DisplayName("SEC-JWT-01: Tampered token signature is strictly rejected")
    public void testTamperedTokenRejection() {
        UserPrincipal principal = UserPrincipal.create(regularUser);
        String token = jwtTokenProvider.generateTokenFromUserDetails(principal);

        String tampered = token.substring(0, token.length() - 3) + "xyz";
        assertThat(jwtTokenProvider.validateToken(tampered)).isFalse();
    }

    @Test
    @DisplayName("SEC-JWT-02: Unsigned token (alg: none) is strictly rejected")
    public void testAlgorithmConfusionRejection() {
        String unsignedToken = "eyJhbGciOiJub25lIiwidHlwIjoiSldUIn0.eyJzdWIiOiJhdHRhY2tlckBleGFtcGxlLmNvbSIsInJvbGUiOiJBRE1JTiJ9.";
        assertThat(jwtTokenProvider.validateToken(unsignedToken)).isFalse();
    }

    @Test
    @DisplayName("SEC-JWT-03: Null, empty, and blank tokens fail validation safely")
    public void testEmptyTokenRejection() {
        assertThat(jwtTokenProvider.validateToken(null)).isFalse();
        assertThat(jwtTokenProvider.validateToken("")).isFalse();
        assertThat(jwtTokenProvider.validateToken("   ")).isFalse();
    }

    @Test
    @DisplayName("SEC-JWT-04: Weak JWT key (<256 bits) throws IllegalStateException")
    public void testWeakKeyRejection() {
        JwtTokenProvider weakProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(weakProvider, "jwtSecret", "short-secret-key");
        assertThatThrownBy(weakProvider::init)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 256 bits");
    }

    // =========================================================================
    // SECTION 3: REFRESH TOKEN LIFECYCLE & PASSWORD RESET
    // =========================================================================

    @Test
    @DisplayName("SEC-REFRESH-01: Refresh token rotation issues new token and revokes predecessor")
    public void testRefreshTokenRotation() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        var initial = refreshTokenService.createRefreshToken(regularUser, request);

        var rotated = refreshTokenService.rotateRefreshToken(initial.getRawToken(), request);
        assertThat(rotated.getRefreshToken()).isNotEqualTo(initial.getRawToken());

        RefreshToken oldToken = refreshTokenRepository.findByTokenHash(initial.getTokenHash()).orElseThrow();
        assertThat(oldToken.isRevoked()).isTrue();
        assertThat(oldToken.getRevokedReason()).isEqualTo("ROTATED");
    }

    @Test
    @DisplayName("SEC-REFRESH-02: Refresh token replay attack revokes entire token family")
    public void testRefreshTokenReplayRevocation() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        var tokenA = refreshTokenService.createRefreshToken(regularUser, request);

        // First rotation (valid)
        var tokenB = refreshTokenService.rotateRefreshToken(tokenA.getRawToken(), request);

        // Replay of compromised token A
        assertThatThrownBy(() -> refreshTokenService.rotateRefreshToken(tokenA.getRawToken(), request))
                .isInstanceOf(UnauthorizedException.class);

        // Verify token B is now revoked
        String tokenBHash = refreshTokenService.hashToken(tokenB.getRefreshToken());
        RefreshToken recordB = refreshTokenRepository.findByTokenHash(tokenBHash).orElseThrow();
        assertThat(recordB.isRevoked()).isTrue();
        assertThat(recordB.getRevokedReason()).isEqualTo("SUSPECTED_TOKEN_REPLAY_ATTACK");
    }

    @Test
    @DisplayName("SEC-REFRESH-03: Password reset invalidates active refresh tokens")
    public void testPasswordResetRevokesActiveTokens() {
        java.util.Map<String, com.hyrrapp.modules.auth.service.RedisPasswordResetStore.Credential> resetTokens = new java.util.HashMap<>();
        org.mockito.Mockito.when(passwordResetStore.issue(org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyString()))
                .thenAnswer(call -> {
                    resetTokens.put(call.getArgument(2), new com.hyrrapp.modules.auth.service.RedisPasswordResetStore.Credential(call.getArgument(0), call.getArgument(1)));
                    return true;
                });
        org.mockito.Mockito.when(passwordResetStore.consume(org.mockito.ArgumentMatchers.anyString()))
                .thenAnswer(call -> resetTokens.remove(call.getArgument(0)));
        MockHttpServletRequest request = new MockHttpServletRequest();
        refreshTokenService.createRefreshToken(regularUser, request);
        refreshTokenService.createRefreshToken(regularUser, request);

        List<RefreshToken> activeBefore = refreshTokenRepository.findAllByUserAndRevokedFalse(regularUser);
        assertThat(activeBefore).hasSize(2);

        // Initiate forgot password
        ForgotPasswordResponse forgotResp = authService.forgotPassword(new ForgotPasswordRequest(regularUser.getEmail()));
        assertThat(forgotResp.getResetToken()).isNull();
        org.mockito.ArgumentCaptor<com.hyrrapp.modules.email.dto.SendEmailRequest> emailCaptor =
                org.mockito.ArgumentCaptor.forClass(com.hyrrapp.modules.email.dto.SendEmailRequest.class);
        org.mockito.Mockito.verify(emailCommunicationService).sendEmail(emailCaptor.capture());
        String rawToken = String.valueOf(emailCaptor.getValue().getTemplateVariables().get("token"));
        assertThat(rawToken).isNotBlank();

        // Perform password reset
        ResetPasswordRequest resetReq = new ResetPasswordRequest(
                regularUser.getEmail(),
                rawToken,
                "BrandNewEnterprisePass123!"
        );
        authService.resetPassword(resetReq);

        // Active tokens must now be revoked
        List<RefreshToken> activeAfter = refreshTokenRepository.findAllByUserAndRevokedFalse(regularUser);
        assertThat(activeAfter).isEmpty();
    }

    // =========================================================================
    // SECTION 4: ENTERPRISE RBAC & PRIVILEGE ESCALATION PREVENTION
    // =========================================================================

    @Test
    @DisplayName("SEC-RBAC-01: Canonical role taxonomy is fully represented")
    public void testCanonicalRoleTaxonomy() {
        Set<String> roles = java.util.Arrays.stream(Role.values())
                .map(Enum::name)
                .collect(Collectors.toSet());

        assertThat(roles).contains(
                "SUPER_ADMIN",
                "ADMIN",
                "COMPANY_OWNER",
                "COMPANY_ADMIN",
                "RECRUITER",
                "HIRING_MANAGER",
                "INTERVIEWER",
                "MODERATOR",
                "USER"
        );
    }

    @Test
    @DisplayName("SEC-RBAC-02: Non-SUPER_ADMIN cannot create a SUPER_ADMIN account")
    public void testPrivilegeEscalationCreateSuperAdminBlocked() {
        CreateUserRequest req = CreateUserRequest.builder()
                .name("Malicious Super Admin")
                .email("fake.superadmin@example.com")
                .role(Role.SUPER_ADMIN)
                .password("Password123!")
                .build();

        // Admin attempting to create SUPER_ADMIN must be rejected
        assertThatThrownBy(() -> superAdminService.createUser(req, adminUser.getEmail()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Direct privileged role creation is disabled; use governed role assignment");
    }

    @Test
    @DisplayName("SEC-RBAC-03: Non-SUPER_ADMIN cannot promote a user to SUPER_ADMIN")
    public void testPrivilegeEscalationPromoteToSuperAdminBlocked() {
        UpdateUserRequest req = UpdateUserRequest.builder()
                .name(regularUser.getName())
                .email(regularUser.getEmail())
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build();

        // Admin attempting to elevate regular user to SUPER_ADMIN must be rejected
        assertThatThrownBy(() -> superAdminService.updateUser(regularUser.getId(), req, adminUser.getEmail()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Direct role changes are disabled; use governed role assignment");
    }

    @Test
    @DisplayName("SEC-RBAC-04: Non-SUPER_ADMIN cannot modify a SUPER_ADMIN account")
    public void testModifySuperAdminBlockedForNonSuperAdmin() {
        UpdateUserRequest req = UpdateUserRequest.builder()
                .name("Altered Name")
                .email(superAdminUser.getEmail())
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build();

        assertThatThrownBy(() -> superAdminService.updateUser(superAdminUser.getId(), req, adminUser.getEmail()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Only Super Administrators can modify a Super Administrator account");
    }

    // =========================================================================
    // SECTION 5: TENANT & COMPANY ISOLATION (ANTI-IDOR)
    // =========================================================================

    @Test
    @DisplayName("SEC-TENANT-01: TenantDataIsolationGuard permits matching tenant and blocks cross-tenant access")
    public void testTenantDataIsolationGuardEnforcement() {
        TenantContextDescriptor tenantContext = TenantContextDescriptor.builder()
                .tenantId(companyA.getId())
                .tenantName(companyA.getName())
                .userEmail(regularUser.getEmail())
                .globalAdmin(false)
                .tenantRole(CompanyRole.RECRUITER)
                .build();
        TenantContextHolder.setContext(tenantContext);

        // Accessing company A resource succeeds
        tenantDataIsolationGuard.assertBelongsToTenant(companyA.getId(), "JobPosting", 101L);

        // Accessing company B resource throws ResourceNotFoundException (prevent enumeration)
        assertThatThrownBy(() -> tenantDataIsolationGuard.assertBelongsToTenant(companyB.getId(), "JobPosting", 202L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("JobPosting");
    }

    @Test
    @DisplayName("SEC-TENANT-02: Global platform administrators have explicit cross-tenant visibility")
    public void testGlobalAdminCrossTenantVisibility() {
        TenantContextDescriptor adminContext = TenantContextDescriptor.builder()
                .tenantId(null)
                .tenantName("Global Administrator")
                .userEmail(superAdminUser.getEmail())
                .globalAdmin(true)
                .build();
        TenantContextHolder.setContext(adminContext);

        // SuperAdmin can inspect both Company A and Company B resources
        tenantDataIsolationGuard.assertBelongsToTenant(companyA.getId(), "CompanySettings", companyA.getId());
        tenantDataIsolationGuard.assertBelongsToTenant(companyB.getId(), "CompanySettings", companyB.getId());
    }

    @Test
    @DisplayName("SEC-TENANT-03: TenantAuthorizationService rejects user without active membership in target company")
    public void testUnauthorizedTenantContextResolutionBlocked() {
        UserPrincipal principal = UserPrincipal.create(regularUser);

        // User belongs to Company A; requesting Company B context must be rejected
        assertThatThrownBy(() -> tenantAuthorizationService.resolveAndValidateTenant(principal, companyB.getId()))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("do not have active membership");
    }

    // =========================================================================
    // SECTION 6: GATEWAY HEADER SANITIZATION & SECRETS CONFIGURATION
    // =========================================================================

    @Test
    @DisplayName("SEC-GATEWAY-01: SanitizedHeaderHttpServletRequestWrapper drops untrusted external spoofed headers")
    public void testUntrustedHeaderSanitization() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Internal-Service-Key", "forged-internal-key");
        request.addHeader("X-Tenant-ID", String.valueOf(companyB.getId()));
        request.addHeader("X-Caller-Service", "spoofed-service");
        request.addHeader("X-User-Roles", "ROLE_SUPER_ADMIN");
        request.addHeader("Authorization", "Bearer legitimate-token");
        request.addHeader("Content-Type", "application/json");

        SanitizedHeaderHttpServletRequestWrapper wrapper = new SanitizedHeaderHttpServletRequestWrapper(request);

        // Forged internal headers must be stripped
        assertThat(wrapper.getHeader("X-Internal-Service-Key")).isNull();
        assertThat(wrapper.getHeader("X-Tenant-ID")).isNull();
        assertThat(wrapper.getHeader("X-Caller-Service")).isNull();
        assertThat(wrapper.getHeader("X-User-Roles")).isNull();

        // Legitimate headers must be preserved
        assertThat(wrapper.getHeader("Authorization")).isEqualTo("Bearer legitimate-token");
        assertThat(wrapper.getHeader("Content-Type")).isEqualTo("application/json");
    }

    @Test
    @DisplayName("SEC-CONFIG-01: ConfigurationSafetyValidator verifies safe production configuration")
    public void testConfigurationSafetyValidation() {
        // Runs against active test configuration without error
        configurationSafetyValidator.validateConfigurationSafety();
    }
}
