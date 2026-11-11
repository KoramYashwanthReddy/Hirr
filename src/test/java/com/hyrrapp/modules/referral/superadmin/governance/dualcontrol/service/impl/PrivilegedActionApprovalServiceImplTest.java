package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dispute.dto.AuthorizeAdjustmentRequest;
import com.hyrrapp.modules.referral.dispute.service.ReferralCreditAdjustmentService;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.model.ReferralAuditEventCategory;
import com.hyrrapp.modules.referral.model.ReferralAuditEventType;
import com.hyrrapp.modules.referral.model.ReferralAuditOutcome;
import com.hyrrapp.modules.referral.repository.ReferralAuditEventRepository;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.dto.*;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.entity.PrivilegedActionApprovalRequestEntity;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.entity.PrivilegedActionDecisionHistoryEntity;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.ApprovalRequestStatus;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionScope;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionType;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.repository.PrivilegedActionApprovalRequestRepository;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.repository.PrivilegedActionDecisionHistoryRepository;
import com.hyrrapp.modules.referral.superadmin.killswitch.dto.ActivateEmergencyControlRequest;
import com.hyrrapp.modules.referral.superadmin.killswitch.dto.EmergencyControlStatusDto;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType;
import com.hyrrapp.modules.referral.superadmin.killswitch.service.ReferralEmergencyControlService;
import com.hyrrapp.modules.referral.superadmin.policy.dto.GlobalPolicyVersionDto;
import com.hyrrapp.modules.referral.superadmin.policy.dto.PublishPolicyRequest;
import com.hyrrapp.modules.referral.superadmin.policy.service.GlobalReferralPolicyService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 90: Privileged Action Approval Service Implementation Tests")
class PrivilegedActionApprovalServiceImplTest {

    @Mock
    private PrivilegedActionApprovalRequestRepository requestRepository;
    @Mock
    private PrivilegedActionDecisionHistoryRepository historyRepository;
    @Mock
    private ReferralAuditEventRepository auditEventRepository;
    @Mock
    private TenantAuthorizationService tenantAuthorizationService;
    @Mock
    private GlobalReferralPolicyService globalReferralPolicyService;
    @Mock
    private ReferralEmergencyControlService emergencyControlService;
    @Mock
    private ReferralCreditAdjustmentService creditAdjustmentService;

    private ObjectMapper objectMapper;
    private PrivilegedActionApprovalServiceImpl service;

    private Authentication requesterAuth;
    private Authentication approverAuth;
    private Authentication companyAdminAuth;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        service = new PrivilegedActionApprovalServiceImpl(
                requestRepository,
                historyRepository,
                auditEventRepository,
                tenantAuthorizationService,
                objectMapper,
                globalReferralPolicyService,
                emergencyControlService,
                creditAdjustmentService
        );

        UserPrincipal requesterPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("requester@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        requesterAuth = new UsernamePasswordAuthenticationToken(requesterPrincipal, null, requesterPrincipal.getAuthorities());

        UserPrincipal approverPrincipal = UserPrincipal.builder()
                .id(102L)
                .email("approver@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        approverAuth = new UsernamePasswordAuthenticationToken(approverPrincipal, null, approverPrincipal.getAuthorities());

        UserPrincipal companyAdminPrincipal = UserPrincipal.builder()
                .id(201L)
                .email("hr@companyA.com")
                .role(Role.COMPANY_ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();
        companyAdminAuth = new UsernamePasswordAuthenticationToken(companyAdminPrincipal, null, companyAdminPrincipal.getAuthorities());

        lenient().when(requestRepository.save(any(PrivilegedActionApprovalRequestEntity.class))).thenAnswer(i -> {
            PrivilegedActionApprovalRequestEntity e = i.getArgument(0);
            if (e.getId() == null) e.setId(99L);
            return e;
        });
    }

    private String sha256(String input) {
        if (input == null) input = "";
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("submitRequest creates pending approval request with SHA-256 fingerprint, 72h expiry, and audit log")
    void submitRequest_valid_createsPendingRequest() {
        SubmitPrivilegedActionRequest submitDto = SubmitPrivilegedActionRequest.builder()
                .actionType(PrivilegedActionType.PUBLISH_GLOBAL_POLICY)
                .targetEntityType("POLICY")
                .targetEntityId("POL-2026-Q2")
                .requestReason("Updated reward structure for software engineering roles")
                .proposedPayloadJson("{\"policyName\":\"Q2-Policy\"}")
                .build();

        when(requestRepository.save(any(PrivilegedActionApprovalRequestEntity.class))).thenAnswer(invocation -> {
            PrivilegedActionApprovalRequestEntity entity = invocation.getArgument(0);
            entity.setId(1L);
            return entity;
        });

        PrivilegedActionApprovalRequestDto result = service.submitRequest(requesterAuth, submitDto);

        assertThat(result).isNotNull();
        assertThat(result.getRequestReference()).isNotNull();
        assertThat(result.getStatus()).isEqualTo(ApprovalRequestStatus.PENDING_APPROVAL);
        assertThat(result.getPayloadFingerprintSha256()).isNotBlank();
        assertThat(result.getRequesterUserId()).isEqualTo(101L);
        assertThat(result.getExpiresAt()).isAfter(LocalDateTime.now().plusHours(71));

        verify(auditEventRepository, times(1)).save(argThat(event ->
                event.getEventType() == ReferralAuditEventType.DUAL_CONTROL_REQUESTED &&
                        event.getActionCategory() == ReferralAuditEventCategory.GOVERNANCE_AND_CONTROL &&
                        event.getOutcome() == ReferralAuditOutcome.SUCCESS
        ));
    }

    @Test
    @DisplayName("approveRequest blocks self-approval with AccessDeniedException and logs violation audit event")
    void approveRequest_selfApproval_throwsAccessDeniedAndLogsViolation() {
        PrivilegedActionApprovalRequestEntity entity = PrivilegedActionApprovalRequestEntity.builder()
                .id(1L)
                .requestReference("PAR-REQ-001")
                .actionType(PrivilegedActionType.PUBLISH_GLOBAL_POLICY)
                .scope(PrivilegedActionScope.GLOBAL)
                .status(ApprovalRequestStatus.PENDING_APPROVAL)
                .requesterUserId(101L)
                .requesterEmail("requester@hyrrapp.com")
                .expiresAt(LocalDateTime.now().plusHours(48))
                .proposedPayloadJson("{\"key\":\"val\"}")
                .build();

        when(requestRepository.findWithLockByRequestReference("PAR-REQ-001")).thenReturn(Optional.of(entity));

        DecisionRequest decision = DecisionRequest.builder()
                .decision("APPROVE")
                .decisionReason("I want to approve my own action")
                .build();

        assertThatThrownBy(() -> service.approveRequest(requesterAuth, "PAR-REQ-001", decision, "127.0.0.1", "TestAgent"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Separation of Duties violation");

        verify(auditEventRepository, times(1)).save(argThat(event ->
                event.getEventType() == ReferralAuditEventType.DUAL_CONTROL_VIOLATION_ATTEMPT &&
                        event.getOutcome() == ReferralAuditOutcome.FAILURE
        ));
    }

    @Test
    @DisplayName("approveRequest with distinct approver approves request, updates status, and appends history")
    void approveRequest_distinctApprover_success() {
        String payload = "{\"policyName\":\"Q2\"}";

        when(requestRepository.save(any(PrivilegedActionApprovalRequestEntity.class))).thenAnswer(i -> {
            PrivilegedActionApprovalRequestEntity e = i.getArgument(0);
            e.setId(2L);
            return e;
        });

        PrivilegedActionApprovalRequestDto submitted = service.submitRequest(requesterAuth, SubmitPrivilegedActionRequest.builder()
                .actionType(PrivilegedActionType.PUBLISH_GLOBAL_POLICY)
                .targetEntityType("POLICY")
                .targetEntityId("POL-100")
                .requestReason("Reasonable justification")
                .proposedPayloadJson(payload)
                .build());

        PrivilegedActionApprovalRequestEntity entity = PrivilegedActionApprovalRequestEntity.builder()
                .id(2L)
                .requestReference("PAR-REQ-002")
                .actionType(PrivilegedActionType.PUBLISH_GLOBAL_POLICY)
                .scope(PrivilegedActionScope.GLOBAL)
                .status(ApprovalRequestStatus.PENDING_APPROVAL)
                .requesterUserId(101L)
                .requesterEmail("requester@hyrrapp.com")
                .expiresAt(LocalDateTime.now().plusHours(48))
                .proposedPayloadJson(payload)
                .payloadFingerprintSha256(submitted.getPayloadFingerprintSha256())
                .build();

        when(requestRepository.findWithLockByRequestReference("PAR-REQ-002")).thenReturn(Optional.of(entity));

        DecisionRequest decision = DecisionRequest.builder()
                .decision("APPROVE")
                .decisionReason("Verified policy parameters. Approved.")
                .build();

        PrivilegedActionApprovalRequestDto approved = service.approveRequest(approverAuth, "PAR-REQ-002", decision, "127.0.0.1", "TestAgent");

        assertThat(approved.getStatus()).isEqualTo(ApprovalRequestStatus.APPROVED);
        assertThat(approved.getApproverUserId()).isEqualTo(102L);
        assertThat(approved.getApproverEmail()).isEqualTo("approver@hyrrapp.com");

        verify(historyRepository, atLeastOnce()).save(any(PrivilegedActionDecisionHistoryEntity.class));
        verify(auditEventRepository, atLeastOnce()).save(argThat(event ->
                event.getEventType() == ReferralAuditEventType.DUAL_CONTROL_APPROVED &&
                        event.getOutcome() == ReferralAuditOutcome.SUCCESS
        ));
    }

    @Test
    @DisplayName("approveRequest on expired request throws ReferralDomainException and sets status EXPIRED")
    void approveRequest_expired_throwsDomainException() {
        PrivilegedActionApprovalRequestEntity entity = PrivilegedActionApprovalRequestEntity.builder()
                .id(1L)
                .requestReference("PAR-REQ-003")
                .actionType(PrivilegedActionType.PUBLISH_GLOBAL_POLICY)
                .scope(PrivilegedActionScope.GLOBAL)
                .status(ApprovalRequestStatus.PENDING_APPROVAL)
                .requesterUserId(101L)
                .expiresAt(LocalDateTime.now().minusHours(1))
                .proposedPayloadJson("{}")
                .build();

        when(requestRepository.findWithLockByRequestReference("PAR-REQ-003")).thenReturn(Optional.of(entity));

        DecisionRequest decision = DecisionRequest.builder()
                .decision("APPROVE")
                .decisionReason("Approved after deadline")
                .build();

        assertThatThrownBy(() -> service.approveRequest(approverAuth, "PAR-REQ-003", decision, "127.0.0.1", "TestAgent"))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Approval request has expired");

        assertThat(entity.getStatus()).isEqualTo(ApprovalRequestStatus.EXPIRED);
    }

    @Test
    @DisplayName("rejectRequest with reason sets status REJECTED and saves decision history")
    void rejectRequest_withReason_success() {
        PrivilegedActionApprovalRequestEntity entity = PrivilegedActionApprovalRequestEntity.builder()
                .id(1L)
                .requestReference("PAR-REQ-004")
                .actionType(PrivilegedActionType.PUBLISH_GLOBAL_POLICY)
                .scope(PrivilegedActionScope.GLOBAL)
                .status(ApprovalRequestStatus.PENDING_APPROVAL)
                .requesterUserId(101L)
                .expiresAt(LocalDateTime.now().plusHours(24))
                .proposedPayloadJson("{}")
                .build();

        when(requestRepository.findWithLockByRequestReference("PAR-REQ-004")).thenReturn(Optional.of(entity));

        DecisionRequest decision = DecisionRequest.builder()
                .decision("REJECT")
                .decisionReason("Reward tier budget exceeds authorized platform limits")
                .build();

        PrivilegedActionApprovalRequestDto rejected = service.rejectRequest(approverAuth, "PAR-REQ-004", decision, "127.0.0.1", "TestAgent");

        assertThat(rejected.getStatus()).isEqualTo(ApprovalRequestStatus.REJECTED);
        verify(historyRepository, times(1)).save(any(PrivilegedActionDecisionHistoryEntity.class));
        verify(auditEventRepository, times(1)).save(argThat(event ->
                event.getEventType() == ReferralAuditEventType.DUAL_CONTROL_REJECTED
        ));
    }

    @Test
    @DisplayName("cancelRequest allows requester to cancel their own pending request")
    void cancelRequest_byRequester_success() {
        PrivilegedActionApprovalRequestEntity entity = PrivilegedActionApprovalRequestEntity.builder()
                .id(1L)
                .requestReference("PAR-REQ-005")
                .actionType(PrivilegedActionType.PUBLISH_GLOBAL_POLICY)
                .scope(PrivilegedActionScope.GLOBAL)
                .status(ApprovalRequestStatus.PENDING_APPROVAL)
                .requesterUserId(101L)
                .expiresAt(LocalDateTime.now().plusHours(24))
                .proposedPayloadJson("{}")
                .build();

        when(requestRepository.findWithLockByRequestReference("PAR-REQ-005")).thenReturn(Optional.of(entity));

        PrivilegedActionApprovalRequestDto cancelled = service.cancelRequest(requesterAuth, "PAR-REQ-005", "No longer required", "127.0.0.1", "TestAgent");

        assertThat(cancelled.getStatus()).isEqualTo(ApprovalRequestStatus.CANCELLED);
        verify(auditEventRepository, times(1)).save(argThat(event ->
                event.getEventType() == ReferralAuditEventType.DUAL_CONTROL_CANCELLED
        ));
    }

    @Test
    @DisplayName("cancelRequest by non-requester non-superadmin throws AccessDeniedException")
    void cancelRequest_byNonRequesterNonAdmin_throwsAccessDenied() {
        PrivilegedActionApprovalRequestEntity entity = PrivilegedActionApprovalRequestEntity.builder()
                .id(1L)
                .requestReference("PAR-REQ-006")
                .actionType(PrivilegedActionType.AUTHORIZE_CREDIT_ADJUSTMENT)
                .scope(PrivilegedActionScope.TENANT)
                .companyId(10L)
                .status(ApprovalRequestStatus.PENDING_APPROVAL)
                .requesterUserId(101L)
                .expiresAt(LocalDateTime.now().plusHours(24))
                .proposedPayloadJson("{}")
                .build();

        when(requestRepository.findWithLockByRequestReference("PAR-REQ-006")).thenReturn(Optional.of(entity));

        // companyAdminAuth has user ID 201L (not 101L), role COMPANY_ADMIN
        assertThatThrownBy(() -> service.cancelRequest(companyAdminAuth, "PAR-REQ-006", "Attempted rogue cancel", "127.0.0.1", "TestAgent"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Only the original requester or a Super Administrator can cancel this request");
    }

    @Test
    @DisplayName("executeApprovedAction on unapproved request throws ReferralDomainException")
    void executeApprovedAction_unapproved_throwsDomainException() {
        PrivilegedActionApprovalRequestEntity entity = PrivilegedActionApprovalRequestEntity.builder()
                .id(1L)
                .requestReference("PAR-REQ-007")
                .status(ApprovalRequestStatus.PENDING_APPROVAL)
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();

        when(requestRepository.findWithLockByRequestReference("PAR-REQ-007")).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> service.executeApprovedAction(approverAuth, "PAR-REQ-007", "127.0.0.1", "TestAgent"))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("must be in APPROVED status");
    }

    @Test
    @DisplayName("executeApprovedAction when already EXECUTED returns idempotent result")
    void executeApprovedAction_alreadyExecuted_idempotentSuccess() {
        PrivilegedActionApprovalRequestEntity entity = PrivilegedActionApprovalRequestEntity.builder()
                .id(1L)
                .requestReference("PAR-REQ-008")
                .status(ApprovalRequestStatus.EXECUTED)
                .executionResultSummary("Already applied")
                .executedAt(LocalDateTime.now().minusMinutes(10))
                .build();

        when(requestRepository.findWithLockByRequestReference("PAR-REQ-008")).thenReturn(Optional.of(entity));

        ExecutePrivilegedActionResultDto result = service.executeApprovedAction(approverAuth, "PAR-REQ-008", "127.0.0.1", "TestAgent");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getStatus()).isEqualTo(ApprovalRequestStatus.EXECUTED);
        assertThat(result.getExecutionSummary()).isEqualTo("Already applied");
    }

    @Test
    @DisplayName("executeApprovedAction dispatches real call to GlobalReferralPolicyService")
    void executeApprovedAction_realPolicyPublishDispatch_success() throws Exception {
        String payload = objectMapper.writeValueAsString(PublishPolicyRequest.builder()
                .changeRationale("Q2 publish")
                .build());
        PrivilegedActionApprovalRequestEntity entity = PrivilegedActionApprovalRequestEntity.builder()
                .id(1L)
                .requestReference("PAR-REQ-009")
                .actionType(PrivilegedActionType.PUBLISH_GLOBAL_POLICY)
                .scope(PrivilegedActionScope.GLOBAL)
                .targetEntityId("POL-100")
                .status(ApprovalRequestStatus.APPROVED)
                .approverUserId(102L)
                .expiresAt(LocalDateTime.now().plusHours(24))
                .proposedPayloadJson(payload)
                .payloadFingerprintSha256(sha256(payload))
                .build();

        when(requestRepository.findWithLockByRequestReference("PAR-REQ-009")).thenReturn(Optional.of(entity));
        when(globalReferralPolicyService.publishPolicy(eq("POL-100"), any(), eq(approverAuth)))
                .thenReturn(GlobalPolicyVersionDto.builder().versionNumber(2).build());

        ExecutePrivilegedActionResultDto result = service.executeApprovedAction(approverAuth, "PAR-REQ-009", "127.0.0.1", "TestAgent");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getStatus()).isEqualTo(ApprovalRequestStatus.EXECUTED);
        verify(globalReferralPolicyService, times(1)).publishPolicy(eq("POL-100"), any(), eq(approverAuth));
        verify(auditEventRepository, times(1)).save(argThat(event ->
                event.getEventType() == ReferralAuditEventType.DUAL_CONTROL_EXECUTED
        ));
    }

    @Test
    @DisplayName("executeApprovedAction dispatches real call to ReferralEmergencyControlService")
    void executeApprovedAction_realKillswitchDispatch_success() throws Exception {
        String payload = objectMapper.writeValueAsString(ActivateEmergencyControlRequest.builder()
                .controlType(ReferralEmergencyControlType.GLOBAL_REFERRAL_SUSPENSION)
                .reason("Security incident investigation in progress")
                .build());
        PrivilegedActionApprovalRequestEntity entity = PrivilegedActionApprovalRequestEntity.builder()
                .id(1L)
                .requestReference("PAR-REQ-010")
                .actionType(PrivilegedActionType.ACTIVATE_EMERGENCY_CONTROL)
                .scope(PrivilegedActionScope.GLOBAL)
                .targetEntityId("EMG-GLOBAL")
                .status(ApprovalRequestStatus.APPROVED)
                .approverUserId(102L)
                .expiresAt(LocalDateTime.now().plusHours(24))
                .proposedPayloadJson(payload)
                .payloadFingerprintSha256(sha256(payload))
                .build();

        when(requestRepository.findWithLockByRequestReference("PAR-REQ-010")).thenReturn(Optional.of(entity));
        when(emergencyControlService.activateControl(any(), eq(approverAuth)))
                .thenReturn(EmergencyControlStatusDto.builder()
                        .id(10L)
                        .controlType(ReferralEmergencyControlType.GLOBAL_REFERRAL_SUSPENSION)
                        .build());

        ExecutePrivilegedActionResultDto result = service.executeApprovedAction(approverAuth, "PAR-REQ-010", "127.0.0.1", "TestAgent");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getStatus()).isEqualTo(ApprovalRequestStatus.EXECUTED);
        verify(emergencyControlService, times(1)).activateControl(any(), eq(approverAuth));
    }

    @Test
    @DisplayName("executeApprovedAction dispatches real call to ReferralCreditAdjustmentService")
    void executeApprovedAction_realCreditAdjustmentDispatch_success() throws Exception {
        String payload = objectMapper.writeValueAsString(AuthorizeAdjustmentRequest.builder()
                .authorizationNotes("Authorized after multi-party review")
                .build());
        PrivilegedActionApprovalRequestEntity entity = PrivilegedActionApprovalRequestEntity.builder()
                .id(1L)
                .requestReference("PAR-REQ-011")
                .actionType(PrivilegedActionType.AUTHORIZE_CREDIT_ADJUSTMENT)
                .scope(PrivilegedActionScope.GLOBAL)
                .targetEntityId("ADJ-2026-0001")
                .status(ApprovalRequestStatus.APPROVED)
                .approverUserId(102L)
                .expiresAt(LocalDateTime.now().plusHours(24))
                .proposedPayloadJson(payload)
                .payloadFingerprintSha256(sha256(payload))
                .build();

        when(requestRepository.findWithLockByRequestReference("PAR-REQ-011")).thenReturn(Optional.of(entity));
        when(creditAdjustmentService.authorizeAdjustment(eq("ADJ-2026-0001"), any(), eq(approverAuth)))
                .thenReturn(com.hyrrapp.modules.referral.dispute.dto.CreditAdjustmentDto.builder()
                        .adjustmentReference("ADJ-2026-0001")
                        .creditDelta(BigDecimal.valueOf(250))
                        .build());

        ExecutePrivilegedActionResultDto result = service.executeApprovedAction(approverAuth, "PAR-REQ-011", "127.0.0.1", "TestAgent");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getStatus()).isEqualTo(ApprovalRequestStatus.EXECUTED);
        verify(creditAdjustmentService, times(1)).authorizeAdjustment(eq("ADJ-2026-0001"), any(), eq(approverAuth));
    }

    @Test
    @DisplayName("tenant isolation blocks company admin from interacting with requests of a different company")
    void tenantIsolation_differentCompany_throwsAccessDenied() {
        String payload = "{}";
        PrivilegedActionApprovalRequestEntity entity = PrivilegedActionApprovalRequestEntity.builder()
                .id(1L)
                .requestReference("PAR-REQ-012")
                .actionType(PrivilegedActionType.AUTHORIZE_CREDIT_ADJUSTMENT)
                .scope(PrivilegedActionScope.TENANT)
                .companyId(999L) // belongs to company 999
                .status(ApprovalRequestStatus.PENDING_APPROVAL)
                .requesterUserId(99L)
                .expiresAt(LocalDateTime.now().plusHours(24))
                .proposedPayloadJson(payload)
                .payloadFingerprintSha256(sha256(payload))
                .build();

        when(requestRepository.findWithLockByRequestReference("PAR-REQ-012")).thenReturn(Optional.of(entity));
        doThrow(new AccessDeniedException("Cannot access privileged action request from another tenant"))
                .when(tenantAuthorizationService).validateTenantAccess(eq(999L), any());

        DecisionRequest decision = DecisionRequest.builder()
                .decision("APPROVE")
                .decisionReason("Unauthorized cross-tenant attempt")
                .build();

        // companyAdminAuth is for companyId 10L
        assertThatThrownBy(() -> service.approveRequest(companyAdminAuth, "PAR-REQ-012", decision, "127.0.0.1", "TestAgent"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Cannot access privileged action request from another tenant");
    }
}
