package com.hyrrapp.modules.integration.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.dto.*;
import com.hyrrapp.modules.integration.entity.IntegrationActivityLog;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.entity.IntegrationProvider;
import com.hyrrapp.modules.integration.model.*;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.repository.IntegrationProviderRepository;
import com.hyrrapp.modules.integration.service.impl.IntegrationInstanceServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationInstanceServiceTest {

    @Mock
    private IntegrationInstanceRepository instanceRepository;

    @Mock
    private IntegrationProviderRepository providerRepository;

    @Mock
    private IntegrationActivityLogRepository activityLogRepository;

    @Mock
    private IntegrationAuthorizationService authorizationService;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private IntegrationOwnershipService ownershipService;

    private IntegrationLifecycleEngine lifecycleEngine;

    private IntegrationInstanceService instanceService;

    private UserPrincipal platformAdminPrincipal;
    private UserPrincipal companyOwnerPrincipal;
    private UserPrincipal regularUserPrincipal;

    private IntegrationProvider slackProvider;
    private IntegrationProvider googleCalendarProvider;

    @BeforeEach
    void setUp() {
        lifecycleEngine = new IntegrationLifecycleEngine();
        instanceService = new IntegrationInstanceServiceImpl(
                instanceRepository,
                providerRepository,
                activityLogRepository,
                authorizationService,
                lifecycleEngine,
                companyRepository,
                userRepository,
                ownershipService
        );

        User superAdminUser = User.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build();
        platformAdminPrincipal = UserPrincipal.create(superAdminUser);

        User companyOwnerUser = User.builder()
                .id(2L)
                .email("owner@acme.com")
                .role(Role.USER)
                .active(true)
                .build();
        companyOwnerPrincipal = UserPrincipal.create(companyOwnerUser);

        User regularUser = User.builder()
                .id(3L)
                .email("user@gmail.com")
                .role(Role.USER)
                .active(true)
                .build();
        regularUserPrincipal = UserPrincipal.create(regularUser);

        slackProvider = IntegrationProvider.builder()
                .id(10L)
                .providerId("slack")
                .name("Slack Notifications")
                .category(IntegrationCategory.COMMUNICATIONS)
                .authType(IntegrationAuthType.OAUTH2)
                .supportedScopes("PLATFORM,COMPANY")
                .status("ACTIVE")
                .build();

        googleCalendarProvider = IntegrationProvider.builder()
                .id(20L)
                .providerId("google-calendar")
                .name("Google Calendar")
                .category(IntegrationCategory.CALENDAR_CONFERENCING)
                .authType(IntegrationAuthType.OAUTH2)
                .supportedScopes("COMPANY,PERSONAL_USER")
                .status("ACTIVE")
                .build();
    }

    @Test
    @DisplayName("Company Owner creates company integration successfully")
    void testCreateCompanyInstanceSuccess() {
        CreateIntegrationInstanceRequest request = CreateIntegrationInstanceRequest.builder()
                .providerId("slack")
                .name("Acme Hiring Slack")
                .scope(IntegrationScope.COMPANY)
                .configMetadata("{\"channel\":\"#hiring-alerts\"}")
                .build();

        when(authorizationService.resolvePrimaryCompanyId(companyOwnerPrincipal)).thenReturn(101L);
        when(authorizationService.hasCapability(companyOwnerPrincipal, IntegrationCapability.ADD_INTEGRATION, IntegrationScope.COMPANY, 101L)).thenReturn(true);
        when(providerRepository.findByProviderId("slack")).thenReturn(Optional.of(slackProvider));
        when(instanceRepository.existsByScopeAndCompanyIdAndProviderId(IntegrationScope.COMPANY, 101L, "slack")).thenReturn(false);

        IntegrationInstance savedInstance = IntegrationInstance.builder()
                .id(501L)
                .instanceKey("inst-test12345")
                .providerId("slack")
                .name("Acme Hiring Slack")
                .scope(IntegrationScope.COMPANY)
                .companyId(101L)
                .status(IntegrationLifecycleState.NOT_CONFIGURED)
                .enabled(true)
                .configMetadata("{\"channel\":\"#hiring-alerts\"}")
                .createdBy("owner@acme.com")
                .build();

        when(instanceRepository.save(any(IntegrationInstance.class))).thenReturn(savedInstance);
        when(companyRepository.findById(101L)).thenReturn(Optional.of(Company.builder().id(101L).name("Acme Corp").build()));

        IntegrationInstanceDto result = instanceService.createInstance(companyOwnerPrincipal, request);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(501L);
        assertThat(result.getProviderId()).isEqualTo("slack");
        assertThat(result.getStatus()).isEqualTo(IntegrationLifecycleState.NOT_CONFIGURED);
        assertThat(result.getCompanyName()).isEqualTo("Acme Corp");

        verify(activityLogRepository).save(any(IntegrationActivityLog.class));
    }

    @Test
    @DisplayName("Non-admin user cannot create PLATFORM scope integrations")
    void testNonAdminCannotCreatePlatformInstance() {
        CreateIntegrationInstanceRequest request = CreateIntegrationInstanceRequest.builder()
                .providerId("slack")
                .name("Global Slack")
                .scope(IntegrationScope.PLATFORM)
                .build();

        assertThatThrownBy(() -> instanceService.createInstance(companyOwnerPrincipal, request))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Only platform administrators may register PLATFORM scope integrations");
    }

    @Test
    @DisplayName("Company user cannot create integrations for a foreign company ID")
    void testCannotCreateInstanceForForeignCompany() {
        CreateIntegrationInstanceRequest request = CreateIntegrationInstanceRequest.builder()
                .providerId("slack")
                .name("Foreign Slack")
                .scope(IntegrationScope.COMPANY)
                .companyId(999L) // Trying to spoof foreign company
                .build();

        when(authorizationService.resolvePrimaryCompanyId(companyOwnerPrincipal)).thenReturn(101L);

        assertThatThrownBy(() -> instanceService.createInstance(companyOwnerPrincipal, request))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("You cannot create integrations for another company");
    }

    @Test
    @DisplayName("Secret in metadata is detected and strictly rejected")
    void testSecretInMetadataRejected() {
        CreateIntegrationInstanceRequest request = CreateIntegrationInstanceRequest.builder()
                .providerId("slack")
                .name("Acme Slack with Secret")
                .scope(IntegrationScope.COMPANY)
                .configMetadata("{\"client_secret\":\"super-secret-key-12345\"}")
                .build();

        when(authorizationService.resolvePrimaryCompanyId(companyOwnerPrincipal)).thenReturn(101L);
        when(authorizationService.hasCapability(companyOwnerPrincipal, IntegrationCapability.ADD_INTEGRATION, IntegrationScope.COMPANY, 101L)).thenReturn(true);
        when(providerRepository.findByProviderId("slack")).thenReturn(Optional.of(slackProvider));

        assertThatThrownBy(() -> instanceService.createInstance(companyOwnerPrincipal, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Potential secret detected in configuration metadata");
    }

    @Test
    @DisplayName("Duplicate integration instance for same company and provider is rejected")
    void testDuplicateCompanyInstanceRejected() {
        CreateIntegrationInstanceRequest request = CreateIntegrationInstanceRequest.builder()
                .providerId("slack")
                .name("Second Slack Instance")
                .scope(IntegrationScope.COMPANY)
                .build();

        when(authorizationService.resolvePrimaryCompanyId(companyOwnerPrincipal)).thenReturn(101L);
        when(authorizationService.hasCapability(companyOwnerPrincipal, IntegrationCapability.ADD_INTEGRATION, IntegrationScope.COMPANY, 101L)).thenReturn(true);
        when(providerRepository.findByProviderId("slack")).thenReturn(Optional.of(slackProvider));
        when(instanceRepository.existsByScopeAndCompanyIdAndProviderId(IntegrationScope.COMPANY, 101L, "slack")).thenReturn(true);

        assertThatThrownBy(() -> instanceService.createInstance(companyOwnerPrincipal, request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already exists for this company");
    }

    @Test
    @DisplayName("Transitioning status with valid lifecycle step updates status and logs activity")
    void testChangeStatusSuccess() {
        IntegrationInstance existing = IntegrationInstance.builder()
                .id(701L)
                .providerId("slack")
                .name("Acme Slack")
                .scope(IntegrationScope.COMPANY)
                .companyId(101L)
                .status(IntegrationLifecycleState.CONFIGURING)
                .enabled(true)
                .createdBy("owner@acme.com")
                .build();

        when(instanceRepository.findById(701L)).thenReturn(Optional.of(existing));
        when(authorizationService.hasCapability(eq(companyOwnerPrincipal), any(IntegrationCapability.class), eq(IntegrationScope.COMPANY), eq(101L))).thenReturn(true);
        when(instanceRepository.save(any(IntegrationInstance.class))).thenAnswer(inv -> inv.getArgument(0));

        ChangeInstanceStatusRequest changeReq = ChangeInstanceStatusRequest.builder()
                .targetStatus(IntegrationLifecycleState.PENDING_AUTHORIZATION)
                .reason("Configuration complete, awaiting admin oauth consent")
                .build();

        IntegrationInstanceDto result = instanceService.changeStatus(companyOwnerPrincipal, 701L, changeReq);

        assertThat(result.getStatus()).isEqualTo(IntegrationLifecycleState.PENDING_AUTHORIZATION);
        assertThat(result.getStatusMessage()).isEqualTo("Configuration complete, awaiting admin oauth consent");

        ArgumentCaptor<IntegrationActivityLog> captor = ArgumentCaptor.forClass(IntegrationActivityLog.class);
        verify(activityLogRepository).save(captor.capture());
        IntegrationActivityLog savedLog = captor.getValue();
        assertThat(savedLog.getPreviousStatus()).isEqualTo(IntegrationLifecycleState.CONFIGURING);
        assertThat(savedLog.getNewStatus()).isEqualTo(IntegrationLifecycleState.PENDING_AUTHORIZATION);
    }

    @Test
    @DisplayName("Invalid status transition is rejected with InvalidLifecycleTransitionException")
    void testInvalidStatusTransitionRejected() {
        IntegrationInstance existing = IntegrationInstance.builder()
                .id(702L)
                .providerId("slack")
                .name("Acme Slack")
                .scope(IntegrationScope.COMPANY)
                .companyId(101L)
                .status(IntegrationLifecycleState.NOT_CONFIGURED)
                .enabled(true)
                .build();

        when(instanceRepository.findById(702L)).thenReturn(Optional.of(existing));

        ChangeInstanceStatusRequest changeReq = ChangeInstanceStatusRequest.builder()
                .targetStatus(IntegrationLifecycleState.CONNECTED) // Illegal from NOT_CONFIGURED
                .reason("Attempting direct connection bypass")
                .build();

        assertThatThrownBy(() -> instanceService.changeStatus(companyOwnerPrincipal, 702L, changeReq))
                .isInstanceOf(InvalidLifecycleTransitionException.class);
    }

    @Test
    @DisplayName("Cross-tenant isolation: Foreign company integration lookup returns 404")
    void testCrossTenantLookupFails() {
        IntegrationInstance foreignInstance = IntegrationInstance.builder()
                .id(801L)
                .providerId("slack")
                .name("Beta Corp Slack")
                .scope(IntegrationScope.COMPANY)
                .companyId(202L) // Belongs to Beta Corp
                .status(IntegrationLifecycleState.CONNECTED)
                .build();

        when(instanceRepository.findById(801L)).thenReturn(Optional.of(foreignInstance));
        doThrow(new ResourceNotFoundException("Integration instance not found: 801"))
                .when(ownershipService).verifyAccess(eq(companyOwnerPrincipal), eq(foreignInstance), any());

        assertThatThrownBy(() -> instanceService.getInstanceById(companyOwnerPrincipal, 801L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Integration instance not found");
    }

    @Test
    @DisplayName("Personal integration isolation: Another user cannot access personal integration")
    void testPersonalIntegrationIsolation() {
        IntegrationInstance personalInstance = IntegrationInstance.builder()
                .id(901L)
                .providerId("google-calendar")
                .name("User 10 Personal Calendar")
                .scope(IntegrationScope.PERSONAL_USER)
                .userId(10L) // Belongs to User 10
                .status(IntegrationLifecycleState.CONNECTED)
                .build();

        when(instanceRepository.findById(901L)).thenReturn(Optional.of(personalInstance));
        doThrow(new ResourceNotFoundException("Integration instance not found: 901"))
                .when(ownershipService).verifyAccess(eq(regularUserPrincipal), eq(personalInstance), any());

        // Regular user principal has ID 3L
        assertThatThrownBy(() -> instanceService.getInstanceById(regularUserPrincipal, 901L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Integration instance not found");
    }

    @Test
    @DisplayName("Module 07: validateConnection reports live health when adapter is implemented")
    void testValidateConnection_AdapterImplemented() {
        IntegrationInstance instance = IntegrationInstance.builder()
                .id(101L)
                .providerId("slack")
                .name("Acme Slack")
                .scope(IntegrationScope.COMPANY)
                .companyId(101L)
                .status(IntegrationLifecycleState.CONNECTED)
                .build();

        IntegrationProvider provider = IntegrationProvider.builder()
                .providerId("slack")
                .name("Slack Workspace")
                .adapterImplemented(true)
                .build();

        when(instanceRepository.findById(101L)).thenReturn(Optional.of(instance));
        when(authorizationService.hasCapability(eq(companyOwnerPrincipal), any(), eq(IntegrationScope.COMPANY), eq(101L))).thenReturn(true);
        when(providerRepository.findByProviderId("slack")).thenReturn(Optional.of(provider));
        when(instanceRepository.save(any(IntegrationInstance.class))).thenAnswer(inv -> inv.getArgument(0));

        IntegrationValidationResultDto result = instanceService.validateConnection(companyOwnerPrincipal, 101L);

        assertThat(result.isSuccessful()).isTrue();
        assertThat(result.isAdapterImplemented()).isTrue();
        assertThat(result.getHealthStatus()).isEqualTo(IntegrationHealthStatus.HEALTHY);
        assertThat(result.getStatusMessage()).contains("Connection validated successfully");
        verify(activityLogRepository).save(any());
    }

    @Test
    @DisplayName("Module 07: validateConnection honestly reports UNSUPPORTED when adapter is false")
    void testValidateConnection_AdapterNotImplemented() {
        IntegrationInstance instance = IntegrationInstance.builder()
                .id(102L)
                .providerId("unsupported-tool")
                .name("Acme Tool")
                .scope(IntegrationScope.COMPANY)
                .companyId(101L)
                .status(IntegrationLifecycleState.CONNECTED)
                .build();

        IntegrationProvider provider = IntegrationProvider.builder()
                .providerId("unsupported-tool")
                .name("Unsupported Tool")
                .adapterImplemented(false)
                .build();

        when(instanceRepository.findById(102L)).thenReturn(Optional.of(instance));
        when(authorizationService.hasCapability(eq(companyOwnerPrincipal), any(), eq(IntegrationScope.COMPANY), eq(101L))).thenReturn(true);
        when(providerRepository.findByProviderId("unsupported-tool")).thenReturn(Optional.of(provider));
        when(instanceRepository.save(any(IntegrationInstance.class))).thenAnswer(inv -> inv.getArgument(0));

        IntegrationValidationResultDto result = instanceService.validateConnection(companyOwnerPrincipal, 102L);

        assertThat(result.isSuccessful()).isFalse();
        assertThat(result.isAdapterImplemented()).isFalse();
        assertThat(result.getHealthStatus()).isEqualTo(IntegrationHealthStatus.UNKNOWN);
        assertThat(result.getStatusMessage()).contains("Adapter not implemented");
    }

    @Test
    @DisplayName("Module 07: disconnectInstance transitions to DISCONNECTED and records audit log")
    void testDisconnectInstance_Success() {
        IntegrationInstance instance = IntegrationInstance.builder()
                .id(103L)
                .providerId("slack")
                .name("Acme Slack")
                .scope(IntegrationScope.COMPANY)
                .companyId(101L)
                .status(IntegrationLifecycleState.CONNECTED)
                .enabled(true)
                .build();

        when(instanceRepository.findById(103L)).thenReturn(Optional.of(instance));
        when(authorizationService.hasCapability(eq(companyOwnerPrincipal), eq(IntegrationCapability.DISCONNECT), eq(IntegrationScope.COMPANY), eq(101L))).thenReturn(true);
        when(instanceRepository.save(any(IntegrationInstance.class))).thenAnswer(inv -> inv.getArgument(0));

        DisconnectIntegrationRequest req = DisconnectIntegrationRequest.builder()
                .reason("Migrating workspaces")
                .revokeExternalTokens(true)
                .build();

        IntegrationInstanceDto dto = instanceService.disconnectInstance(companyOwnerPrincipal, 103L, req);

        assertThat(dto.getStatus()).isEqualTo(IntegrationLifecycleState.DISCONNECTED);
        assertThat(dto.isEnabled()).isFalse();
        verify(activityLogRepository, atLeast(1)).save(any());
    }

    @Test
    @DisplayName("Module 07: enable and disable instances enforce proper state and permissions")
    void testEnableAndDisableInstance() {
        IntegrationInstance instance = IntegrationInstance.builder()
                .id(104L)
                .providerId("slack")
                .name("Acme Slack")
                .scope(IntegrationScope.COMPANY)
                .companyId(101L)
                .status(IntegrationLifecycleState.CONNECTED)
                .enabled(true)
                .build();

        when(instanceRepository.findById(104L)).thenReturn(Optional.of(instance));
        when(authorizationService.hasCapability(eq(companyOwnerPrincipal), eq(IntegrationCapability.TOGGLE_STATUS), eq(IntegrationScope.COMPANY), eq(101L))).thenReturn(true);
        when(instanceRepository.save(any(IntegrationInstance.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1. Disable
        IntegrationInstanceDto disabled = instanceService.disableInstance(companyOwnerPrincipal, 104L, "Scheduled maintenance");
        assertThat(disabled.getStatus()).isEqualTo(IntegrationLifecycleState.DISABLED);
        assertThat(disabled.isEnabled()).isFalse();

        // 2. Enable
        IntegrationInstanceDto enabled = instanceService.enableInstance(companyOwnerPrincipal, 104L);
        assertThat(enabled.getStatus()).isEqualTo(IntegrationLifecycleState.CONNECTED);
        assertThat(enabled.isEnabled()).isTrue();
    }

    @Test
    @DisplayName("Module 07: decommissionInstance safely retires instance with reason")
    void testDecommissionInstance() {
        IntegrationInstance instance = IntegrationInstance.builder()
                .id(105L)
                .providerId("slack")
                .name("Acme Slack")
                .scope(IntegrationScope.COMPANY)
                .companyId(101L)
                .status(IntegrationLifecycleState.DISCONNECTED)
                .enabled(false)
                .build();

        when(instanceRepository.findById(105L)).thenReturn(Optional.of(instance));
        when(authorizationService.hasCapability(eq(companyOwnerPrincipal), eq(IntegrationCapability.DISCONNECT), eq(IntegrationScope.COMPANY), eq(101L))).thenReturn(true);
        when(instanceRepository.save(any(IntegrationInstance.class))).thenAnswer(inv -> inv.getArgument(0));

        DecommissionIntegrationRequest req = DecommissionIntegrationRequest.builder()
                .reason("End of enterprise contract")
                .build();

        IntegrationInstanceDto decommissioned = instanceService.decommissionInstance(companyOwnerPrincipal, 105L, req);

        assertThat(decommissioned.getStatus()).isEqualTo(IntegrationLifecycleState.DECOMMISSIONED);
        assertThat(decommissioned.getDecommissionReason()).isEqualTo("End of enterprise contract");
        assertThat(decommissioned.getDecommissionedAt()).isNotNull();
    }
}

