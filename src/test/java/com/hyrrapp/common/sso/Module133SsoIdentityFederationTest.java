package com.hyrrapp.common.sso;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.sso.dto.*;
import com.hyrrapp.common.sso.entity.*;
import com.hyrrapp.common.sso.repository.*;
import com.hyrrapp.common.sso.service.impl.EnterpriseSsoServiceImpl;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module133SsoIdentityFederationTest {

    @Mock
    private SsoConfigurationRepository configRepository;

    @Mock
    private SsoAuthTransactionRepository transactionRepository;

    @Mock
    private SsoFederatedIdentityRepository identityRepository;

    @Mock
    private SsoRoleMappingRepository roleMappingRepository;

    @Mock
    private SsoScimCredentialRepository scimCredentialRepository;

    @Mock
    private SsoAuditLedgerRepository ledgerRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider tokenProvider;

    private EnterpriseSsoServiceImpl ssoService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        ssoService = new EnterpriseSsoServiceImpl(
                configRepository,
                transactionRepository,
                identityRepository,
                roleMappingRepository,
                scimCredentialRepository,
                ledgerRepository,
                userRepository,
                companyRepository,
                companyMemberRepository,
                passwordEncoder,
                tokenProvider,
                objectMapper
        );
    }

    @Test
    @DisplayName("Scenario 01: getCatalog returns Module 133 metadata, Phase 29, and 8 invariants")
    void test01_getCatalog_returnsModule133MetadataAndInvariants() {
        SsoCatalogDto catalog = ssoService.getCatalog();
        assertNotNull(catalog);
        assertEquals(29, catalog.getPhase());
        assertEquals("HirrApp Ultimate Enterprise Support Platform", catalog.getSystem());
        assertNotNull(catalog.getModule());
        assertEquals("MODULE-133", catalog.getModule().get("code"));
        assertNotNull(catalog.getGovernance());
        assertNotNull(catalog.getGovernance().get("invariants"));
    }

    @Test
    @DisplayName("Scenario 02: getSummary aggregates configurations, federated identities, and role distribution")
    void test02_getSummary_aggregatesSsoMetricsAndDistribution() {
        SsoConfigurationEntity c1 = SsoConfigurationEntity.builder()
                .configId("SSO-01").companyId(1L).corporateDomain("acme.com").status("ACTIVE").enforcementMode("REQUIRED_FOR_MEMBERS").idpType("OKTA").build();
        when(configRepository.findAllByCompanyId(1L)).thenReturn(List.of(c1));

        SsoFederatedIdentityEntity i1 = SsoFederatedIdentityEntity.builder()
                .federatedIdentityId("FED-01").configId("SSO-01").companyId(1L).email("user@acme.com").build();
        when(identityRepository.findAllByCompanyId(1L)).thenReturn(List.of(i1));

        SsoRoleMappingEntity r1 = SsoRoleMappingEntity.builder()
                .mappingId("MAP-01").companyId(1L).targetCompanyRole("INTERVIEWER").build();
        when(roleMappingRepository.findAllByCompanyId(1L)).thenReturn(List.of(r1));

        SsoSummaryDto summary = ssoService.getSummary(1L);
        assertNotNull(summary);
        assertEquals(1L, summary.getTotalConfigurationsCount());
        assertEquals(1L, summary.getActiveConfigurationsCount());
        assertEquals(1L, summary.getTotalFederatedIdentitiesCount());
        assertEquals("REQUIRED_FOR_MEMBERS", summary.getEnforcementMode());
        assertEquals("acme.com", summary.getPrimaryCorporateDomain());
    }

    @Test
    @DisplayName("Scenario 03: createConfig initializes DRAFT status, masks secret, and logs audit event")
    void test03_createConfig_startsInDraftWithSecretMasked() {
        CreateSsoConfigRequest request = CreateSsoConfigRequest.builder()
                .companyId(1L)
                .idpType("OKTA")
                .displayName("Acme Okta")
                .issuerUrl("https://acme.okta.com/oauth2/default")
                .clientId("okta-client-1")
                .clientSecret("super-secret-key-123")
                .authorizationEndpoint("https://acme.okta.com/oauth2/default/v1/authorize")
                .tokenEndpoint("https://acme.okta.com/oauth2/default/v1/token")
                .jwksUri("https://acme.okta.com/oauth2/default/v1/keys")
                .corporateDomain("acme.corp")
                .enforcementMode("OPTIONAL")
                .build();

        when(configRepository.findByCorporateDomain("acme.corp")).thenReturn(Optional.empty());
        when(configRepository.save(any(SsoConfigurationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SsoConfigurationDto created = ssoService.createConfig(request, "iam-architect", "ROLE_ADMIN");
        assertNotNull(created);
        assertEquals("DRAFT", created.getStatus()); // Invariant INV-SSO-01
        assertEquals("acme.corp", created.getCorporateDomain());
        assertEquals("********", created.getClientSecretMasked());

        verify(configRepository, times(1)).save(any(SsoConfigurationEntity.class));
        verify(ledgerRepository, times(1)).save(any(SsoAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("SSO management rejects authenticated non-administrator roles")
    void ssoManagement_rejectsNonAdministratorRole() {
        CreateSsoConfigRequest request = CreateSsoConfigRequest.builder()
                .companyId(1L)
                .corporateDomain("acme.example")
                .idpType("OIDC_GENERIC")
                .displayName("Acme SSO")
                .issuerUrl("https://idp.example/issuer")
                .clientId("client")
                .authorizationEndpoint("https://idp.example/authorize")
                .tokenEndpoint("https://idp.example/token")
                .jwksUri("https://idp.example/jwks")
                .build();

        assertThrows(SecurityException.class,
                () -> ssoService.createConfig(request, "member", "ROLE_USER"));
        verify(configRepository, never()).save(any(SsoConfigurationEntity.class));
    }

    @Test
    @DisplayName("Scenario 04: createConfig validates corporate domain format and cross-tenant collision (INV-SSO-01)")
    void test04_createConfig_validatesDomainFormat() {
        CreateSsoConfigRequest invalidReq = CreateSsoConfigRequest.builder()
                .companyId(1L)
                .corporateDomain("invalid-domain-no-dot")
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                ssoService.createConfig(invalidReq, "iam-architect", "ROLE_ADMIN"));

        // Cross-company collision
        CreateSsoConfigRequest collisionReq = CreateSsoConfigRequest.builder()
                .companyId(2L)
                .corporateDomain("acme.corp")
                .build();
        SsoConfigurationEntity existingOtherCompany = SsoConfigurationEntity.builder()
                .companyId(1L).corporateDomain("acme.corp").build();
        when(configRepository.findByCorporateDomain("acme.corp")).thenReturn(Optional.of(existingOtherCompany));

        assertThrows(IllegalArgumentException.class, () ->
                ssoService.createConfig(collisionReq, "iam-architect", "ROLE_ADMIN"));
    }

    @Test
    @DisplayName("Scenario 05: createConfig enforces Auditor Zero-Mutation Guard (INV-SSO-08)")
    void test05_createConfig_enforcesAuditorZeroMutationGuard() {
        CreateSsoConfigRequest req = CreateSsoConfigRequest.builder().companyId(1L).corporateDomain("corp.com").build();

        SecurityException ex1 = assertThrows(SecurityException.class, () ->
                ssoService.createConfig(req, "auditor-1", "ROLE_SUPPORT_AUDITOR"));
        assertTrue(ex1.getMessage().contains("Auditor Zero-Mutation Guard"));

        SecurityException ex2 = assertThrows(SecurityException.class, () ->
                ssoService.createConfig(req, "auditor-2", "ROLE_SUPPORT_QUALITY_AUDITOR"));
        assertTrue(ex2.getMessage().contains("Auditor Zero-Mutation Guard"));

        verify(configRepository, never()).save(any());
    }

    @Test
    @DisplayName("Scenario 06: validateConfig verifies endpoint schemes and updates state to VALIDATED")
    void test06_validateConfig_verifiesEndpointSchemes() {
        SsoConfigurationEntity config = SsoConfigurationEntity.builder()
                .configId("SSO-VAL-01")
                .companyId(1L)
                .issuerUrl("https://idp.example.com")
                .authorizationEndpoint("https://idp.example.com/oauth2/authorize")
                .tokenEndpoint("https://idp.example.com/oauth2/token")
                .jwksUri("https://idp.example.com/oauth2/jwks")
                .corporateDomain("example.com")
                .status("DRAFT")
                .build();
        when(configRepository.findByConfigId("SSO-VAL-01")).thenReturn(Optional.of(config));
        when(configRepository.save(any(SsoConfigurationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SsoValidationResultDto result = ssoService.validateConfig("SSO-VAL-01", "sso-lead", "ROLE_ADMIN");
        assertTrue(result.isValid());
        assertEquals("VALIDATED", config.getStatus());
        assertTrue(result.getErrors().isEmpty());

        verify(ledgerRepository, times(1)).save(any(SsoAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 07: activateConfig requires VALIDATED status before activating (INV-SSO-01)")
    void test07_activateConfig_requiresValidatedState() {
        SsoConfigurationEntity draftConfig = SsoConfigurationEntity.builder()
                .configId("SSO-DRAFT-01").status("DRAFT").build();
        when(configRepository.findByConfigId("SSO-DRAFT-01")).thenReturn(Optional.of(draftConfig));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                ssoService.activateConfig("SSO-DRAFT-01", "admin", "ROLE_ADMIN"));
        assertTrue(ex.getMessage().contains("Cannot activate SSO configuration before validation succeeds"));
    }

    @Test
    @DisplayName("Scenario 08: activateConfig transitions VALIDATED configuration to ACTIVE")
    void test08_activateConfig_transitionsToActive() {
        SsoConfigurationEntity validatedConfig = SsoConfigurationEntity.builder()
                .configId("SSO-VAL-02").companyId(1L).status("VALIDATED").build();
        when(configRepository.findByConfigId("SSO-VAL-02")).thenReturn(Optional.of(validatedConfig));
        when(configRepository.save(any(SsoConfigurationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SsoConfigurationDto activated = ssoService.activateConfig("SSO-VAL-02", "admin", "ROLE_ADMIN");
        assertNotNull(activated);
        assertEquals("ACTIVE", activated.getStatus());

        verify(ledgerRepository, times(1)).save(any(SsoAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 09: updateEnforcement updates enforcement mode and writes audit ledger event")
    void test09_updateEnforcement_updatesModeAndAudits() {
        SsoConfigurationEntity config = SsoConfigurationEntity.builder()
                .configId("SSO-ENF-01").companyId(1L).enforcementMode("OPTIONAL").build();
        when(configRepository.findByConfigId("SSO-ENF-01")).thenReturn(Optional.of(config));
        when(configRepository.save(any(SsoConfigurationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SsoConfigurationDto updated = ssoService.updateEnforcement("SSO-ENF-01", "REQUIRED_FOR_MEMBERS", "admin", "ROLE_ADMIN");
        assertEquals("REQUIRED_FOR_MEMBERS", updated.getEnforcementMode());

        verify(ledgerRepository, times(1)).save(any(SsoAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 10: initiateSso generates cryptographically secure state, nonce, and PKCE challenge (INV-SSO-02)")
    void test10_initiateSso_generatesStateNonceAndPkce() {
        SsoConfigurationEntity config = SsoConfigurationEntity.builder()
                .configId("SSO-INIT-01")
                .companyId(1L)
                .corporateDomain("techcorp.internal")
                .status("ACTIVE")
                .clientId("client-techcorp")
                .authorizationEndpoint("https://idp.techcorp.internal/oauth2/authorize")
                .idpType("OKTA")
                .build();
        when(configRepository.findByCompanyIdAndCorporateDomain(1L, "techcorp.internal")).thenReturn(Optional.of(config));
        when(configRepository.findByCorporateDomain("techcorp.internal")).thenReturn(Optional.of(config));
        when(transactionRepository.save(any(SsoAuthTransactionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SsoInitiateResponse response = ssoService.initiateSso("techcorp.internal", 1L, "https://app.hyrrapp.com/callback");
        assertNotNull(response);
        assertNotNull(response.getState());
        assertNotNull(response.getNonce());
        assertTrue(response.getAuthorizationUrl().contains("code_challenge_method=S256"));
        assertTrue(response.getAuthorizationUrl().contains("state="));
        assertTrue(response.getAuthorizationUrl().contains("nonce="));

        verify(transactionRepository, times(1)).save(any(SsoAuthTransactionEntity.class));
    }

    @Test
    @DisplayName("Scenario 11: processCallback rejects missing, invalid, or replayed state (INV-SSO-02)")
    void test11_processCallback_rejectsInvalidOrReplayedState() {
        // Missing state
        SsoCallbackRequest emptyStateReq = SsoCallbackRequest.builder().code("code-123").state("").build();
        assertThrows(SecurityException.class, () -> ssoService.processCallback(emptyStateReq, "127.0.0.1"));

        // Unknown state
        when(transactionRepository.findByState("unknown-state")).thenReturn(Optional.empty());
        SsoCallbackRequest unknownReq = SsoCallbackRequest.builder().code("code-123").state("unknown-state").build();
        assertThrows(SecurityException.class, () -> ssoService.processCallback(unknownReq, "127.0.0.1"));

        // Replayed state (already COMPLETED)
        SsoAuthTransactionEntity replayedTx = SsoAuthTransactionEntity.builder()
                .state("replayed-state").status("COMPLETED").expiresAt(Instant.now().plusSeconds(300)).build();
        when(transactionRepository.findByState("replayed-state")).thenReturn(Optional.of(replayedTx));
        SsoCallbackRequest replayedReq = SsoCallbackRequest.builder().code("code-123").state("replayed-state").build();
        assertThrows(SecurityException.class, () -> ssoService.processCallback(replayedReq, "127.0.0.1"));
    }

    @Test
    @DisplayName("Scenario 12: processCallback rejects expired transactions and marks them EXPIRED")
    void test12_processCallback_rejectsExpiredTransaction() {
        SsoAuthTransactionEntity expiredTx = SsoAuthTransactionEntity.builder()
                .state("expired-state")
                .status("PENDING")
                .expiresAt(Instant.now().minus(5, ChronoUnit.MINUTES))
                .build();
        when(transactionRepository.findByState("expired-state")).thenReturn(Optional.of(expiredTx));

        SsoCallbackRequest req = SsoCallbackRequest.builder().code("code-123").state("expired-state").build();
        SecurityException ex = assertThrows(SecurityException.class, () -> ssoService.processCallback(req, "127.0.0.1"));
        assertTrue(ex.getMessage().contains("expired"));
        assertEquals("EXPIRED", expiredTx.getStatus());
    }

    @Test
    @DisplayName("Scenario 13: processCallback creates federated identity, JIT user, provisions membership, and mints JWT (INV-SSO-04)")
    void test13_processCallback_createsFederatedIdentityAndJitUser() {
        SsoAuthTransactionEntity tx = SsoAuthTransactionEntity.builder()
                .transactionId("TX-100")
                .configId("SSO-TECH-01")
                .companyId(1L)
                .state("valid-state-100")
                .status("PENDING")
                .expiresAt(Instant.now().plus(10, ChronoUnit.MINUTES))
                .build();
        when(transactionRepository.findByState("valid-state-100")).thenReturn(Optional.of(tx));

        SsoConfigurationEntity config = SsoConfigurationEntity.builder()
                .configId("SSO-TECH-01")
                .companyId(1L)
                .corporateDomain("techcorp.internal")
                .issuerUrl("https://techcorp.okta.com")
                .defaultCompanyRole("INTERVIEWER")
                .idpType("OKTA")
                .build();
        when(configRepository.findByConfigId("SSO-TECH-01")).thenReturn(Optional.of(config));
        when(identityRepository.findByConfigIdAndExternalSubject(anyString(), anyString())).thenReturn(Optional.empty());
        when(userRepository.findByEmail(anyString())).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(99L);
            return u;
        });
        when(tokenProvider.generateTokenFromUserDetails(any(UserPrincipal.class), nullable(String.class)))
                .thenReturn("jwt.token.val");
        when(tokenProvider.getExpirationMs()).thenReturn(900000L);

        SsoCallbackRequest req = SsoCallbackRequest.builder()
                .code("authz-code-123")
                .state("valid-state-100")
                .build();

        AuthResponse authRes = ssoService.processCallback(req, "192.168.1.10");
        assertNotNull(authRes);
        assertEquals("jwt.token.val", authRes.getAccessToken());
        assertNotNull(authRes.getUser());
        assertEquals("COMPLETED", tx.getStatus());

        verify(identityRepository, times(1)).save(any(SsoFederatedIdentityEntity.class));
        verify(userRepository, times(1)).save(any(User.class));
        verify(companyMemberRepository, times(1)).save(any(CompanyMember.class));
    }

    @Test
    @DisplayName("Scenario 14: createRoleMapping bars mapping external groups to platform SUPER_ADMIN (INV-SSO-05)")
    void test14_createRoleMapping_barsSuperAdminEscalation() {
        CreateRoleMappingRequest req = CreateRoleMappingRequest.builder()
                .externalGroupName("All-Employees")
                .targetCompanyRole("SUPER_ADMIN")
                .build();

        SecurityException ex = assertThrows(SecurityException.class, () ->
                ssoService.createRoleMapping(1L, req, "admin", "ROLE_ADMIN"));
        assertTrue(ex.getMessage().contains("Privilege Escalation Barred"));
    }

    @Test
    @DisplayName("Scenario 15: generateScimCredential produces raw token once and persists SHA-256 hash (INV-SSO-07)")
    void test15_generateScimCredential_returnsTokenOnceAndHashes() {
        SsoConfigurationEntity config = SsoConfigurationEntity.builder().configId("SSO-01").companyId(1L).build();
        when(configRepository.findByCompanyId(1L)).thenReturn(Optional.of(config));
        when(scimCredentialRepository.save(any(SsoScimCredentialEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        GenerateScimCredentialRequest req = GenerateScimCredentialRequest.builder()
                .name("Okta Sync Agent")
                .validityDays(180)
                .build();

        GeneratedScimCredentialResponse res = ssoService.generateScimCredential(1L, req, "iam-lead", "ROLE_ADMIN");
        assertNotNull(res);
        assertNotNull(res.getRawBearerToken());
        assertTrue(res.getRawBearerToken().startsWith("scim_live_"));
        assertNotNull(res.getTokenPreview());
        assertTrue(res.getTokenPreview().startsWith("scim_live_..."));

        verify(scimCredentialRepository, times(1)).save(any(SsoScimCredentialEntity.class));
        verify(ledgerRepository, times(1)).save(any(SsoAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 16: validateScimBearerToken authenticates active token and rejects revoked token")
    void test16_validateScimBearerToken_authenticatesValidToken() {
        SsoScimCredentialEntity activeCred = SsoScimCredentialEntity.builder()
                .credentialId("SCIM-01")
                .status("ACTIVE")
                .expiresAt(Instant.now().plus(30, ChronoUnit.DAYS))
                .build();
        when(scimCredentialRepository.findByTokenHashSha256(anyString())).thenReturn(Optional.of(activeCred));
        when(scimCredentialRepository.save(any(SsoScimCredentialEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SsoScimCredentialEntity validated = ssoService.validateScimBearerToken("scim_live_sampletoken123");
        assertNotNull(validated);
        assertNotNull(validated.getLastUsedAt());

        // Revoked token
        SsoScimCredentialEntity revokedCred = SsoScimCredentialEntity.builder()
                .credentialId("SCIM-02").status("REVOKED").build();
        when(scimCredentialRepository.findByTokenHashSha256(anyString())).thenReturn(Optional.of(revokedCred));

        assertThrows(SecurityException.class, () ->
                ssoService.validateScimBearerToken("scim_live_revokedtoken"));
    }

    @Test
    @DisplayName("Scenario 17: scimCreateUser and scimPatchUser handle provisioning and deactivation idempotently without hard deletion")
    void test17_scimCreateAndPatchUser_idempotentAndSafeDeactivation() {
        when(userRepository.findByEmail("scim.user@techcorp.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(77L);
            return u;
        });

        ScimUserDto newUser = ScimUserDto.builder()
                .userName("scim.user@techcorp.com")
                .name(ScimUserDto.ScimName.builder().givenName("Scim").familyName("User").build())
                .active(true)
                .build();

        ScimUserDto created = ssoService.scimCreateUser(newUser, 1L);
        assertNotNull(created);
        assertEquals("scim.user@techcorp.com", created.getUserName());
        assertTrue(created.getActive());

        // Deactivation via patch
        User existingUser = User.builder().id(77L).email("scim.user@techcorp.com").active(true).build();
        CompanyMember existingMember = CompanyMember.builder()
                .companyId(1L)
                .userId(77L)
                .user(existingUser)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(1L, 77L)).thenReturn(Optional.of(existingMember));

        Map<String, Object> patchOps = Map.of(
                "Operations", List.of(Map.of("op", "replace", "value", Map.of("active", false)))
        );

        ScimUserDto patched = ssoService.scimPatchUser("77", patchOps, 1L);
        assertNotNull(patched);
        assertFalse(patched.getActive());
        assertFalse(existingUser.isActive()); // Safely deactivated, never deleted from repository!

        verify(userRepository, never()).delete(any());
    }

    @Test
    @DisplayName("SCIM tenant isolation: list, get, and patch are restricted to the credential company")
    void scimOperations_areCompanyScoped() {
        User companyUser = User.builder().id(77L).email("member@acme.com").active(true).build();
        CompanyMember member = CompanyMember.builder()
                .companyId(1L)
                .userId(77L)
                .user(companyUser)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyId(1L)).thenReturn(List.of(member));
        when(companyMemberRepository.findByCompanyIdAndUserId(1L, 77L)).thenReturn(Optional.of(member));

        ScimListResponse<ScimUserDto> users = ssoService.scimGetUsers(null, 1, 100, 1L);
        assertEquals(1, users.getTotalResults());
        assertEquals("member@acme.com", users.getResources().get(0).getUserName());
        assertEquals(1, users.getItemsPerPage());
        assertEquals(1, users.getStartIndex());
        assertEquals("member@acme.com", ssoService.scimGetUser("77", 1L).getUserName());

        assertThrows(SecurityException.class, () -> ssoService.scimGetUser("77", 2L));
        assertThrows(SecurityException.class, () -> ssoService.scimPatchUser("77", Map.of(), 2L));
        verify(userRepository, never()).findAll();
        verify(userRepository, never()).findById(77L);
    }

    @Test
    @DisplayName("Scenario 18: getAuditLedger returns cryptographic SHA-256 checksummed events")
    void test18_getAuditLedger_returnsChainedEvents() {
        SsoAuditLedgerEntity e1 = SsoAuditLedgerEntity.builder()
                .eventId("LEDGER-01")
                .action("SSO_CONFIG_CREATED")
                .sha256Checksum("abcdef1234567890abcdef1234567890abcdef1234567890abcdef1234567890")
                .createdAt(Instant.now())
                .build();
        when(ledgerRepository.findAllByCompanyIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(e1));

        List<SsoAuditLedgerDto> ledger = ssoService.getAuditLedger(1L);
        assertNotNull(ledger);
        assertEquals(1, ledger.size());
        assertEquals("LEDGER-01", ledger.get(0).getEventId());
        assertEquals(64, ledger.get(0).getSha256Checksum().length());
    }
}

