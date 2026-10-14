package com.hyrrapp.modules.integration.environment;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.environment.dto.CreateEnvironmentRequest;
import com.hyrrapp.modules.integration.environment.dto.IntegrationEnvironmentDto;
import com.hyrrapp.modules.integration.environment.dto.UpdateEnvironmentRequest;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.model.EnvironmentLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.EnvironmentType;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentConfigRepository;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentRepository;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigAuditService;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentService;
import com.hyrrapp.modules.integration.model.IntegrationScope;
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
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationEnvironmentServiceTest {

    @Mock
    private IntegrationEnvironmentRepository environmentRepository;

    @Mock
    private IntegrationEnvironmentConfigRepository configRepository;

    @Mock
    private IntegrationConfigAuditService auditService;

    @Mock
    private IntegrationAuthorizationService authorizationService;

    @InjectMocks
    private IntegrationEnvironmentService environmentService;

    private UserPrincipal companyOwner;
    private UserPrincipal otherCompanyUser;
    private IntegrationEnvironment devEnv;
    private IntegrationEnvironment prodEnv;

    @BeforeEach
    void setUp() {
        companyOwner = UserPrincipal.builder()
                .id(1L)
                .email("owner@company.com")
                .role(Role.COMPANY_OWNER)
                .build();

        otherCompanyUser = UserPrincipal.builder()
                .id(2L)
                .email("other@othercompany.com")
                .role(Role.COMPANY_OWNER)
                .build();

        devEnv = IntegrationEnvironment.builder()
                .id(101L)
                .envKey("development")
                .name("Development")
                .environmentType(EnvironmentType.DEVELOPMENT)
                .status(EnvironmentLifecycleStatus.ACTIVE)
                .scope(IntegrationScope.COMPANY)
                .companyId(10L)
                .orderIndex(10)
                .isProduction(false)
                .version(1L)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        prodEnv = IntegrationEnvironment.builder()
                .id(102L)
                .envKey("production")
                .name("Production")
                .environmentType(EnvironmentType.PRODUCTION)
                .status(EnvironmentLifecycleStatus.ACTIVE)
                .scope(IntegrationScope.COMPANY)
                .companyId(10L)
                .orderIndex(40)
                .isProduction(true)
                .version(1L)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("listEnvironments: Seeds standard environments if none exist for tenant")
    void listEnvironments_seedsStandardEnvironmentsWhenEmpty() {
        when(authorizationService.resolvePrimaryCompanyId(companyOwner)).thenReturn(10L);
        when(environmentRepository.countActiveEnvironments(IntegrationScope.COMPANY, 10L, null)).thenReturn(0L);
        when(environmentRepository.findByScopeAndCompanyIdAndStatusNotOrderByOrderIndexAsc(
                IntegrationScope.COMPANY, 10L, EnvironmentLifecycleStatus.ARCHIVED))
                .thenReturn(List.of(devEnv, prodEnv));
        when(configRepository.findByEnvironmentIdAndIsActiveTrue(anyLong())).thenReturn(Collections.emptyList());

        List<IntegrationEnvironmentDto> list = environmentService.listEnvironments(companyOwner);

        verify(environmentRepository).saveAll(any());
        assertThat(list).hasSize(2);
        assertThat(list.get(0).getEnvKey()).isEqualTo("development");
        assertThat(list.get(1).isProduction()).isTrue();
    }

    @Test
    @DisplayName("createEnvironment: Successfully persists new environment with audit log")
    void createEnvironment_success() {
        CreateEnvironmentRequest request = CreateEnvironmentRequest.builder()
                .envKey("qa-sandbox")
                .name("QA Sandbox")
                .environmentType(EnvironmentType.TESTING)
                .orderIndex(25)
                .build();

        when(authorizationService.resolvePrimaryCompanyId(companyOwner)).thenReturn(10L);
        when(environmentRepository.findByScopeAndCompanyIdAndEnvKey(IntegrationScope.COMPANY, 10L, "qa-sandbox"))
                .thenReturn(Optional.empty());
        when(environmentRepository.save(any(IntegrationEnvironment.class))).thenAnswer(inv -> {
            IntegrationEnvironment e = inv.getArgument(0);
            e.setId(200L);
            return e;
        });

        IntegrationEnvironmentDto created = environmentService.createEnvironment(companyOwner, request);

        assertThat(created).isNotNull();
        assertThat(created.getId()).isEqualTo(200L);
        assertThat(created.getEnvKey()).isEqualTo("qa-sandbox");
        verify(auditService).recordAudit(eq(companyOwner), any(), eq(200L), isNull(), isNull(), isNull(), anyString(), eq("SUCCESS"));
    }

    @Test
    @DisplayName("createEnvironment: Rejects duplicate envKey within the tenant scope")
    void createEnvironment_duplicateKeyRejected() {
        CreateEnvironmentRequest request = CreateEnvironmentRequest.builder()
                .envKey("development")
                .name("Dev Duplicate")
                .build();

        when(authorizationService.resolvePrimaryCompanyId(companyOwner)).thenReturn(10L);
        when(environmentRepository.findByScopeAndCompanyIdAndEnvKey(IntegrationScope.COMPANY, 10L, "development"))
                .thenReturn(Optional.of(devEnv));

        assertThrows(DuplicateResourceException.class, () ->
                environmentService.createEnvironment(companyOwner, request));
    }

    @Test
    @DisplayName("archiveEnvironment: Disallows archiving Production tier")
    void archiveEnvironment_productionProtected() {
        when(authorizationService.resolvePrimaryCompanyId(companyOwner)).thenReturn(10L);
        when(environmentRepository.findById(102L)).thenReturn(Optional.of(prodEnv));

        assertThrows(BadRequestException.class, () ->
                environmentService.archiveEnvironment(companyOwner, 102L));
    }

    @Test
    @DisplayName("findAndAuthorize: Rejects cross-tenant environment access")
    void findAndAuthorize_crossTenantAccessDenied() {
        when(environmentRepository.findById(101L)).thenReturn(Optional.of(devEnv));
        when(authorizationService.resolvePrimaryCompanyId(otherCompanyUser)).thenReturn(99L);

        assertThrows(AccessDeniedException.class, () ->
                environmentService.getEnvironmentById(otherCompanyUser, 101L));
    }
}
