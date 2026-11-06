package com.hyrrapp.modules.resumeintelligence.quota;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.quota.QuotaExceededException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.resumeintelligence.quota.dto.*;
import com.hyrrapp.modules.resumeintelligence.quota.entity.*;
import com.hyrrapp.modules.resumeintelligence.quota.enums.*;
import com.hyrrapp.modules.resumeintelligence.quota.repository.*;
import com.hyrrapp.modules.resumeintelligence.quota.service.ResumeParsingQuotaServiceImpl;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 17: Resume Parsing Quota Service Unit Tests")
class ResumeParsingQuotaServiceTest {

    @Mock
    private ResumeParsingQuotaLedgerRepository ledgerRepository;

    @Mock
    private ResumeParsingUsageOperationRepository operationRepository;

    @Mock
    private ResumeParsingQuotaAuditEventRepository auditRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private ResumeVersionRepository resumeVersionRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    private ResumeParsingQuotaServiceImpl quotaService;

    private User candidateUser;
    private UserPrincipal principal;
    private UserDocument testDocument;
    private ResumeParsingQuotaLedgerEntity defaultLedger;

    @BeforeEach
    void setUp() {
        quotaService = new ResumeParsingQuotaServiceImpl(
                userRepository,
                userDocumentRepository,
                resumeVersionRepository,
                subscriptionRepository,
                planRepository,
                billingAccountRepository,
                ledgerRepository,
                operationRepository,
                auditRepository
        );

        candidateUser = User.builder()
                .id(42L)
                .email("candidate@example.com")
                .firstName("John")
                .lastName("Doe")
                .role(Role.USER)
                .build();
        principal = UserPrincipal.create(candidateUser);

        testDocument = UserDocument.builder()
                .id(501L)
                .user(candidateUser)
                .originalFilename("resume.pdf")
                .build();

        LocalDateTime now = LocalDateTime.now();
        defaultLedger = ResumeParsingQuotaLedgerEntity.builder()
                .id(1L)
                .user(candidateUser)
                .periodStart(now.minusDays(5))
                .periodEnd(now.plusDays(25))
                .allocatedQuota(1)
                .consumedCount(0)
                .reservedCount(0)
                .planCode("FREE")
                .build();

        when(userRepository.findById(candidateUser.getId())).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(testDocument.getId())).thenReturn(Optional.of(testDocument));
        when(ledgerRepository.findCurrentLedgerForUser(eq(candidateUser.getId()), any(LocalDateTime.class)))
                .thenReturn(Optional.of(defaultLedger));
        when(ledgerRepository.findCurrentLedgerForUserForUpdate(eq(candidateUser.getId()), any(LocalDateTime.class)))
                .thenReturn(Optional.of(defaultLedger));
        when(ledgerRepository.save(any(ResumeParsingQuotaLedgerEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(operationRepository.save(any(ResumeParsingUsageOperationEntity.class))).thenAnswer(invocation -> {
            ResumeParsingUsageOperationEntity op = invocation.getArgument(0);
            if (op.getId() == null) op.setId(99L);
            return op;
        });
    }

    @Test
    @DisplayName("getEntitlement: Returns candidate free tier entitlement (limit = 1)")
    void testGetEntitlement_FreeCandidate() {
        when(subscriptionRepository.findActiveSubscriptionsByUserId(candidateUser.getId()))
                .thenReturn(Collections.emptyList());

        ResumeParsingEntitlementDto entitlement = quotaService.getEntitlement(principal);

        assertThat(entitlement).isNotNull();
        assertThat(entitlement.getSubscriptionTier()).isEqualTo("FREE");
        assertThat(entitlement.getMonthlyLimit()).isEqualTo(1);
        assertThat(entitlement.isUnlimited()).isFalse();
        assertThat(entitlement.getFeatureCode()).isEqualTo("RESUME_PARSING");
    }

    @Test
    @DisplayName("getEntitlement: Returns Pro plan entitlement (limit = 50)")
    void testGetEntitlement_ProPlan() {
        SubscriptionPlanEntity plan = SubscriptionPlanEntity.builder()
                .id(101L)
                .code("PRO")
                .name("Pro Candidate Plan")
                .build();
        SubscriptionEntity sub = SubscriptionEntity.builder()
                .id(201L)
                .userId(candidateUser.getId())
                .planId(plan.getId())
                .status(SubscriptionStatus.ACTIVE)
                .currentPeriodStart(LocalDateTime.now().minusDays(2))
                .currentPeriodEnd(LocalDateTime.now().plusDays(28))
                .build();

        when(subscriptionRepository.findActiveSubscriptionsByUserId(candidateUser.getId()))
                .thenReturn(List.of(sub));
        when(planRepository.findById(plan.getId()))
                .thenReturn(Optional.of(plan));
        when(ledgerRepository.findCurrentLedgerForUser(eq(candidateUser.getId()), any(LocalDateTime.class)))
                .thenReturn(Optional.empty());

        ResumeParsingEntitlementDto entitlement = quotaService.getEntitlement(principal);

        assertThat(entitlement).isNotNull();
        assertThat(entitlement.getSubscriptionTier()).isEqualTo("PRO");
        assertThat(entitlement.getMonthlyLimit()).isEqualTo(50);
        assertThat(entitlement.isUnlimited()).isFalse();
    }

    @Test
    @DisplayName("getUsageSummary: Computes correct available quota and consumed counts")
    void testGetUsageSummary() {
        defaultLedger.setAllocatedQuota(10);
        defaultLedger.setConsumedCount(3);
        defaultLedger.setReservedCount(2);

        ResumeParsingUsageSummaryDto summary = quotaService.getUsageSummary(principal);

        assertThat(summary).isNotNull();
        assertThat(summary.getTotalAllocated()).isEqualTo(10);
        assertThat(summary.getConsumedCount()).isEqualTo(3);
        assertThat(summary.getReservedCount()).isEqualTo(2);
        assertThat(summary.getRemainingAvailable()).isEqualTo(5);
        assertThat(summary.isUnlimited()).isFalse();
    }

    @Test
    @DisplayName("reserveQuota: Successfully reserves 1 parsing quota unit with pessimistic lock")
    void testReserveQuota_Success() {
        ReserveQuotaRequest request = ReserveQuotaRequest.builder()
                .documentId(testDocument.getId())
                .jobKey("job-uuid-101")
                .operationType(ParsingOperationType.STANDARD_PARSE)
                .build();

        ReserveQuotaResponse response = quotaService.reserveQuota(principal, request);

        assertThat(response).isNotNull();
        assertThat(response.isReserved()).isTrue();
        assertThat(response.getOperationId()).isEqualTo(99L);
        assertThat(response.getStatus()).isEqualTo(ParsingQuotaStatus.RESERVED);
        assertThat(defaultLedger.getReservedCount()).isEqualTo(1);
        assertThat(defaultLedger.getAvailableQuota()).isEqualTo(0);

        verify(operationRepository).save(any(ResumeParsingUsageOperationEntity.class));
        verify(auditRepository).save(any(ResumeParsingQuotaAuditEventEntity.class));
    }

    @Test
    @DisplayName("reserveQuota: Throws QuotaExceededException when remaining quota is 0")
    void testReserveQuota_ExhaustedThrowsException() {
        defaultLedger.setAllocatedQuota(1);
        defaultLedger.setConsumedCount(1);
        defaultLedger.setReservedCount(0);

        ReserveQuotaRequest request = ReserveQuotaRequest.builder()
                .documentId(testDocument.getId())
                .jobKey("job-uuid-102")
                .build();

        assertThatThrownBy(() -> quotaService.reserveQuota(principal, request))
                .isInstanceOf(QuotaExceededException.class)
                .hasMessageContaining("resume_parses");

        assertThat(defaultLedger.getReservedCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("reserveQuota: Idempotency hit reuses active reservation without double-decrementing")
    void testReserveQuota_IdempotentReplay() {
        String key = "parse_doc_501_ver_1";
        ResumeParsingUsageOperationEntity existingOp = ResumeParsingUsageOperationEntity.builder()
                .id(88L)
                .ledger(defaultLedger)
                .user(candidateUser)
                .document(testDocument)
                .idempotencyKey(key)
                .status(ParsingQuotaStatus.RESERVED)
                .quantity(1)
                .build();

        when(operationRepository.findByIdempotencyKey(key)).thenReturn(Optional.of(existingOp));

        ReserveQuotaRequest request = ReserveQuotaRequest.builder()
                .documentId(testDocument.getId())
                .idempotencyKey(key)
                .build();

        ReserveQuotaResponse response = quotaService.reserveQuota(principal, request);

        assertThat(response).isNotNull();
        assertThat(response.isReserved()).isTrue();
        assertThat(response.getOperationId()).isEqualTo(88L);
        assertThat(response.getMessage()).contains("Idempotent reservation reused");
        assertThat(defaultLedger.getReservedCount()).isEqualTo(0); // unchanged
    }

    @Test
    @DisplayName("commitReservation: Transitions RESERVED to CONSUMED and increments consumedCount")
    void testCommitReservation_Success() {
        defaultLedger.setReservedCount(1);
        defaultLedger.setConsumedCount(0);

        ResumeParsingUsageOperationEntity op = ResumeParsingUsageOperationEntity.builder()
                .id(77L)
                .ledger(defaultLedger)
                .user(candidateUser)
                .document(testDocument)
                .jobKey("job-abc")
                .status(ParsingQuotaStatus.RESERVED)
                .quantity(1)
                .build();

        when(operationRepository.findByJobKey("job-abc")).thenReturn(Optional.of(op));

        quotaService.commitReservation("job-abc");

        assertThat(op.getStatus()).isEqualTo(ParsingQuotaStatus.CONSUMED);
        assertThat(op.getConsumedAt()).isNotNull();
        assertThat(defaultLedger.getReservedCount()).isEqualTo(0);
        assertThat(defaultLedger.getConsumedCount()).isEqualTo(1);

        verify(operationRepository).save(op);
        verify(ledgerRepository).save(defaultLedger);
        verify(auditRepository).save(any(ResumeParsingQuotaAuditEventEntity.class));
    }

    @Test
    @DisplayName("releaseReservation: Transitions RESERVED to RELEASED and restores reservedCount")
    void testReleaseReservation_Success() {
        defaultLedger.setReservedCount(1);
        defaultLedger.setConsumedCount(0);

        ResumeParsingUsageOperationEntity op = ResumeParsingUsageOperationEntity.builder()
                .id(77L)
                .ledger(defaultLedger)
                .user(candidateUser)
                .document(testDocument)
                .jobKey("job-failed")
                .status(ParsingQuotaStatus.RESERVED)
                .quantity(1)
                .build();

        when(operationRepository.findByJobKey("job-failed")).thenReturn(Optional.of(op));

        quotaService.releaseReservation("job-failed", "Stage FAILED");

        assertThat(op.getStatus()).isEqualTo(ParsingQuotaStatus.RELEASED);
        assertThat(op.getReleasedAt()).isNotNull();
        assertThat(defaultLedger.getReservedCount()).isEqualTo(0);
        assertThat(defaultLedger.getConsumedCount()).isEqualTo(0);
        assertThat(defaultLedger.getAvailableQuota()).isEqualTo(1); // restored!

        verify(operationRepository).save(op);
        verify(ledgerRepository).save(defaultLedger);
        verify(auditRepository).save(any(ResumeParsingQuotaAuditEventEntity.class));
    }

    @Test
    @DisplayName("getUsageHistory: Returns paginated list of usage operations")
    void testGetUsageHistory() {
        ResumeParsingUsageOperationEntity op = ResumeParsingUsageOperationEntity.builder()
                .id(1L)
                .ledger(defaultLedger)
                .user(candidateUser)
                .document(testDocument)
                .status(ParsingQuotaStatus.CONSUMED)
                .quantity(1)
                .createdAt(LocalDateTime.now())
                .build();

        Pageable pageable = PageRequest.of(0, 10);
        Page<ResumeParsingUsageOperationEntity> page = new PageImpl<>(List.of(op), pageable, 1);

        when(operationRepository.findByUserIdOrderByCreatedAtDesc(eq(candidateUser.getId()), eq(pageable)))
                .thenReturn(page);

        Page<ResumeParsingUsageOperationDto> result = quotaService.getUsageHistory(principal, pageable);

        assertThat(result).isNotNull();
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(1L);
        assertThat(result.getContent().get(0).getStatus()).isEqualTo(ParsingQuotaStatus.CONSUMED);
    }
}
