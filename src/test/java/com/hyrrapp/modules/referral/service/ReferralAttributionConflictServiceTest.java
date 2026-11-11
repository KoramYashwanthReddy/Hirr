package com.hyrrapp.modules.referral.service;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralAttributionConflictEntity;
import com.hyrrapp.modules.referral.entity.ReferralAttributionEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralTokenEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.*;
import com.hyrrapp.modules.referral.service.impl.ReferralAttributionConflictServiceImpl;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 17: Referral Attribution Conflict & Multi-Click Engine Service Tests")
class ReferralAttributionConflictServiceTest {

    @Mock
    private ReferralAttributionConflictRepository conflictRepository;

    @Mock
    private ReferralInteractionRepository interactionRepository;

    @Mock
    private ReferralAttributionRepository attributionRepository;

    @Mock
    private ReferralTokenRepository tokenRepository;

    @Mock
    private ReferralCampaignRepository campaignRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ReferralAuditService auditService;

    @Mock
    private ReferralAuthorizationService authorizationService;

    @Mock
    private ReferralTenantIsolationService tenantIsolationService;

    @InjectMocks
    private ReferralAttributionConflictServiceImpl conflictService;

    private Authentication adminAuth;
    private User referrerA;
    private User referrerB;
    private User candidateUser;
    private ReferralCampaignEntity activeCampaign;
    private ReferralAttributionEntity activeAttribution;
    private ReferralAttributionConflictEntity pendingConflict;

    @BeforeEach
    void setUp() {
        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@company.com")
                .role(Role.COMPANY_ADMIN)
                .authorities(Collections.emptyList())
                .build();
        adminAuth = new UsernamePasswordAuthenticationToken(adminPrincipal, null, adminPrincipal.getAuthorities());

        referrerA = User.builder().id(100L).name("Referrer Alice").email("alice@test.com").build();
        referrerB = User.builder().id(200L).name("Referrer Bob").email("bob@test.com").build();
        candidateUser = User.builder().id(300L).name("Candidate Charlie").email("charlie@test.com").build();

        activeCampaign = ReferralCampaignEntity.builder()
                .id(10L)
                .companyId(1L)
                .name("Tech Hiring 2026")
                .status(ReferralCampaignStatus.ACTIVE)
                .build();

        activeAttribution = ReferralAttributionEntity.builder()
                .id(50L)
                .companyId(1L)
                .campaignId(10L)
                .jobId(500L)
                .tokenId(1001L)
                .referrerUserId(100L)
                .candidateUserId(300L)
                .candidateEmail("charlie@test.com")
                .attributionScope(AttributionScope.JOB_SPECIFIC)
                .attributionSource(AttributionSource.REFERRAL_LINK_CLICK)
                .status(AttributionStatus.ATTRIBUTED)
                .firstInteractionAt(LocalDateTime.now().minusDays(5))
                .attributedAt(LocalDateTime.now().minusDays(5))
                .version(0L)
                .build();

        pendingConflict = ReferralAttributionConflictEntity.builder()
                .id(900L)
                .companyId(1L)
                .attributionId(50L)
                .campaignId(10L)
                .jobId(500L)
                .candidateUserId(300L)
                .candidateEmail("charlie@test.com")
                .existingReferrerUserId(100L)
                .competingReferrerUserId(200L)
                .competingTokenId(2002L)
                .conflictClassification(ConflictClassification.COMPETING_REFERRER)
                .status(ConflictStatus.PENDING_REVIEW)
                .resolutionDecision(ConflictResolutionDecision.PRESERVE_EXISTING)
                .version(0L)
                .createdAt(LocalDateTime.now().minusDays(1))
                .updatedAt(LocalDateTime.now().minusDays(1))
                .build();
    }

    @Test
    @DisplayName("getCompanyConflicts should return paged conflicts within tenant scope")
    void shouldGetCompanyConflictsWithTenantIsolation() {
        when(conflictRepository.searchConflicts(eq(1L), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(pendingConflict)));
        when(userRepository.findById(100L)).thenReturn(Optional.of(referrerA));
        when(userRepository.findById(200L)).thenReturn(Optional.of(referrerB));
        when(campaignRepository.findById(10L)).thenReturn(Optional.of(activeCampaign));

        Page<AttributionConflictDto> result = conflictService.getCompanyConflicts(
                adminAuth, 1L, null, null, null, null, PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        AttributionConflictDto dto = result.getContent().get(0);
        assertThat(dto.getId()).isEqualTo(900L);
        assertThat(dto.getConflictClassification()).isEqualTo(ConflictClassification.COMPETING_REFERRER);
        assertThat(dto.getExistingReferrerUserId()).isEqualTo(100L);
        assertThat(dto.getCompetingReferrerUserId()).isEqualTo(200L);
        verify(tenantIsolationService).resolveTrustedTenantContext(adminAuth, 1L);
    }

    @Test
    @DisplayName("getConflictById should return conflict detail when owned by company")
    void shouldGetConflictByIdSuccessfully() {
        when(conflictRepository.findById(900L)).thenReturn(Optional.of(pendingConflict));
        when(userRepository.findById(100L)).thenReturn(Optional.of(referrerA));
        when(userRepository.findById(200L)).thenReturn(Optional.of(referrerB));
        when(campaignRepository.findById(10L)).thenReturn(Optional.of(activeCampaign));

        AttributionConflictDto dto = conflictService.getConflictById(adminAuth, 1L, 900L);

        assertThat(dto).isNotNull();
        assertThat(dto.getId()).isEqualTo(900L);
        assertThat(dto.getCompanyId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("getConflictById should throw ReferralAccessDeniedException on cross-tenant access")
    void shouldThrowAccessDeniedWhenConflictDoesNotBelongToCompany() {
        when(conflictRepository.findById(900L)).thenReturn(Optional.of(pendingConflict));

        assertThatThrownBy(() -> conflictService.getConflictById(adminAuth, 999L, 900L))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("Cross-tenant access violation");
    }

    @Test
    @DisplayName("resolveConflict with PRESERVE_EXISTING should uphold first-touch referrer and resolve conflict")
    void shouldResolveConflictByPreservingExistingReferrer() {
        when(authorizationService.hasCompanyPermission(eq(adminAuth), eq(ReferralPermission.REFERRAL_CAMPAIGN_MANAGE), eq(1L)))
                .thenReturn(true);
        when(conflictRepository.findById(900L)).thenReturn(Optional.of(pendingConflict));
        when(attributionRepository.findById(50L)).thenReturn(Optional.of(activeAttribution));
        when(conflictRepository.saveAndFlush(any(ReferralAttributionConflictEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ResolveAttributionConflictRequest request = ResolveAttributionConflictRequest.builder()
                .decision(ConflictResolutionDecision.PRESERVE_EXISTING)
                .reasonCode("FIRST_TOUCH_VERIFIED")
                .justification("First touch interaction verified; original referrer Alice maintained")
                .expectedVersion(0L)
                .build();

        AttributionConflictResolutionResultDto result = conflictService.resolveConflict(adminAuth, 1L, 900L, request);

        assertThat(result.getStatus()).isEqualTo(ConflictStatus.RESOLVED);
        assertThat(result.getDecision()).isEqualTo(ConflictResolutionDecision.PRESERVE_EXISTING);
        assertThat(activeAttribution.getReferrerUserId()).isEqualTo(100L); // Untouched
        verify(attributionRepository, never()).saveAndFlush(any());
        verify(auditService).recordEvent(any(), eq(ReferralAuditEventType.REFERRAL_ATTRIBUTION_CONFLICT_RESOLVED),
                anyString(), anyLong(), any(), anyLong(), anyLong(), any(), anyString(), anyMap(), anyMap(), anyString(), any(), anyString(), anyMap());
    }

    @Test
    @DisplayName("resolveConflict with REASSIGN_TO_COMPETING should reassign attribution and record correction audit")
    void shouldResolveConflictByReassigningToCompetingReferrer() {
        when(authorizationService.hasCompanyPermission(eq(adminAuth), eq(ReferralPermission.REFERRAL_CAMPAIGN_MANAGE), eq(1L)))
                .thenReturn(true);
        when(conflictRepository.findById(900L)).thenReturn(Optional.of(pendingConflict));
        when(attributionRepository.findById(50L)).thenReturn(Optional.of(activeAttribution));
        when(attributionRepository.saveAndFlush(any(ReferralAttributionEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(conflictRepository.saveAndFlush(any(ReferralAttributionConflictEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ResolveAttributionConflictRequest request = ResolveAttributionConflictRequest.builder()
                .decision(ConflictResolutionDecision.REASSIGN_TO_COMPETING)
                .reasonCode("MANUAL_ARBITRATION")
                .justification("Candidate confirmed Referrer Bob originated the introduction")
                .expectedVersion(0L)
                .build();

        AttributionConflictResolutionResultDto result = conflictService.resolveConflict(adminAuth, 1L, 900L, request);

        assertThat(result.getStatus()).isEqualTo(ConflictStatus.RESOLVED);
        assertThat(result.getDecision()).isEqualTo(ConflictResolutionDecision.REASSIGN_TO_COMPETING);
        assertThat(activeAttribution.getReferrerUserId()).isEqualTo(200L); // Reassigned to Bob!
        assertThat(activeAttribution.getAttributionSource()).isEqualTo(AttributionSource.MANUAL_CORRECTION);
        verify(attributionRepository).saveAndFlush(activeAttribution);
        verify(auditService).recordEvent(any(), eq(ReferralAuditEventType.REFERRAL_ATTRIBUTION_CORRECTED),
                anyString(), anyLong(), any(), anyLong(), anyLong(), any(), anyString(), anyMap(), anyMap(), anyString(), any(), anyString(), anyMap());
    }

    @Test
    @DisplayName("resolveConflict with REASSIGN_TO_COMPETING should reject anti-self-referral")
    void shouldRejectReassignmentIfCompetingReferrerIsCandidateAntiSelfReferral() {
        when(authorizationService.hasCompanyPermission(eq(adminAuth), eq(ReferralPermission.REFERRAL_CAMPAIGN_MANAGE), eq(1L)))
                .thenReturn(true);
        pendingConflict.setCompetingReferrerUserId(300L); // Same as candidateUserId!
        when(conflictRepository.findById(900L)).thenReturn(Optional.of(pendingConflict));
        when(attributionRepository.findById(50L)).thenReturn(Optional.of(activeAttribution));

        ResolveAttributionConflictRequest request = ResolveAttributionConflictRequest.builder()
                .decision(ConflictResolutionDecision.REASSIGN_TO_COMPETING)
                .reasonCode("ILLEGAL_REASSIGNMENT")
                .justification("Testing self referral")
                .expectedVersion(0L)
                .build();

        assertThatThrownBy(() -> conflictService.resolveConflict(adminAuth, 1L, 900L, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Anti-self-referral violation");
    }

    @Test
    @DisplayName("resolveConflict should throw IllegalStateException on optimistic version mismatch")
    void shouldThrowOptimisticLockExceptionWhenConflictVersionMismatches() {
        when(authorizationService.hasCompanyPermission(eq(adminAuth), eq(ReferralPermission.REFERRAL_CAMPAIGN_MANAGE), eq(1L)))
                .thenReturn(true);
        when(conflictRepository.findById(900L)).thenReturn(Optional.of(pendingConflict));

        ResolveAttributionConflictRequest request = ResolveAttributionConflictRequest.builder()
                .decision(ConflictResolutionDecision.PRESERVE_EXISTING)
                .reasonCode("TEST")
                .justification("Concurrent resolution attempt")
                .expectedVersion(99L) // Mismatched!
                .build();

        assertThatThrownBy(() -> conflictService.resolveConflict(adminAuth, 1L, 900L, request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Conflict version mismatch");
    }

    @Test
    @DisplayName("resolveConflict should be idempotent when resolved with identical decision")
    void shouldReturnIdempotentResultWhenResolvingAlreadyResolvedConflictWithSameDecision() {
        when(authorizationService.hasCompanyPermission(eq(adminAuth), eq(ReferralPermission.REFERRAL_CAMPAIGN_MANAGE), eq(1L)))
                .thenReturn(true);
        pendingConflict.setStatus(ConflictStatus.RESOLVED);
        pendingConflict.setResolutionDecision(ConflictResolutionDecision.PRESERVE_EXISTING);
        pendingConflict.setResolutionReasonCode("FIRST_TOUCH_VERIFIED");
        when(conflictRepository.findById(900L)).thenReturn(Optional.of(pendingConflict));

        ResolveAttributionConflictRequest request = ResolveAttributionConflictRequest.builder()
                .decision(ConflictResolutionDecision.PRESERVE_EXISTING)
                .reasonCode("FIRST_TOUCH_VERIFIED")
                .justification("Duplicate submission")
                .expectedVersion(0L)
                .build();

        AttributionConflictResolutionResultDto result = conflictService.resolveConflict(adminAuth, 1L, 900L, request);

        assertThat(result.getMessage()).contains("already resolved");
        assertThat(result.getStatus()).isEqualTo(ConflictStatus.RESOLVED);
        verify(conflictRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("resolveConflict should dismiss invalid conflict with DISMISSED status")
    void shouldDismissInvalidConflict() {
        when(authorizationService.hasCompanyPermission(eq(adminAuth), eq(ReferralPermission.REFERRAL_CAMPAIGN_MANAGE), eq(1L)))
                .thenReturn(true);
        when(conflictRepository.findById(900L)).thenReturn(Optional.of(pendingConflict));
        when(attributionRepository.findById(50L)).thenReturn(Optional.of(activeAttribution));
        when(conflictRepository.saveAndFlush(any(ReferralAttributionConflictEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ResolveAttributionConflictRequest request = ResolveAttributionConflictRequest.builder()
                .decision(ConflictResolutionDecision.DISMISS_INVALID)
                .reasonCode("SPAM_DISMISSED")
                .justification("Spurious claim by unknown party")
                .expectedVersion(0L)
                .build();

        AttributionConflictResolutionResultDto result = conflictService.resolveConflict(adminAuth, 1L, 900L, request);

        assertThat(result.getStatus()).isEqualTo(ConflictStatus.DISMISSED);
        assertThat(result.getDecision()).isEqualTo(ConflictResolutionDecision.DISMISS_INVALID);
    }

    @Test
    @DisplayName("correctAttribution should apply direct authorized administrative correction and persist record")
    void shouldCorrectAttributionDirectlyWithAuthorizedReasonAndAudit() {
        when(authorizationService.hasCompanyPermission(eq(adminAuth), eq(ReferralPermission.REFERRAL_CAMPAIGN_MANAGE), eq(1L)))
                .thenReturn(true);
        when(attributionRepository.findById(50L)).thenReturn(Optional.of(activeAttribution));
        when(userRepository.findById(200L)).thenReturn(Optional.of(referrerB));
        when(attributionRepository.saveAndFlush(any(ReferralAttributionEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(campaignRepository.findById(10L)).thenReturn(Optional.of(activeCampaign));

        AttributionCorrectionRequest request = AttributionCorrectionRequest.builder()
                .newReferrerUserId(200L)
                .reasonCode("EXECUTIVE_CORRECTION")
                .justification("Hiring manager verified candidate sourcing agreement")
                .expectedVersion(0L)
                .build();

        ReferralAttributionDto result = conflictService.correctAttribution(adminAuth, 1L, 50L, request);

        assertThat(result.getReferrerUserId()).isEqualTo(200L);
        assertThat(result.getAttributionSource()).isEqualTo(AttributionSource.MANUAL_CORRECTION);
        verify(conflictRepository).saveAndFlush(any(ReferralAttributionConflictEntity.class));
        verify(auditService).recordEvent(any(), eq(ReferralAuditEventType.REFERRAL_ATTRIBUTION_CORRECTED),
                anyString(), anyLong(), any(), anyLong(), anyLong(), any(), anyString(), anyMap(), anyMap(), anyString(), any(), anyString(), anyMap());
    }

    @Test
    @DisplayName("correctAttribution should reject anti-self-referral candidate identity")
    void shouldThrowExceptionWhenCorrectingAttributionToCandidateSelfReferral() {
        when(authorizationService.hasCompanyPermission(eq(adminAuth), eq(ReferralPermission.REFERRAL_CAMPAIGN_MANAGE), eq(1L)))
                .thenReturn(true);
        when(attributionRepository.findById(50L)).thenReturn(Optional.of(activeAttribution));

        AttributionCorrectionRequest request = AttributionCorrectionRequest.builder()
                .newReferrerUserId(300L) // Candidate ID
                .reasonCode("INVALID")
                .justification("Self referral attempt")
                .expectedVersion(0L)
                .build();

        assertThatThrownBy(() -> conflictService.correctAttribution(adminAuth, 1L, 50L, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Anti-self-referral violation");
    }
}

