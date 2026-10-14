package com.hyrrapp.modules.integration.consent.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.integration.consent.dto.*;
import com.hyrrapp.modules.integration.consent.entity.IntegrationConsent;
import com.hyrrapp.modules.integration.consent.entity.IntegrationConsentHistory;
import com.hyrrapp.modules.integration.consent.model.AuthorizationMethod;
import com.hyrrapp.modules.integration.consent.model.ConsentStatus;
import com.hyrrapp.modules.integration.consent.model.ProviderAuthStatus;
import com.hyrrapp.modules.integration.consent.repository.IntegrationConsentHistoryRepository;
import com.hyrrapp.modules.integration.consent.repository.IntegrationConsentRepository;
import com.hyrrapp.modules.integration.consent.service.impl.IntegrationConsentServiceImpl;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.oauth.config.OAuthProviderConfigRegistry;
import com.hyrrapp.modules.integration.oauth.entity.IntegrationExternalAccount;
import com.hyrrapp.modules.integration.oauth.model.ExternalAccountStatus;
import com.hyrrapp.modules.integration.oauth.repository.IntegrationExternalAccountRepository;
import com.hyrrapp.modules.integration.oauth.service.IntegrationOAuthService;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationConsentServiceTest {

    @Mock
    private IntegrationConsentRepository consentRepository;

    @Mock
    private IntegrationConsentHistoryRepository historyRepository;

    @Mock
    private IntegrationInstanceRepository instanceRepository;

    @Mock
    private IntegrationAuthorizationService authorizationService;

    @Mock
    private IntegrationExternalAccountRepository externalAccountRepository;

    @Mock
    private IntegrationOAuthService oauthService;

    @Mock
    private OAuthProviderConfigRegistry oauthProviderConfigRegistry;

    @Mock
    private IntegrationActivityLogRepository activityLogRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @InjectMocks
    private IntegrationConsentServiceImpl consentService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal companyAdminPrincipal;
    private UserPrincipal unaffiliatedPrincipal;
    private IntegrationInstance companyInstance;

    // CompanyMember fixtures
    private CompanyMember activeAdminMember;

    @BeforeEach
    void setUp() {
        User adminUser = User.builder()
                .id(1L)
                .firstName("Platform")
                .lastName("Admin")
                .email("admin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .build();
        adminPrincipal = UserPrincipal.create(adminUser);

        User companyUser = User.builder()
                .id(2L)
                .firstName("Company")
                .lastName("Admin")
                .email("admin@acme.com")
                .role(Role.USER)
                .build();
        companyAdminPrincipal = UserPrincipal.create(companyUser);

        User regularUser = User.builder()
                .id(3L)
                .firstName("Regular")
                .lastName("User")
                .email("user@other.com")
                .role(Role.USER)
                .build();
        unaffiliatedPrincipal = UserPrincipal.create(regularUser);

        companyInstance = IntegrationInstance.builder()
                .id(100L)
                .instanceKey("inst-github-100")
                .providerId("github")
                .name("Company GitHub")
                .scope(IntegrationScope.COMPANY)
                .companyId(50L)
                .userId(2L)
                .status(IntegrationLifecycleState.CONNECTED)
                .enabled(true)
                .build();

        activeAdminMember = CompanyMember.builder()
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
    }

    // ─── Helper: build a minimal pending consent ───────────────────────────────

    private IntegrationConsent pendingConsent(String scopes) {
        return IntegrationConsent.builder()
                .id(1L)
                .consentKey("csnt_test_1")
                .instanceId(100L)
                .providerId("github")
                .scope(IntegrationScope.COMPANY)
                .companyId(50L)
                .userId(2L)
                .requestingUserId(2L)
                .requestedScopes(scopes)
                .status(ConsentStatus.PENDING)
                .authorizationMethod(AuthorizationMethod.OAUTH2_PKCE)
                .build();
    }

    // ─── createConsentRequest ──────────────────────────────────────────────────

    @Test
    @DisplayName("createConsentRequest successfully creates a pending consent request")
    void testCreateConsentRequestSuccess() {
        when(instanceRepository.findById(100L)).thenReturn(Optional.of(companyInstance));
        when(authorizationService.canAccessScope(companyAdminPrincipal, IntegrationScope.COMPANY, 50L)).thenReturn(true);
        when(consentRepository.findPendingByInstanceId(100L)).thenReturn(List.of());
        when(consentRepository.save(any(IntegrationConsent.class))).thenAnswer(invocation -> {
            IntegrationConsent c = invocation.getArgument(0);
            c.setId(1L);
            c.setConsentKey("csnt_test_1");
            return c;
        });
        when(userRepository.findById(any())).thenReturn(Optional.empty());

        CreateConsentRequest request = CreateConsentRequest.builder()
                .instanceId(100L)
                .requestedScopes(Set.of("repo", "read:user"))
                .accessPurpose("Sync code repository for skills assessment")
                .authorizationMethod(AuthorizationMethod.OAUTH2_PKCE)
                .expiresInDays(30)
                .build();

        ConsentResponseDto response = consentService.createConsentRequest(companyAdminPrincipal, request);

        assertNotNull(response);
        assertEquals(ConsentStatus.PENDING, response.getStatus());
        assertEquals("github", response.getProviderId());
        assertEquals(IntegrationScope.COMPANY, response.getScope());
        assertEquals(50L, response.getCompanyId());
        assertEquals(2, response.getRequestedScopes().size());
        assertTrue(response.getGrantedScopes() == null || response.getGrantedScopes().isEmpty());

        verify(consentRepository).save(any(IntegrationConsent.class));
        verify(historyRepository).save(any(IntegrationConsentHistory.class));
    }

    @Test
    @DisplayName("createConsentRequest throws BadRequestException if requestedScopes is empty")
    void testCreateConsentRequestFailsEmptyScope() {
        CreateConsentRequest request = CreateConsentRequest.builder()
                .instanceId(100L)
                .requestedScopes(Set.of())
                .build();

        assertThrows(BadRequestException.class,
                () -> consentService.createConsentRequest(companyAdminPrincipal, request));

        verify(consentRepository, never()).save(any());
    }

    // ─── approveConsent ────────────────────────────────────────────────────────

    @Test
    @DisplayName("approveConsent successfully approves consent and grants requested scopes")
    void testApproveConsentSuccess() {
        IntegrationConsent pending = pendingConsent("repo,read:user");

        when(consentRepository.findByConsentKey("csnt_test_1")).thenReturn(Optional.of(pending));
        when(instanceRepository.findById(100L)).thenReturn(Optional.of(companyInstance));
        when(companyMemberRepository.findByUserIdAndCompanyId(2L, 50L)).thenReturn(Optional.of(activeAdminMember));
        when(externalAccountRepository.findByInstanceId(100L)).thenReturn(Optional.empty());
        when(consentRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(userRepository.findById(any())).thenReturn(Optional.empty());

        ApproveConsentRequest request = ApproveConsentRequest.builder()
                .approvedScopes(Set.of("repo", "read:user"))
                .build();

        ConsentResponseDto result = consentService.approveConsent(companyAdminPrincipal, "csnt_test_1", request);

        assertNotNull(result);
        assertEquals(ConsentStatus.APPROVED, result.getStatus());
        assertEquals(2, result.getGrantedScopes().size());
        assertNotNull(result.getApprovedAt());
        verify(historyRepository).save(argThat(h -> "CONSENT_APPROVED".equals(h.getAction())));
    }

    @Test
    @DisplayName("approveConsent prevents unauthorized scope escalation")
    void testApproveConsentPreventsScopeEscalation() {
        IntegrationConsent pending = pendingConsent("read:user");

        when(consentRepository.findByConsentKey("csnt_test_1")).thenReturn(Optional.of(pending));
        when(instanceRepository.findById(100L)).thenReturn(Optional.of(companyInstance));
        when(companyMemberRepository.findByUserIdAndCompanyId(2L, 50L)).thenReturn(Optional.of(activeAdminMember));

        // "repo" was NOT requested — this is scope escalation
        ApproveConsentRequest request = ApproveConsentRequest.builder()
                .approvedScopes(Set.of("read:user", "repo"))
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> consentService.approveConsent(companyAdminPrincipal, "csnt_test_1", request));

        assertTrue(ex.getMessage().contains("Cannot approve scopes that were not requested"));
    }

    @Test
    @DisplayName("approveConsent throws AccessDeniedException for user with no membership in the company")
    void testApproveConsentAccessDeniedForUnauthorizedUser() {
        IntegrationConsent pending = pendingConsent("repo");

        when(consentRepository.findByConsentKey("csnt_test_1")).thenReturn(Optional.of(pending));
        when(instanceRepository.findById(100L)).thenReturn(Optional.of(companyInstance));
        // User 3 is NOT a member of company 50
        when(companyMemberRepository.findByUserIdAndCompanyId(3L, 50L)).thenReturn(Optional.empty());

        ApproveConsentRequest request = ApproveConsentRequest.builder()
                .approvedScopes(Set.of("repo"))
                .build();

        assertThrows(AccessDeniedException.class,
                () -> consentService.approveConsent(unaffiliatedPrincipal, "csnt_test_1", request));
    }

    // ─── rejectConsent ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("rejectConsent transitions pending consent to REJECTED with reason")
    void testRejectConsentSuccess() {
        IntegrationConsent pending = pendingConsent("repo");

        when(consentRepository.findByConsentKey("csnt_test_1")).thenReturn(Optional.of(pending));
        when(instanceRepository.findById(100L)).thenReturn(Optional.of(companyInstance));
        when(companyMemberRepository.findByUserIdAndCompanyId(2L, 50L)).thenReturn(Optional.of(activeAdminMember));
        when(consentRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(userRepository.findById(any())).thenReturn(Optional.empty());

        RejectConsentRequest request = RejectConsentRequest.builder()
                .reason("Security review rejected access to full repositories")
                .build();

        ConsentResponseDto result = consentService.rejectConsent(companyAdminPrincipal, "csnt_test_1", request);

        assertEquals(ConsentStatus.REJECTED, result.getStatus());
        assertEquals("Security review rejected access to full repositories", result.getRejectionReason());
        verify(historyRepository).save(argThat(h -> "CONSENT_REJECTED".equals(h.getAction())));
    }

    // ─── revokeConsent ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("revokeConsent transitions approved consent to REVOKED and coordinates with OAuth provider revocation")
    void testRevokeConsentWithSuccessfulProviderCoordination() {
        IntegrationConsent approved = IntegrationConsent.builder()
                .id(1L)
                .consentKey("csnt_test_1")
                .instanceId(100L)
                .providerId("github")
                .scope(IntegrationScope.COMPANY)
                .companyId(50L)
                .userId(2L)
                .requestingUserId(2L)
                .requestedScopes("repo")
                .grantedScopes("repo")
                .status(ConsentStatus.APPROVED)
                .providerAuthStatus(ProviderAuthStatus.VERIFIED)
                .remoteRevocationStatus("NOT_ATTEMPTED")
                .build();

        IntegrationExternalAccount extAccount = IntegrationExternalAccount.builder()
                .id(200L)
                .instanceId(100L)
                .providerId("github")
                .externalAccountId("gh_12345")
                .status(ExternalAccountStatus.CONNECTED)
                .build();

        when(consentRepository.findByConsentKey("csnt_test_1")).thenReturn(Optional.of(approved));
        when(instanceRepository.findById(100L)).thenReturn(Optional.of(companyInstance));
        when(companyMemberRepository.findByUserIdAndCompanyId(2L, 50L)).thenReturn(Optional.of(activeAdminMember));
        when(externalAccountRepository.findByInstanceId(100L)).thenReturn(Optional.of(extAccount));
        when(consentRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(userRepository.findById(any())).thenReturn(Optional.empty());

        RevokeConsentRequest request = RevokeConsentRequest.builder()
                .reason("Integration decommissioned")
                .attemptProviderRevocation(true)
                .build();

        ConsentResponseDto result = consentService.revokeConsent(companyAdminPrincipal, "csnt_test_1", request);

        assertEquals(ConsentStatus.REVOKED, result.getStatus());
        assertEquals("Integration decommissioned", result.getRevocationReason());
        assertEquals("REVOKED_AT_PROVIDER", result.getRemoteRevocationStatus());
        assertNotNull(result.getRevokedAt());

        verify(oauthService).disconnectExternalAccount(
                eq(companyAdminPrincipal), eq(100L), anyString());
        verify(historyRepository).save(argThat(h -> "CONSENT_REVOKED".equals(h.getAction())));
    }

    @Test
    @DisplayName("revokeConsent tolerates remote provider failure and records FAILED_AT_PROVIDER without failing local revocation")
    void testRevokeConsentWithFailedProviderCoordination() {
        IntegrationConsent approved = IntegrationConsent.builder()
                .id(1L)
                .consentKey("csnt_test_1")
                .instanceId(100L)
                .providerId("github")
                .scope(IntegrationScope.COMPANY)
                .companyId(50L)
                .userId(2L)
                .requestingUserId(2L)
                .requestedScopes("repo")
                .grantedScopes("repo")
                .status(ConsentStatus.APPROVED)
                .providerAuthStatus(ProviderAuthStatus.VERIFIED)
                .remoteRevocationStatus("NOT_ATTEMPTED")
                .build();

        IntegrationExternalAccount extAccount = IntegrationExternalAccount.builder()
                .id(200L)
                .instanceId(100L)
                .providerId("github")
                .externalAccountId("gh_12345")
                .status(ExternalAccountStatus.CONNECTED)
                .build();

        when(consentRepository.findByConsentKey("csnt_test_1")).thenReturn(Optional.of(approved));
        when(instanceRepository.findById(100L)).thenReturn(Optional.of(companyInstance));
        when(companyMemberRepository.findByUserIdAndCompanyId(2L, 50L)).thenReturn(Optional.of(activeAdminMember));
        when(externalAccountRepository.findByInstanceId(100L)).thenReturn(Optional.of(extAccount));
        when(consentRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(userRepository.findById(any())).thenReturn(Optional.empty());
        doThrow(new RuntimeException("Provider remote connection timed out"))
                .when(oauthService).disconnectExternalAccount(eq(companyAdminPrincipal), eq(100L), anyString());

        RevokeConsentRequest request = RevokeConsentRequest.builder()
                .reason("Security policy change")
                .attemptProviderRevocation(true)
                .build();

        ConsentResponseDto result = consentService.revokeConsent(companyAdminPrincipal, "csnt_test_1", request);

        assertEquals(ConsentStatus.REVOKED, result.getStatus());
        assertEquals("FAILED_AT_PROVIDER", result.getRemoteRevocationStatus());
    }

    // ─── renewConsent ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("renewConsent with scope expansion resets status to PENDING and clears grants")
    void testRenewConsentWithExpandedScopes() {
        IntegrationConsent approved = IntegrationConsent.builder()
                .id(1L)
                .consentKey("csnt_test_1")
                .instanceId(100L)
                .providerId("github")
                .scope(IntegrationScope.COMPANY)
                .companyId(50L)
                .userId(2L)
                .requestingUserId(2L)
                .requestedScopes("read:user")
                .grantedScopes("read:user")
                .status(ConsentStatus.APPROVED)
                .build();

        when(consentRepository.findByConsentKey("csnt_test_1")).thenReturn(Optional.of(approved));
        when(instanceRepository.findById(100L)).thenReturn(Optional.of(companyInstance));
        when(companyMemberRepository.findByUserIdAndCompanyId(2L, 50L)).thenReturn(Optional.of(activeAdminMember));
        when(consentRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(userRepository.findById(any())).thenReturn(Optional.empty());

        RenewConsentRequest request = RenewConsentRequest.builder()
                .requestedScopes(Set.of("read:user", "repo")) // expanded scope
                .expiresInDays(60)
                .build();

        ConsentResponseDto result = consentService.renewConsent(companyAdminPrincipal, "csnt_test_1", request);

        assertEquals(ConsentStatus.PENDING, result.getStatus());
        assertTrue(result.getGrantedScopes() == null || result.getGrantedScopes().isEmpty());
        assertEquals(Set.of("read:user", "repo"), result.getRequestedScopes());
        verify(historyRepository).save(argThat(h -> "CONSENT_RENEWAL_SCOPE_EXPANSION".equals(h.getAction())));
    }

    // ─── evaluateInstanceConsent ───────────────────────────────────────────────

    @Test
    @DisplayName("evaluateInstanceConsent returns unauthorized when no active approved consent exists")
    void testEvaluateInstanceConsentNoActiveConsent() {
        when(instanceRepository.findById(100L)).thenReturn(Optional.of(companyInstance));
        when(companyMemberRepository.findByUserIdAndCompanyId(2L, 50L)).thenReturn(Optional.of(activeAdminMember));
        when(consentRepository.findActiveApprovedByInstanceId(eq(100L), any(LocalDateTime.class)))
                .thenReturn(List.of());
        when(consentRepository.findPendingByInstanceId(100L)).thenReturn(List.of());

        ConsentStatusEvaluationDto eval = consentService.evaluateInstanceConsent(companyAdminPrincipal, 100L);

        assertNotNull(eval);
        assertFalse(eval.isAuthorized());
        assertEquals(ConsentStatus.REJECTED, eval.getStatus());
    }

    // ─── hasEffectiveScope ─────────────────────────────────────────────────────

    @Test
    @DisplayName("hasEffectiveScope returns true only when approved, unexpired, and scope is granted")
    void testHasEffectiveScope() {
        IntegrationConsent approved = IntegrationConsent.builder()
                .id(1L)
                .instanceId(100L)
                .providerId("github")
                .status(ConsentStatus.APPROVED)
                .grantedScopes("repo,read:user")
                .expiresAt(LocalDateTime.now().plusDays(30))
                .build();

        when(consentRepository.findActiveApprovedByInstanceId(eq(100L), any(LocalDateTime.class)))
                .thenReturn(List.of(approved));

        assertTrue(consentService.hasEffectiveScope(100L, "repo"));
        assertTrue(consentService.hasEffectiveScope(100L, "read:user"));
        assertFalse(consentService.hasEffectiveScope(100L, "admin:org"));
    }

    // ─── sweepExpiredConsents ──────────────────────────────────────────────────

    @Test
    @DisplayName("sweepExpiredConsents updates expired approved records to EXPIRED")
    void testSweepExpiredConsents() {
        IntegrationConsent expiredConsent = IntegrationConsent.builder()
                .id(1L)
                .consentKey("csnt_exp_1")
                .instanceId(100L)
                .status(ConsentStatus.APPROVED)
                .expiresAt(LocalDateTime.now().minusHours(2))
                .build();

        when(consentRepository.findByStatusAndExpiresAtBefore(eq(ConsentStatus.APPROVED), any(LocalDateTime.class)))
                .thenReturn(List.of(expiredConsent));

        int swept = consentService.sweepExpiredConsents();

        assertEquals(1, swept);
        assertEquals(ConsentStatus.EXPIRED, expiredConsent.getStatus());
        verify(consentRepository).save(expiredConsent);
        verify(historyRepository).save(argThat(h -> "CONSENT_EXPIRED_SWEEP".equals(h.getAction())));
    }
}
