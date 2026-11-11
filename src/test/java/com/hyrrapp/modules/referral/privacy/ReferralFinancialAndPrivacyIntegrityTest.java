package com.hyrrapp.modules.referral.privacy;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.referral.consent.repository.ReferralCandidateConsentRepository;
import com.hyrrapp.modules.referral.consent.repository.ReferralVerificationEvidenceRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.notification.repository.ReferralNotificationLogRepository;
import com.hyrrapp.modules.referral.privacy.dto.ReferralPrivacyRequestDto;
import com.hyrrapp.modules.referral.privacy.dto.SubmitReferralPrivacyRequest;
import com.hyrrapp.modules.referral.privacy.entity.ReferralPrivacyRequestEntity;
import com.hyrrapp.modules.referral.privacy.enums.ReferralPrivacyRequestStatus;
import com.hyrrapp.modules.referral.privacy.enums.ReferralPrivacyRequestType;
import com.hyrrapp.modules.referral.privacy.repository.ReferralDataLifecycleLogRepository;
import com.hyrrapp.modules.referral.privacy.repository.ReferralLegalHoldRepository;
import com.hyrrapp.modules.referral.privacy.repository.ReferralPrivacyRequestRepository;
import com.hyrrapp.modules.referral.privacy.repository.ReferralRetentionPolicyRepository;
import com.hyrrapp.modules.referral.privacy.service.impl.ReferralPrivacyServiceImpl;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 95: Financial & Privacy Integrity Tests")
class ReferralFinancialAndPrivacyIntegrityTest {

    @Mock
    private ReferralRetentionPolicyRepository retentionPolicyRepository;
    @Mock
    private ReferralLegalHoldRepository legalHoldRepository;
    @Mock
    private ReferralPrivacyRequestRepository privacyRequestRepository;
    @Mock
    private ReferralDataLifecycleLogRepository lifecycleLogRepository;
    @Mock
    private ReferralSubmissionRepository submissionRepository;
    @Mock
    private ReferralVerificationEvidenceRepository evidenceRepository;
    @Mock
    private ReferralCandidateConsentRepository consentRepository;
    @Mock
    private ReferralNotificationLogRepository notificationLogRepository;
    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    @Mock
    private UserRepository userRepository;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private ReferralPrivacyServiceImpl privacyService;

    private User candidateUser;

    @BeforeEach
    void setUp() {
        candidateUser = User.builder()
                .id(500L)
                .email("privacy.test@candidate.com")
                .firstName("John")
                .lastName("Doe")
                .build();
    }

    @Test
    @DisplayName("Financial Ledger Invariant: candidate erasure NEVER deletes or modifies ledger transactions")
    void erasureNeverTouchesFinancialLedgerTransactions() {
        when(authentication.getName()).thenReturn("privacy.test@candidate.com");
        when(userRepository.findByEmail("privacy.test@candidate.com")).thenReturn(Optional.of(candidateUser));
        when(legalHoldRepository.existsActiveHold(any(), any())).thenReturn(false);

        // Candidate has 10 ledger transactions in the financial ledger
        when(ledgerTransactionRepository.countByOwnerUserId(500L)).thenReturn(10L);

        ReferralSubmissionEntity sub = ReferralSubmissionEntity.builder()
                .id(888L)
                .candidateUserId(500L)
                .candidateFirstName("John")
                .candidateLastName("Doe")
                .candidateEmail("privacy.test@candidate.com")
                .build();
        when(submissionRepository.findByCandidateUserId(500L)).thenReturn(List.of(sub));

        when(privacyRequestRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SubmitReferralPrivacyRequest request = SubmitReferralPrivacyRequest.builder()
                .requestType(ReferralPrivacyRequestType.CANDIDATE_ERASURE)
                .reason("Complete GDPR Right to be Forgotten")
                .build();

        ReferralPrivacyRequestDto result = privacyService.submitPrivacyRequest(request, authentication);

        assertThat(result.getStatus()).isEqualTo(ReferralPrivacyRequestStatus.COMPLETED);

        // Verify ledger transactions were counted for integrity check, but NO delete calls were invoked
        verify(ledgerTransactionRepository).countByOwnerUserId(500L);
        verifyNoMoreInteractions(ledgerTransactionRepository);
    }

    @Test
    @DisplayName("Tenant Isolation: company-scoped erasure only touches submissions for specified company")
    void companyScopedErasureEnforcesTenantIsolation() {
        when(authentication.getName()).thenReturn("privacy.test@candidate.com");
        when(userRepository.findByEmail("privacy.test@candidate.com")).thenReturn(Optional.of(candidateUser));
        when(legalHoldRepository.existsActiveHold(any(), any())).thenReturn(false);

        Long tenantCompanyA = 42L;

        ReferralSubmissionEntity subCompanyA = ReferralSubmissionEntity.builder()
                .id(1001L)
                .candidateUserId(500L)
                .companyId(tenantCompanyA)
                .candidateFirstName("John")
                .candidateLastName("Doe")
                .candidateEmail("privacy.test@candidate.com")
                .build();

        // When companyId is provided, query by candidateUserId AND companyId
        when(submissionRepository.findByCandidateUserIdAndCompanyId(500L, tenantCompanyA))
                .thenReturn(List.of(subCompanyA));
        when(privacyRequestRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SubmitReferralPrivacyRequest request = SubmitReferralPrivacyRequest.builder()
                .requestType(ReferralPrivacyRequestType.CANDIDATE_ERASURE)
                .companyId(tenantCompanyA)
                .reason("Erasure from Company 42 only")
                .build();

        ReferralPrivacyRequestDto result = privacyService.submitPrivacyRequest(request, authentication);

        assertThat(result.getStatus()).isEqualTo(ReferralPrivacyRequestStatus.COMPLETED);
        assertThat(subCompanyA.getCandidateFirstName()).isEqualTo("[ANONYMIZED]");
        assertThat(subCompanyA.getCandidateLastName()).isEqualTo("[CANDIDATE]");

        // Verify findByCandidateUserId (all companies) was NOT invoked
        verify(submissionRepository, never()).findByCandidateUserId(500L);
        verify(submissionRepository).findByCandidateUserIdAndCompanyId(500L, tenantCompanyA);
    }

    @Test
    @DisplayName("Access Isolation: SuperAdmin can view any candidate's requests, normal user cannot")
    void accessIsolationBetweenUsersAndSuperAdmin() {
        // 1. Normal user viewing another user's requests -> Denied
        when(authentication.getName()).thenReturn("other.user@candidate.com");
        User otherUser = User.builder().id(999L).email("other.user@candidate.com").build();
        when(userRepository.findByEmail("other.user@candidate.com")).thenReturn(Optional.of(otherUser));
        doReturn(Collections.emptyList()).when(authentication).getAuthorities();

        assertThatThrownBy(() -> privacyService.getCandidatePrivacyRequests(500L, authentication, PageRequest.of(0, 10)))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Cannot inspect privacy requests of another user");

        // 2. SuperAdmin viewing candidate's requests -> Allowed
        when(authentication.getName()).thenReturn("superadmin@hyrrapp.internal");
        User admin = User.builder().id(1L).email("superadmin@hyrrapp.internal").build();
        when(userRepository.findByEmail("superadmin@hyrrapp.internal")).thenReturn(Optional.of(admin));
        doReturn(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))).when(authentication).getAuthorities();

        ReferralPrivacyRequestEntity entity = ReferralPrivacyRequestEntity.builder()
                .id(1L)
                .candidateUserId(500L)
                .requestRef("REQ-PRV-1")
                .build();
        when(privacyRequestRepository.findByCandidateUserId(eq(500L), any()))
                .thenReturn(new PageImpl<>(List.of(entity)));

        Page<ReferralPrivacyRequestDto> adminView = privacyService.getCandidatePrivacyRequests(
                500L, authentication, PageRequest.of(0, 10));

        assertThat(adminView).isNotNull();
        assertThat(adminView.getContent()).hasSize(1);
        assertThat(adminView.getContent().get(0).getRequestRef()).isEqualTo("REQ-PRV-1");
    }
}

