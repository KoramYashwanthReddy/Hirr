package com.hyrrapp.modules.integration.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.integration.dto.WizardRequests.*;
import com.hyrrapp.modules.integration.dto.WizardRequirementsDto;
import com.hyrrapp.modules.integration.dto.WizardSessionDto;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.entity.IntegrationProvider;
import com.hyrrapp.modules.integration.entity.IntegrationWizardSession;
import com.hyrrapp.modules.integration.model.*;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.repository.IntegrationProviderRepository;
import com.hyrrapp.modules.integration.repository.IntegrationWizardSessionRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class IntegrationWizardServiceTest {

    @Autowired
    private IntegrationWizardService wizardService;

    @Autowired
    private IntegrationWizardSessionRepository sessionRepository;

    @Autowired
    private IntegrationProviderRepository providerRepository;

    @Autowired
    private IntegrationInstanceRepository instanceRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    private User adminUser;
    private User regularUser;
    private User attackerUser;
    private Company testCompany;

    private UserPrincipal adminPrincipal;
    private UserPrincipal userPrincipal;
    private UserPrincipal attackerPrincipal;

    private IntegrationProvider slackProvider;
    private IntegrationProvider disabledProvider;
    private IntegrationProvider mockProvider;

    @BeforeEach
    void setUp() {
        sessionRepository.deleteAll();
        instanceRepository.deleteAll();
        companyMemberRepository.deleteAll();
        companyRepository.deleteAll();

        // 1. Create or find users safely
        adminUser = userRepository.findByEmail("admin@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .email("admin@hyrrapp.com")
                        .password("Pass123!")
                        .firstName("Admin")
                        .lastName("Hyrr")
                        .role(Role.SUPER_ADMIN)
                        .active(true)
                        .build()));
        adminPrincipal = UserPrincipal.create(adminUser);

        String userEmail = "wiz-user-" + UUID.randomUUID().toString().substring(0, 8) + "@hyrrapp.com";
        regularUser = userRepository.save(User.builder()
                .email(userEmail)
                .password("Pass123!")
                .firstName("John")
                .lastName("Doe")
                .role(Role.COMPANY_ADMIN)
                .active(true)
                .build());
        userPrincipal = UserPrincipal.create(regularUser);

        String attackerEmail = "wiz-attacker-" + UUID.randomUUID().toString().substring(0, 8) + "@evil.com";
        attackerUser = userRepository.save(User.builder()
                .email(attackerEmail)
                .password("Pass123!")
                .firstName("Bad")
                .lastName("Actor")
                .role(Role.USER)
                .active(true)
                .build());
        attackerPrincipal = UserPrincipal.create(attackerUser);

        // 2. Create company and membership
        testCompany = companyRepository.save(Company.builder()
                .name("Acme Corp")
                .domain("acme.com")
                .status("ACTIVE")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(testCompany)
                .user(regularUser)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        slackProvider = providerRepository.findByProviderId("slack")
                .orElseGet(() -> providerRepository.save(IntegrationProvider.builder()
                        .providerId("slack")
                        .name("Slack Notifications")
                        .category(IntegrationCategory.COMMUNICATIONS)
                        .authType(IntegrationAuthType.API_KEY)
                        .supportedScopes("COMPANY,PERSONAL_USER,PLATFORM")
                        .supportedCapabilities("MESSAGING_SEND,NOTIFICATIONS")
                        .adapterImplemented(true)
                        .status("ACTIVE")
                        .build()));
        slackProvider.setName("Slack Notifications");
        slackProvider.setAuthType(IntegrationAuthType.API_KEY);
        slackProvider.setAdapterImplemented(true);
        slackProvider.setStatus("ACTIVE");
        slackProvider = providerRepository.save(slackProvider);

        disabledProvider = providerRepository.findByProviderId("legacy-irc")
                .orElseGet(() -> providerRepository.save(IntegrationProvider.builder()
                        .providerId("legacy-irc")
                        .name("Legacy IRC")
                        .category(IntegrationCategory.COMMUNICATIONS)
                        .authType(IntegrationAuthType.BASIC_AUTH)
                        .supportedScopes("COMPANY")
                        .adapterImplemented(false)
                        .status("DISABLED")
                        .build()));
        disabledProvider.setStatus("DISABLED");
        disabledProvider = providerRepository.save(disabledProvider);

        mockProvider = providerRepository.findByProviderId("unimplemented-ats")
                .orElseGet(() -> providerRepository.save(IntegrationProvider.builder()
                        .providerId("unimplemented-ats")
                        .name("Unimplemented ATS")
                        .category(IntegrationCategory.RECRUITMENT_ATS)
                        .authType(IntegrationAuthType.OAUTH2)
                        .supportedScopes("COMPANY")
                        .adapterImplemented(false)
                        .status("ACTIVE")
                        .build()));
        mockProvider.setAdapterImplemented(false);
        mockProvider.setStatus("ACTIVE");
        mockProvider = providerRepository.save(mockProvider);
    }

    @Test
    @DisplayName("Should create active wizard session bound to authenticated user")
    void testCreateSession() {
        WizardSessionDto session = wizardService.createSession(userPrincipal);

        assertThat(session).isNotNull();
        assertThat(session.getSessionId()).isNotBlank();
        assertThat(session.getUserId()).isEqualTo(regularUser.getId());
        assertThat(session.getCurrentStage()).isEqualTo(WizardStage.SELECT_PROVIDER);
        assertThat(session.getStatus()).isEqualTo(WizardSessionStatus.ACTIVE);
        assertThat(session.getExpiresAt()).isAfter(LocalDateTime.now());
    }

    @Test
    @DisplayName("Should forbid other users from accessing another user's session")
    void testUnauthorizedSessionAccess() {
        WizardSessionDto session = wizardService.createSession(userPrincipal);

        assertThatThrownBy(() -> wizardService.getSession(attackerPrincipal, session.getSessionId()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("You do not have permission to access this wizard session");
    }

    @Test
    @DisplayName("Should transition from SELECT_PROVIDER to SELECT_SCOPE upon selecting active provider")
    void testSelectProvider_Success() {
        WizardSessionDto session = wizardService.createSession(userPrincipal);

        WizardSessionDto updated = wizardService.selectProvider(userPrincipal, session.getSessionId(),
                SelectProviderRequest.builder().providerId("slack").build());

        assertThat(updated.getProviderId()).isEqualTo("slack");
        assertThat(updated.getProviderName()).isEqualTo("Slack Notifications");
        assertThat(updated.getCurrentStage()).isEqualTo(WizardStage.SELECT_SCOPE);
    }

    @Test
    @DisplayName("Should reject selecting a disabled provider")
    void testSelectProvider_DisabledRejection() {
        WizardSessionDto session = wizardService.createSession(userPrincipal);

        assertThatThrownBy(() -> wizardService.selectProvider(userPrincipal, session.getSessionId(),
                SelectProviderRequest.builder().providerId("legacy-irc").build()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("disabled");
    }

    @Test
    @DisplayName("Should validate ownership scope and reject non-admin selecting PLATFORM scope")
    void testSelectScope_PlatformScopeAccessDenied() {
        WizardSessionDto session = wizardService.createSession(userPrincipal);
        wizardService.selectProvider(userPrincipal, session.getSessionId(),
                SelectProviderRequest.builder().providerId("slack").build());

        assertThatThrownBy(() -> wizardService.selectScope(userPrincipal, session.getSessionId(),
                SelectScopeRequest.builder().scope(IntegrationScope.PLATFORM).build()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("platform administrators");
    }

    @Test
    @DisplayName("Should validate company membership for COMPANY scope")
    void testSelectScope_CompanyScopeValidation() {
        WizardSessionDto session = wizardService.createSession(userPrincipal);
        wizardService.selectProvider(userPrincipal, session.getSessionId(),
                SelectProviderRequest.builder().providerId("slack").build());

        WizardSessionDto updated = wizardService.selectScope(userPrincipal, session.getSessionId(),
                SelectScopeRequest.builder().scope(IntegrationScope.COMPANY).companyId(testCompany.getId()).build());

        assertThat(updated.getScope()).isEqualTo(IntegrationScope.COMPANY);
        assertThat(updated.getCompanyId()).isEqualTo(testCompany.getId());
        assertThat(updated.getCurrentStage()).isEqualTo(WizardStage.REVIEW_REQUIREMENTS);
    }

    @Test
    @DisplayName("Should retrieve provider setup requirements")
    void testGetRequirements() {
        WizardSessionDto session = wizardService.createSession(userPrincipal);
        wizardService.selectProvider(userPrincipal, session.getSessionId(),
                SelectProviderRequest.builder().providerId("slack").build());
        wizardService.selectScope(userPrincipal, session.getSessionId(),
                SelectScopeRequest.builder().scope(IntegrationScope.COMPANY).companyId(testCompany.getId()).build());

        WizardRequirementsDto reqs = wizardService.getRequirements(userPrincipal, session.getSessionId());

        assertThat(reqs).isNotNull();
        assertThat(reqs.getProviderId()).isEqualTo("slack");
        assertThat(reqs.isAdapterImplemented()).isTrue();
        assertThat(reqs.getConfigFields()).isNotEmpty();
    }

    @Test
    @DisplayName("Should sanitize and save configuration draft")
    void testSubmitConfiguration_Sanitization() {
        WizardSessionDto session = wizardService.createSession(userPrincipal);
        wizardService.selectProvider(userPrincipal, session.getSessionId(),
                SelectProviderRequest.builder().providerId("slack").build());
        wizardService.selectScope(userPrincipal, session.getSessionId(),
                SelectScopeRequest.builder().scope(IntegrationScope.COMPANY).companyId(testCompany.getId()).build());

        Map<String, Object> config = new HashMap<>();
        config.put("defaultChannel", "#general");

        WizardSessionDto updated = wizardService.submitConfiguration(userPrincipal, session.getSessionId(),
                SubmitConfigurationRequest.builder()
                        .instanceName("Company Slack")
                        .configuration(config)
                        .build());

        assertThat(updated.getCurrentStage()).isEqualTo(WizardStage.AUTHORIZE_PROVIDER);
        assertThat(updated.getConfigDraft()).containsEntry("defaultChannel", "#general");
    }

    @Test
    @DisplayName("Should reject unsafe script injection in configuration")
    void testSubmitConfiguration_ScriptInjectionRejected() {
        WizardSessionDto session = wizardService.createSession(userPrincipal);
        wizardService.selectProvider(userPrincipal, session.getSessionId(),
                SelectProviderRequest.builder().providerId("slack").build());
        wizardService.selectScope(userPrincipal, session.getSessionId(),
                SelectScopeRequest.builder().scope(IntegrationScope.COMPANY).companyId(testCompany.getId()).build());

        Map<String, Object> config = new HashMap<>();
        config.put("defaultChannel", "<script>alert('xss')</script>");

        assertThatThrownBy(() -> wizardService.submitConfiguration(userPrincipal, session.getSessionId(),
                SubmitConfigurationRequest.builder()
                        .instanceName("Malicious Instance")
                        .configuration(config)
                        .build()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Unsafe script");
    }

    @Test
    @DisplayName("Should authorize and validate connection honestly for implemented adapter")
    void testAuthorizeAndValidate_ImplementedAdapter() {
        WizardSessionDto session = wizardService.createSession(userPrincipal);
        wizardService.selectProvider(userPrincipal, session.getSessionId(),
                SelectProviderRequest.builder().providerId("slack").build());
        wizardService.selectScope(userPrincipal, session.getSessionId(),
                SelectScopeRequest.builder().scope(IntegrationScope.COMPANY).companyId(testCompany.getId()).build());

        Map<String, Object> config = new HashMap<>();
        config.put("defaultChannel", "#engineering");
        wizardService.submitConfiguration(userPrincipal, session.getSessionId(),
                SubmitConfigurationRequest.builder().instanceName("Eng Slack").configuration(config).build());

        // Authorize with API key
        Map<String, String> creds = Map.of("apiKey", "xoxb-valid-test-token-1234");
        WizardSessionDto authSession = wizardService.initiateAuthorization(userPrincipal, session.getSessionId(),
                AuthorizeRequest.builder().credentials(creds).build());

        assertThat(authSession.getAuthorizationStatus()).isEqualTo(WizardAuthorizationStatus.AUTHORIZED);
        assertThat(authSession.getCurrentStage()).isEqualTo(WizardStage.VALIDATE_CONNECTION);

        // Validate
        WizardSessionDto valSession = wizardService.validateConnection(userPrincipal, session.getSessionId());
        assertThat(valSession.getValidationStatus()).isEqualTo(WizardValidationStatus.VALIDATED);
        assertThat(valSession.getCurrentStage()).isEqualTo(WizardStage.REVIEW_CONFIRM);
    }

    @Test
    @DisplayName("Should honestly report UNSUPPORTED for unimplemented adapter and refuse false validation")
    void testAuthorizeAndValidate_UnimplementedAdapterHonestRefusal() {
        WizardSessionDto session = wizardService.createSession(userPrincipal);
        wizardService.selectProvider(userPrincipal, session.getSessionId(),
                SelectProviderRequest.builder().providerId("unimplemented-ats").build());
        wizardService.selectScope(userPrincipal, session.getSessionId(),
                SelectScopeRequest.builder().scope(IntegrationScope.COMPANY).companyId(testCompany.getId()).build());

        Map<String, Object> config = new HashMap<>();
        wizardService.submitConfiguration(userPrincipal, session.getSessionId(),
                SubmitConfigurationRequest.builder().instanceName("My ATS").configuration(config).build());

        // Authorization reports unsupported
        WizardSessionDto authSession = wizardService.initiateAuthorization(userPrincipal, session.getSessionId(),
                AuthorizeRequest.builder().build());

        assertThat(authSession.getAuthorizationStatus()).isEqualTo(WizardAuthorizationStatus.UNSUPPORTED);

        // Validation also halts with unsupported status
        WizardSessionDto valSession = wizardService.validateConnection(userPrincipal, session.getSessionId());
        assertThat(valSession.getValidationStatus()).isEqualTo(WizardValidationStatus.UNSUPPORTED);
        assertThat(valSession.getValidationMessage()).contains("adapter is not implemented");

        // Attempting to complete setup should fail!
        assertThatThrownBy(() -> wizardService.completeSetup(userPrincipal, session.getSessionId(),
                CompleteSetupRequest.builder().confirmed(true).build()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cannot complete setup");
    }

    @Test
    @DisplayName("Should complete setup, persist real IntegrationInstance, and be idempotent against duplicate complete calls")
    void testCompleteSetup_Idempotency() {
        WizardSessionDto session = wizardService.createSession(userPrincipal);
        wizardService.selectProvider(userPrincipal, session.getSessionId(),
                SelectProviderRequest.builder().providerId("slack").build());
        wizardService.selectScope(userPrincipal, session.getSessionId(),
                SelectScopeRequest.builder().scope(IntegrationScope.COMPANY).companyId(testCompany.getId()).build());

        Map<String, Object> config = new HashMap<>();
        config.put("defaultChannel", "#hiring");
        wizardService.submitConfiguration(userPrincipal, session.getSessionId(),
                SubmitConfigurationRequest.builder().instanceName("Hiring Slack").configuration(config).build());

        wizardService.initiateAuthorization(userPrincipal, session.getSessionId(),
                AuthorizeRequest.builder().credentials(Map.of("apiKey", "xoxb-12345")).build());

        wizardService.validateConnection(userPrincipal, session.getSessionId());

        // Complete setup
        WizardSessionDto completed = wizardService.completeSetup(userPrincipal, session.getSessionId(),
                CompleteSetupRequest.builder().instanceName("Hiring Slack").confirmed(true).build());

        assertThat(completed.getStatus()).isEqualTo(WizardSessionStatus.COMPLETED);
        assertThat(completed.getCompletedInstanceId()).isNotNull();

        // Verify instance in database
        IntegrationInstance instance = instanceRepository.findById(completed.getCompletedInstanceId()).orElse(null);
        assertThat(instance).isNotNull();
        assertThat(instance.getProviderId()).isEqualTo("slack");
        assertThat(instance.getScope()).isEqualTo(IntegrationScope.COMPANY);
        assertThat(instance.getCompanyId()).isEqualTo(testCompany.getId());
        assertThat(instance.getStatus()).isEqualTo(IntegrationLifecycleState.CONNECTED);

        // Idempotency: Repeating complete call returns existing completed session without duplicate creation
        WizardSessionDto repeated = wizardService.completeSetup(userPrincipal, session.getSessionId(),
                CompleteSetupRequest.builder().confirmed(true).build());

        assertThat(repeated.getCompletedInstanceId()).isEqualTo(completed.getCompletedInstanceId());
        assertThat(instanceRepository.count()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Should cancel session cleanly")
    void testCancelSession() {
        WizardSessionDto session = wizardService.createSession(userPrincipal);
        wizardService.cancelSession(userPrincipal, session.getSessionId());

        WizardSessionDto cancelled = wizardService.getSession(userPrincipal, session.getSessionId());
        assertThat(cancelled.getStatus()).isEqualTo(WizardSessionStatus.CANCELLED);
    }
}
