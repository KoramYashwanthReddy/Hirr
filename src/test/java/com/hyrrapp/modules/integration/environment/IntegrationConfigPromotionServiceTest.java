package com.hyrrapp.modules.integration.environment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.environment.dto.ConfigValidationResultDto;
import com.hyrrapp.modules.integration.environment.dto.ExecutePromotionRequest;
import com.hyrrapp.modules.integration.environment.dto.PromotionPreviewRequest;
import com.hyrrapp.modules.integration.environment.dto.PromotionPreviewResponse;
import com.hyrrapp.modules.integration.environment.dto.PromotionResultDto;
import com.hyrrapp.modules.integration.environment.entity.IntegrationConfigPromotionRecord;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.model.ConfigLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import com.hyrrapp.modules.integration.environment.model.EnvironmentLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.EnvironmentType;
import com.hyrrapp.modules.integration.environment.model.PromotionStatus;
import com.hyrrapp.modules.integration.environment.repository.IntegrationConfigPromotionRecordRepository;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentConfigRepository;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigAuditService;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigPromotionService;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigValidationEngine;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentConfigService;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentService;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.IntegrationOwnershipService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationConfigPromotionServiceTest {

    @Mock private IntegrationEnvironmentService environmentService;
    @Mock private IntegrationEnvironmentConfigService configService;
    @Mock private IntegrationEnvironmentConfigRepository configRepository;
    @Mock private IntegrationConfigPromotionRecordRepository promotionRecordRepository;
    @Mock private IntegrationInstanceRepository instanceRepository;
    @Mock private IntegrationConfigValidationEngine validationEngine;
    @Mock private IntegrationConfigAuditService auditService;
    @Mock private IntegrationOwnershipService ownershipService;

    private IntegrationConfigPromotionService promotionService;
    private ObjectMapper objectMapper;

    private UserPrincipal ownerPrincipal;
    private UserPrincipal regularUserPrincipal;
    private IntegrationEnvironment stagingEnv;
    private IntegrationEnvironment prodEnv;
    private IntegrationInstance instance;
    private IntegrationEnvironmentConfig sourceActiveConfig;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        promotionService = new IntegrationConfigPromotionService(
                environmentService, configService, configRepository,
                promotionRecordRepository, instanceRepository, validationEngine,
                auditService, ownershipService, objectMapper
        );

        ownerPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("owner@hyrrapp.com")
                .role(Role.COMPANY_OWNER)
                .build();

        regularUserPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("user@hyrrapp.com")
                .role(Role.USER)
                .build();

        stagingEnv = IntegrationEnvironment.builder()
                .id(30L)
                .envKey("staging")
                .name("Staging")
                .environmentType(EnvironmentType.STAGING)
                .isProduction(false)
                .orderIndex(30)
                .build();

        prodEnv = IntegrationEnvironment.builder()
                .id(40L)
                .envKey("production")
                .name("Production")
                .environmentType(EnvironmentType.PRODUCTION)
                .isProduction(true)
                .orderIndex(40)
                .build();

        instance = IntegrationInstance.builder()
                .id(99L)
                .name("Stripe Billing Gateway")
                .providerId("stripe")
                .status(IntegrationLifecycleState.CONNECTED)
                .enabled(true)
                .build();

        sourceActiveConfig = IntegrationEnvironmentConfig.builder()
                .id(300L)
                .environmentId(30L)
                .instanceId(99L)
                .configVersion(3)
                .configStatus(ConfigLifecycleStatus.ACTIVE)
                .validationStatus(ConfigValidationStatus.VALID)
                .configData("{\"endpoint\":\"https://api.stripe.com\",\"currency\":\"USD\"}")
                .credentialReference("vault:stripe:staging")
                .isActive(true)
                .build();
    }

    @Test
    @DisplayName("previewPromotion: Correctly identifies planned diffs and checks pipeline rules")
    void previewPromotion_generatesPreviewAndChecksRules() {
        PromotionPreviewRequest req = PromotionPreviewRequest.builder()
                .sourceEnvId(30L)
                .targetEnvId(40L)
                .instanceId(99L)
                .build();

        when(environmentService.findAndAuthorize(ownerPrincipal, 30L)).thenReturn(stagingEnv);
        when(environmentService.findAndAuthorize(ownerPrincipal, 40L)).thenReturn(prodEnv);
        when(instanceRepository.findById(99L)).thenReturn(Optional.of(instance));
        when(configRepository.findByEnvironmentIdAndInstanceIdAndIsActiveTrue(30L, 99L)).thenReturn(Optional.of(sourceActiveConfig));
        when(configRepository.findByEnvironmentIdAndInstanceIdAndIsActiveTrue(40L, 99L)).thenReturn(Optional.empty());
        when(validationEngine.validate(any(), any(), any(), any())).thenReturn(
                ConfigValidationResultDto.builder().result(ConfigValidationStatus.VALID).summary("Clean").build());

        PromotionPreviewResponse preview = promotionService.previewPromotion(ownerPrincipal, req);

        assertThat(preview).isNotNull();
        assertThat(preview.isPromotionAllowed()).isTrue();
        assertThat(preview.isTargetIsProduction()).isTrue();
        assertThat(preview.getSourceConfigVersion()).isEqualTo(3);
    }

    @Test
    @DisplayName("executePromotion: Regular USER role rejected when promoting to Production")
    void executePromotion_regularUserRejectedForProduction() {
        ExecutePromotionRequest req = ExecutePromotionRequest.builder()
                .sourceEnvId(30L)
                .targetEnvId(40L)
                .instanceId(99L)
                .confirmProductionPromotion(true)
                .build();

        when(environmentService.findAndAuthorize(regularUserPrincipal, 30L)).thenReturn(stagingEnv);
        when(environmentService.findAndAuthorize(regularUserPrincipal, 40L)).thenReturn(prodEnv);
        when(instanceRepository.findById(99L)).thenReturn(Optional.of(instance));

        assertThrows(AccessDeniedException.class, () ->
                promotionService.executePromotion(regularUserPrincipal, req));
    }

    @Test
    @DisplayName("executePromotion: Rejected if confirmProductionPromotion is false for Production target")
    void executePromotion_requiresExplicitProductionConfirmation() {
        ExecutePromotionRequest req = ExecutePromotionRequest.builder()
                .sourceEnvId(30L)
                .targetEnvId(40L)
                .instanceId(99L)
                .confirmProductionPromotion(false)
                .build();

        when(environmentService.findAndAuthorize(ownerPrincipal, 30L)).thenReturn(stagingEnv);
        when(environmentService.findAndAuthorize(ownerPrincipal, 40L)).thenReturn(prodEnv);
        when(instanceRepository.findById(99L)).thenReturn(Optional.of(instance));

        assertThrows(BadRequestException.class, () ->
                promotionService.executePromotion(ownerPrincipal, req));
    }

    @Test
    @DisplayName("executePromotion: Successfully promotes with target credential override and audit log")
    void executePromotion_success() {
        ExecutePromotionRequest req = ExecutePromotionRequest.builder()
                .sourceEnvId(30L)
                .targetEnvId(40L)
                .instanceId(99L)
                .targetCredentialReference("vault:stripe:production:live")
                .targetOverrides(Map.of("webhookSecret", "whsec_prod123"))
                .confirmProductionPromotion(true)
                .build();

        when(environmentService.findAndAuthorize(ownerPrincipal, 30L)).thenReturn(stagingEnv);
        when(environmentService.findAndAuthorize(ownerPrincipal, 40L)).thenReturn(prodEnv);
        when(instanceRepository.findById(99L)).thenReturn(Optional.of(instance));
        when(configRepository.findByEnvironmentIdAndInstanceIdAndIsActiveTrue(30L, 99L)).thenReturn(Optional.of(sourceActiveConfig));
        when(configRepository.findByEnvironmentIdAndInstanceIdAndIsActiveTrue(40L, 99L)).thenReturn(Optional.empty());
        when(configRepository.findMaxVersion(40L, 99L)).thenReturn(1);
        when(configRepository.save(any(IntegrationEnvironmentConfig.class))).thenAnswer(i -> {
            IntegrationEnvironmentConfig c = i.getArgument(0);
            if (c.getId() == null) c.setId(401L);
            return c;
        });
        when(validationEngine.validate(eq(prodEnv), eq(instance), any(), eq("owner@hyrrapp.com"))).thenReturn(
                ConfigValidationResultDto.builder().result(ConfigValidationStatus.VALID).summary("Production checks passed").build());
        when(promotionRecordRepository.save(any(IntegrationConfigPromotionRecord.class))).thenAnswer(i -> {
            IntegrationConfigPromotionRecord r = i.getArgument(0);
            r.setId(901L);
            return r;
        });

        PromotionResultDto result = promotionService.executePromotion(ownerPrincipal, req);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(PromotionStatus.COMPLETED);
        assertThat(result.getTargetConfigVersion()).isEqualTo(2);
        verify(promotionRecordRepository).save(any(IntegrationConfigPromotionRecord.class));
        verify(auditService).recordAudit(eq(ownerPrincipal), any(), eq(40L), eq(99L), eq(401L), eq(901L), anyString(), eq("SUCCESS"));
    }
}
