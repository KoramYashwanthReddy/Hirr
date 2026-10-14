package com.hyrrapp.modules.integration.versioning;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.model.ConfigLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.EnvironmentType;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentConfigRepository;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigAuditService;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentService;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.versioning.dto.ChangeApprovalDto;
import com.hyrrapp.modules.integration.versioning.dto.ReviewDecisionRequest;
import com.hyrrapp.modules.integration.versioning.dto.SubmitChangeReviewRequest;
import com.hyrrapp.modules.integration.versioning.entity.IntegrationConfigApproval;
import com.hyrrapp.modules.integration.versioning.model.ChangeApprovalStatus;
import com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel;
import com.hyrrapp.modules.integration.versioning.repository.IntegrationConfigApprovalRepository;
import com.hyrrapp.modules.integration.versioning.service.IntegrationChangeApprovalService;
import com.hyrrapp.modules.integration.versioning.service.IntegrationRiskAssessmentService;
import com.hyrrapp.modules.integration.versioning.service.IntegrationVersionComparisonService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationChangeApprovalServiceTest {

    @Mock
    private IntegrationEnvironmentService environmentService;

    @Mock
    private IntegrationEnvironmentConfigRepository configRepository;

    @Mock
    private IntegrationConfigApprovalRepository approvalRepository;

    @Mock
    private IntegrationInstanceRepository instanceRepository;

    @Mock
    private IntegrationRiskAssessmentService riskAssessmentService;

    @Mock
    private IntegrationVersionComparisonService comparisonService;

    @Mock
    private IntegrationConfigAuditService auditService;

    @InjectMocks
    private IntegrationChangeApprovalService approvalService;

    private UserPrincipal authorPrincipal;
    private UserPrincipal reviewerPrincipal;
    private IntegrationEnvironment prodEnv;
    private IntegrationInstance instance;
    private IntegrationEnvironmentConfig draftConfig;

    @BeforeEach
    void setUp() {
        authorPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("developer@company.com")
                .role(Role.COMPANY_ADMIN)
                .build();

        reviewerPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("lead.architect@company.com")
                .role(Role.COMPANY_OWNER)
                .build();

        prodEnv = IntegrationEnvironment.builder()
                .id(20L)
                .envKey("production")
                .name("Production")
                .environmentType(EnvironmentType.PRODUCTION)
                .isProduction(true)
                .build();

        instance = IntegrationInstance.builder()
                .id(50L)
                .name("Primary GitHub")
                .providerId("github")
                .build();

        draftConfig = IntegrationEnvironmentConfig.builder()
                .id(201L)
                .environmentId(20L)
                .instanceId(50L)
                .configVersion(3)
                .configStatus(ConfigLifecycleStatus.DRAFT)
                .configData("{\"org\":\"acme-prod\",\"timeout\":60}")
                .credentialReference("vault:gh:prod")
                .isActive(false)
                .createdBy("developer@company.com")
                .build();
    }

    @Test
    @DisplayName("submitForReview: Generates checksum, assigns PENDING_REVIEW, and creates approval record")
    void submitForReview_success() {
        when(environmentService.findAndAuthorize(authorPrincipal, 20L)).thenReturn(prodEnv);
        when(configRepository.findById(201L)).thenReturn(Optional.of(draftConfig));
        when(instanceRepository.findById(50L)).thenReturn(Optional.of(instance));
        when(configRepository.findByEnvironmentIdAndInstanceIdAndIsActiveTrue(20L, 50L)).thenReturn(Optional.empty());
        when(comparisonService.parseMap(any())).thenReturn(Collections.emptyMap());
        when(comparisonService.computeFieldDifferences(any(), any())).thenReturn(Collections.emptyList());

        when(riskAssessmentService.assessRisk(any(), any(), any(), any(), any(), eq(true)))
                .thenReturn(new IntegrationRiskAssessmentService.AssessmentResult(
                        com.hyrrapp.modules.integration.versioning.model.ChangeClassification.CONFIGURATION_CHANGE,
                        ChangeRiskLevel.HIGH,
                        Collections.singletonList("Production tier modification"),
                        true
                ));

        when(approvalRepository.save(any(IntegrationConfigApproval.class)))
                .thenAnswer(i -> {
                    IntegrationConfigApproval a = i.getArgument(0);
                    a.setId(1001L);
                    return a;
                });

        SubmitChangeReviewRequest req = SubmitChangeReviewRequest.builder()
                .changeSummary("Production timeout increase")
                .justification("Prevent webhook timeouts during peak loads")
                .build();

        ChangeApprovalDto dto = approvalService.submitForReview(authorPrincipal, 20L, 201L, req);

        assertThat(dto.getApprovalStatus()).isEqualTo(ChangeApprovalStatus.PENDING_REVIEW);
        assertThat(dto.getRequestedBy()).isEqualTo("developer@company.com");
        assertThat(dto.getConfigChecksum()).isNotEmpty();
        assertThat(draftConfig.getApprovalStatus()).isEqualTo(ChangeApprovalStatus.PENDING_REVIEW);

        verify(auditService).recordAudit(eq(authorPrincipal), any(), eq(20L), eq(50L), eq(201L), isNull(), anyString(), eq("SUCCESS"));
    }

    @Test
    @DisplayName("reviewDecision: Rejects self-approval by author in production environment")
    void reviewDecision_separationOfDutiesEnforced() {
        String checksum = approvalService.calculateChecksum(draftConfig.getConfigData(), draftConfig.getCredentialReference());
        draftConfig.setConfigChecksum(checksum);
        draftConfig.setRiskLevel(ChangeRiskLevel.HIGH);
        draftConfig.setApprovalStatus(ChangeApprovalStatus.PENDING_REVIEW);

        IntegrationConfigApproval existingApproval = IntegrationConfigApproval.builder()
                .id(1001L)
                .configId(201L)
                .environmentId(20L)
                .instanceId(50L)
                .approvalStatus(ChangeApprovalStatus.PENDING_REVIEW)
                .requestedBy("developer@company.com")
                .configChecksum(checksum)
                .riskLevel(ChangeRiskLevel.HIGH)
                .build();

        when(environmentService.findAndAuthorize(authorPrincipal, 20L)).thenReturn(prodEnv);
        when(configRepository.findById(201L)).thenReturn(Optional.of(draftConfig));
        when(instanceRepository.findById(50L)).thenReturn(Optional.of(instance));
        when(approvalRepository.findFirstByConfigIdOrderByCreatedAtDesc(201L)).thenReturn(Optional.of(existingApproval));

        ReviewDecisionRequest req = ReviewDecisionRequest.builder()
                .decision(ChangeApprovalStatus.APPROVED)
                .comments("Self approval attempt")
                .build();

        assertThrows(BadRequestException.class, () ->
                approvalService.reviewDecision(authorPrincipal, 20L, 201L, req));
    }

    @Test
    @DisplayName("reviewDecision: Rejects approval when configuration was modified after review submission")
    void reviewDecision_modifiedConfigRejected() {
        String initialChecksum = "initial-sha-256-hash";
        draftConfig.setConfigChecksum("different-sha-256-hash"); // altered config
        draftConfig.setRiskLevel(ChangeRiskLevel.HIGH);

        IntegrationConfigApproval existingApproval = IntegrationConfigApproval.builder()
                .id(1001L)
                .configId(201L)
                .environmentId(20L)
                .instanceId(50L)
                .approvalStatus(ChangeApprovalStatus.PENDING_REVIEW)
                .requestedBy("developer@company.com")
                .configChecksum(initialChecksum)
                .riskLevel(ChangeRiskLevel.HIGH)
                .build();

        when(environmentService.findAndAuthorize(reviewerPrincipal, 20L)).thenReturn(prodEnv);
        when(configRepository.findById(201L)).thenReturn(Optional.of(draftConfig));
        when(instanceRepository.findById(50L)).thenReturn(Optional.of(instance));
        when(approvalRepository.findFirstByConfigIdOrderByCreatedAtDesc(201L)).thenReturn(Optional.of(existingApproval));

        ReviewDecisionRequest req = ReviewDecisionRequest.builder()
                .decision(ChangeApprovalStatus.APPROVED)
                .comments("Approved")
                .build();

        assertThrows(BadRequestException.class, () ->
                approvalService.reviewDecision(reviewerPrincipal, 20L, 201L, req));
    }

    @Test
    @DisplayName("reviewDecision: Authorizes separate reviewer and sets APPROVED status")
    void reviewDecision_authorizedReviewerSuccess() {
        String checksum = approvalService.calculateChecksum(draftConfig.getConfigData(), draftConfig.getCredentialReference());
        draftConfig.setConfigChecksum(checksum);
        draftConfig.setRiskLevel(ChangeRiskLevel.HIGH);

        IntegrationConfigApproval existingApproval = IntegrationConfigApproval.builder()
                .id(1001L)
                .configId(201L)
                .environmentId(20L)
                .instanceId(50L)
                .approvalStatus(ChangeApprovalStatus.PENDING_REVIEW)
                .requestedBy("developer@company.com")
                .configChecksum(checksum)
                .riskLevel(ChangeRiskLevel.HIGH)
                .build();

        when(environmentService.findAndAuthorize(reviewerPrincipal, 20L)).thenReturn(prodEnv);
        when(configRepository.findById(201L)).thenReturn(Optional.of(draftConfig));
        when(instanceRepository.findById(50L)).thenReturn(Optional.of(instance));
        when(approvalRepository.findFirstByConfigIdOrderByCreatedAtDesc(201L)).thenReturn(Optional.of(existingApproval));
        when(approvalRepository.save(any(IntegrationConfigApproval.class))).thenAnswer(i -> i.getArgument(0));

        ReviewDecisionRequest req = ReviewDecisionRequest.builder()
                .decision(ChangeApprovalStatus.APPROVED)
                .comments("Verified and approved for production")
                .build();

        ChangeApprovalDto dto = approvalService.reviewDecision(reviewerPrincipal, 20L, 201L, req);

        assertThat(dto.getApprovalStatus()).isEqualTo(ChangeApprovalStatus.APPROVED);
        assertThat(dto.getReviewedBy()).isEqualTo("lead.architect@company.com");
        assertThat(draftConfig.getApprovalStatus()).isEqualTo(ChangeApprovalStatus.APPROVED);

        verify(auditService).recordAudit(eq(reviewerPrincipal), any(), eq(20L), eq(50L), eq(201L), isNull(), anyString(), eq("SUCCESS"));
    }
}
