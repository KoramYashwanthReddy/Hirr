package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.*;
import com.hyrrapp.modules.referral.service.impl.ReferralAttributionServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 16: Referral Attribution Persistence & First-Touch Attribution Service Tests")
class ReferralAttributionServiceTest {

    @Mock
    private ReferralAttributionRepository attributionRepository;

    @Mock
    private ReferralTokenRepository tokenRepository;

    @Mock
    private ReferralCampaignRepository campaignRepository;

    @Mock
    private ReferralSubmissionRepository submissionRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyReferralPolicyRepository policyRepository;

    @Mock
    private ReferralTokenService tokenService;

    @Mock
    private ReferralAuditService auditService;

    @Mock
    private ReferralAuthorizationService authorizationService;

    @Mock
    private ReferralTenantIsolationService tenantIsolationService;

    @Mock
    private ReferralAttributionConflictService conflictService;

    @InjectMocks
    private ReferralAttributionServiceImpl attributionService;

    private ReferralTokenEntity activeToken;
    private ReferralCampaignEntity activeCampaign;
    private User referrerUser;
    private User candidateUser;
    private Authentication candidateAuth;

    @BeforeEach
    void setUp() {
        referrerUser = User.builder()
                .id(100L)
                .name("Alice Referrer")
                .email("alice@company.com")
                .build();

        candidateUser = User.builder()
                .id(200L)
                .name("Charlie Candidate")
                .email("charlie@applicant.com")
                .build();

        activeCampaign = ReferralCampaignEntity.builder()
                .id(10L)
                .companyId(1L)
                .name("Engineering Referral Campaign")
                .status(ReferralCampaignStatus.ACTIVE)
                .build();

        activeToken = ReferralTokenEntity.builder()
                .id(50L)
                .tokenValue("ref_abc123xyz456")
                .companyId(1L)
                .campaignId(10L)
                .jobId(300L)
                .tokenScope(TokenScope.JOB_SPECIFIC)
                .status(TokenStatus.ACTIVE)
                .createdByUserId(100L)
                .expiresAt(LocalDateTime.now().plusDays(30))
                .build();

        UserPrincipal principal = UserPrincipal.create(candidateUser);
        candidateAuth = mock(Authentication.class);
        lenient().when(candidateAuth.isAuthenticated()).thenReturn(true);
        lenient().when(candidateAuth.getPrincipal()).thenReturn(principal);
    }

    @Test
    @DisplayName("Should successfully establish a new first-touch attribution for an eligible candidate")
    void shouldEstablishNewFirstTouchAttribution() {
        when(tokenRepository.findByTokenValue("ref_abc123xyz456")).thenReturn(Optional.of(activeToken));
        when(campaignRepository.findById(10L)).thenReturn(Optional.of(activeCampaign));
        when(userRepository.findById(100L)).thenReturn(Optional.of(referrerUser));
        when(attributionRepository.findFirstByCompanyIdAndJobIdAndCandidateUserIdAndStatusInOrderByFirstInteractionAtAsc(
                eq(1L), eq(300L), eq(200L), anyCollection())).thenReturn(Optional.empty());

        ReferralAttributionEntity savedEntity = ReferralAttributionEntity.builder()
                .id(1L)
                .companyId(1L)
                .campaignId(10L)
                .jobId(300L)
                .tokenId(50L)
                .referrerUserId(100L)
                .candidateUserId(200L)
                .candidateEmail("charlie@applicant.com")
                .attributionScope(AttributionScope.JOB_SPECIFIC)
                .attributionSource(AttributionSource.REFERRAL_LINK_CLICK)
                .status(AttributionStatus.ATTRIBUTED)
                .firstInteractionAt(LocalDateTime.now())
                .attributedAt(LocalDateTime.now())
                .build();

        when(attributionRepository.saveAndFlush(any(ReferralAttributionEntity.class))).thenReturn(savedEntity);

        EstablishAttributionRequest request = EstablishAttributionRequest.builder()
                .referralToken("ref_abc123xyz456")
                .build();

        AttributionEstablishmentResultDto result = attributionService.establishAttribution(candidateAuth, request);

        assertThat(result.getOutcome()).isEqualTo(AttributionOutcome.NEWLY_ESTABLISHED);
        assertThat(result.getAttribution()).isNotNull();
        assertThat(result.getAttribution().getId()).isEqualTo(1L);
        assertThat(result.getAttribution().getReferrerUserId()).isEqualTo(100L);
        assertThat(result.getAttribution().getCandidateUserId()).isEqualTo(200L);
        verify(attributionRepository).saveAndFlush(any(ReferralAttributionEntity.class));
    }

    @Test
    @DisplayName("Should preserve existing attribution when same referrer link is clicked again")
    void shouldPreserveExistingAttributionOnRepeatedVisitSameReferrer() {
        when(tokenRepository.findByTokenValue("ref_abc123xyz456")).thenReturn(Optional.of(activeToken));
        when(campaignRepository.findById(10L)).thenReturn(Optional.of(activeCampaign));
        when(userRepository.findById(100L)).thenReturn(Optional.of(referrerUser));

        ReferralAttributionEntity existing = ReferralAttributionEntity.builder()
                .id(1L)
                .companyId(1L)
                .campaignId(10L)
                .jobId(300L)
                .tokenId(50L)
                .referrerUserId(100L)
                .candidateUserId(200L)
                .attributionScope(AttributionScope.JOB_SPECIFIC)
                .status(AttributionStatus.ATTRIBUTED)
                .firstInteractionAt(LocalDateTime.now().minusDays(2))
                .build();

        when(attributionRepository.findFirstByCompanyIdAndJobIdAndCandidateUserIdAndStatusInOrderByFirstInteractionAtAsc(
                eq(1L), eq(300L), eq(200L), anyCollection())).thenReturn(Optional.of(existing));

        EstablishAttributionRequest request = EstablishAttributionRequest.builder()
                .referralToken("ref_abc123xyz456")
                .build();

        AttributionEstablishmentResultDto result = attributionService.establishAttribution(candidateAuth, request);

        assertThat(result.getOutcome()).isEqualTo(AttributionOutcome.EXISTING_PRESERVED);
        assertThat(result.getAttribution().getId()).isEqualTo(1L);
        verify(attributionRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Should strictly enforce first-touch invariant and block competing referrer from overwriting original attribution")
    void shouldEnforceFirstTouchInvariantWhenCompetingReferrerArrives() {
        // Competing token from Bob (user 999)
        ReferralTokenEntity competingToken = ReferralTokenEntity.builder()
                .id(60L)
                .tokenValue("ref_competing_bob_999")
                .companyId(1L)
                .campaignId(10L)
                .jobId(300L)
                .tokenScope(TokenScope.JOB_SPECIFIC)
                .status(TokenStatus.ACTIVE)
                .createdByUserId(999L)
                .expiresAt(LocalDateTime.now().plusDays(30))
                .build();

        User competingReferrer = User.builder().id(999L).name("Bob Competing").email("bob@company.com").build();

        when(tokenRepository.findByTokenValue("ref_competing_bob_999")).thenReturn(Optional.of(competingToken));
        when(campaignRepository.findById(10L)).thenReturn(Optional.of(activeCampaign));
        when(userRepository.findById(999L)).thenReturn(Optional.of(competingReferrer));

        // Existing attribution already belongs to Alice (user 100)
        ReferralAttributionEntity originalAttribution = ReferralAttributionEntity.builder()
                .id(1L)
                .companyId(1L)
                .campaignId(10L)
                .jobId(300L)
                .tokenId(50L)
                .referrerUserId(100L)
                .candidateUserId(200L)
                .attributionScope(AttributionScope.JOB_SPECIFIC)
                .status(AttributionStatus.ATTRIBUTED)
                .firstInteractionAt(LocalDateTime.now().minusDays(5))
                .build();

        when(attributionRepository.findFirstByCompanyIdAndJobIdAndCandidateUserIdAndStatusInOrderByFirstInteractionAtAsc(
                eq(1L), eq(300L), eq(200L), anyCollection())).thenReturn(Optional.of(originalAttribution));

        EstablishAttributionRequest request = EstablishAttributionRequest.builder()
                .referralToken("ref_competing_bob_999")
                .build();

        AttributionEstablishmentResultDto result = attributionService.establishAttribution(candidateAuth, request);

        assertThat(result.getOutcome()).isEqualTo(AttributionOutcome.CONFLICT_DETECTED);
        assertThat(result.getPreservedOriginalReferrerId()).isEqualTo(100L);
        assertThat(result.getAttribution().getReferrerUserId()).isEqualTo(100L);
        verify(attributionRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Should reject self-referral when candidate user ID equals referrer user ID")
    void shouldEnforceAntiSelfReferralByUserId() {
        when(tokenRepository.findByTokenValue("ref_abc123xyz456")).thenReturn(Optional.of(activeToken));
        when(campaignRepository.findById(10L)).thenReturn(Optional.of(activeCampaign));

        // Candidate auth is Referrer Alice herself (user 100)
        UserPrincipal referrerPrincipal = UserPrincipal.create(referrerUser);
        Authentication referrerAuth = mock(Authentication.class);
        when(referrerAuth.isAuthenticated()).thenReturn(true);
        when(referrerAuth.getPrincipal()).thenReturn(referrerPrincipal);

        EstablishAttributionRequest request = EstablishAttributionRequest.builder()
                .referralToken("ref_abc123xyz456")
                .build();

        AttributionEstablishmentResultDto result = attributionService.establishAttribution(referrerAuth, request);

        assertThat(result.getOutcome()).isEqualTo(AttributionOutcome.INELIGIBLE_REJECTED);
        assertThat(result.getMessage()).containsIgnoringCase("anti-self-referral");
        verify(attributionRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Should reject self-referral when candidate email matches referrer account email")
    void shouldEnforceAntiSelfReferralByEmail() {
        when(tokenRepository.findByTokenValue("ref_abc123xyz456")).thenReturn(Optional.of(activeToken));
        when(campaignRepository.findById(10L)).thenReturn(Optional.of(activeCampaign));
        when(userRepository.findById(100L)).thenReturn(Optional.of(referrerUser));

        EstablishAttributionRequest request = EstablishAttributionRequest.builder()
                .referralToken("ref_abc123xyz456")
                .candidateEmail("alice@company.com") // Same email as referrer Alice
                .build();

        AttributionEstablishmentResultDto result = attributionService.establishAttribution(null, request);

        assertThat(result.getOutcome()).isEqualTo(AttributionOutcome.INELIGIBLE_REJECTED);
        assertThat(result.getMessage()).containsIgnoringCase("anti-self-referral");
        verify(attributionRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Should reject expired referral tokens")
    void shouldRejectExpiredToken() {
        ReferralTokenEntity expiredToken = activeToken.toBuilder()
                .status(TokenStatus.EXPIRED)
                .expiresAt(LocalDateTime.now().minusDays(1))
                .build();

        when(tokenRepository.findByTokenValue("ref_abc123xyz456")).thenReturn(Optional.of(expiredToken));

        EstablishAttributionRequest request = EstablishAttributionRequest.builder()
                .referralToken("ref_abc123xyz456")
                .build();

        AttributionEstablishmentResultDto result = attributionService.establishAttribution(candidateAuth, request);

        assertThat(result.getOutcome()).isEqualTo(AttributionOutcome.INELIGIBLE_REJECTED);
        assertThat(result.getMessage()).containsIgnoringCase("not active");
    }

    @Test
    @DisplayName("Should reject revoked referral tokens")
    void shouldRejectRevokedToken() {
        ReferralTokenEntity revokedToken = activeToken.toBuilder()
                .status(TokenStatus.REVOKED)
                .revokedAt(LocalDateTime.now())
                .build();

        when(tokenRepository.findByTokenValue("ref_abc123xyz456")).thenReturn(Optional.of(revokedToken));

        EstablishAttributionRequest request = EstablishAttributionRequest.builder()
                .referralToken("ref_abc123xyz456")
                .build();

        AttributionEstablishmentResultDto result = attributionService.establishAttribution(candidateAuth, request);

        assertThat(result.getOutcome()).isEqualTo(AttributionOutcome.INELIGIBLE_REJECTED);
        assertThat(result.getMessage()).containsIgnoringCase("not active");
    }

    @Test
    @DisplayName("Should reject inactive referral campaign")
    void shouldRejectInactiveCampaign() {
        ReferralCampaignEntity draftCampaign = ReferralCampaignEntity.builder()
                .id(10L)
                .companyId(1L)
                .name("Engineering Referral Campaign")
                .status(ReferralCampaignStatus.DRAFT)
                .build();

        when(tokenRepository.findByTokenValue("ref_abc123xyz456")).thenReturn(Optional.of(activeToken));
        when(campaignRepository.findById(10L)).thenReturn(Optional.of(draftCampaign));

        EstablishAttributionRequest request = EstablishAttributionRequest.builder()
                .referralToken("ref_abc123xyz456")
                .build();

        AttributionEstablishmentResultDto result = attributionService.establishAttribution(candidateAuth, request);

        assertThat(result.getOutcome()).isEqualTo(AttributionOutcome.INELIGIBLE_REJECTED);
        assertThat(result.getMessage()).containsIgnoringCase("campaign is not active");
    }

    @Test
    @DisplayName("Should associate established attribution with submitted job application")
    void shouldAssociateApplicationSuccessfully() {
        ReferralAttributionEntity existing = ReferralAttributionEntity.builder()
                .id(1L)
                .companyId(1L)
                .campaignId(10L)
                .jobId(300L)
                .tokenId(50L)
                .referrerUserId(100L)
                .candidateUserId(200L)
                .attributionScope(AttributionScope.JOB_SPECIFIC)
                .status(AttributionStatus.ATTRIBUTED)
                .firstInteractionAt(LocalDateTime.now().minusDays(3))
                .attributionWindowDays(90)
                .build();

        when(attributionRepository.findByJobApplicationId(9001L)).thenReturn(Optional.empty());
        when(attributionRepository.findFirstByCompanyIdAndJobIdAndCandidateUserIdAndStatusInOrderByFirstInteractionAtAsc(
                eq(1L), eq(300L), eq(200L), anyCollection())).thenReturn(Optional.of(existing));
        when(attributionRepository.saveAndFlush(any(ReferralAttributionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ReferralAttributionDto dto = attributionService.associateApplication(200L, 1L, 300L, 9001L, null);

        assertThat(dto).isNotNull();
        assertThat(dto.getJobApplicationId()).isEqualTo(9001L);
        assertThat(dto.isApplicationAssociated()).isTrue();
        verify(attributionRepository).saveAndFlush(existing);
    }

    @Test
    @DisplayName("Should mark attribution expired if application is submitted after attribution window elapsed")
    void shouldMarkAttributionExpiredIfApplicationSubmittedOutsideWindow() {
        ReferralAttributionEntity staleAttribution = ReferralAttributionEntity.builder()
                .id(1L)
                .companyId(1L)
                .campaignId(10L)
                .jobId(300L)
                .tokenId(50L)
                .referrerUserId(100L)
                .candidateUserId(200L)
                .attributionScope(AttributionScope.JOB_SPECIFIC)
                .status(AttributionStatus.ATTRIBUTED)
                .firstInteractionAt(LocalDateTime.now().minusDays(95)) // 95 days ago
                .attributionWindowDays(90) // 90 day window
                .build();

        when(attributionRepository.findByJobApplicationId(9002L)).thenReturn(Optional.empty());
        when(attributionRepository.findFirstByCompanyIdAndJobIdAndCandidateUserIdAndStatusInOrderByFirstInteractionAtAsc(
                eq(1L), eq(300L), eq(200L), anyCollection())).thenReturn(Optional.of(staleAttribution));
        when(attributionRepository.saveAndFlush(any(ReferralAttributionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ReferralAttributionDto dto = attributionService.associateApplication(200L, 1L, 300L, 9002L, null);

        assertThat(dto).isNotNull();
        assertThat(dto.getStatus()).isEqualTo(AttributionStatus.EXPIRED);
        assertThat(dto.getJobApplicationId()).isNull();
    }

    @Test
    @DisplayName("Should return cached attribution result when idempotency key is re-sent")
    void shouldReturnCachedResultForIdempotentRequest() {
        when(tokenRepository.findByTokenValue("ref_abc123xyz456")).thenReturn(Optional.of(activeToken));
        when(campaignRepository.findById(10L)).thenReturn(Optional.of(activeCampaign));
        when(userRepository.findById(100L)).thenReturn(Optional.of(referrerUser));

        ReferralAttributionEntity cached = ReferralAttributionEntity.builder()
                .id(99L)
                .companyId(1L)
                .campaignId(10L)
                .jobId(300L)
                .tokenId(50L)
                .referrerUserId(100L)
                .candidateUserId(200L)
                .idempotencyKey("idem-unique-key-123")
                .status(AttributionStatus.ATTRIBUTED)
                .firstInteractionAt(LocalDateTime.now().minusHours(1))
                .build();

        when(attributionRepository.findByCompanyIdAndIdempotencyKey(1L, "idem-unique-key-123")).thenReturn(Optional.of(cached));

        EstablishAttributionRequest request = EstablishAttributionRequest.builder()
                .referralToken("ref_abc123xyz456")
                .idempotencyKey("idem-unique-key-123")
                .build();

        AttributionEstablishmentResultDto result = attributionService.establishAttribution(candidateAuth, request);

        assertThat(result.getOutcome()).isEqualTo(AttributionOutcome.EXISTING_PRESERVED);
        assertThat(result.getMessage()).containsIgnoringCase("idempotent");
        assertThat(result.getAttribution().getId()).isEqualTo(99L);
        verify(attributionRepository, never()).saveAndFlush(any());
    }
}
