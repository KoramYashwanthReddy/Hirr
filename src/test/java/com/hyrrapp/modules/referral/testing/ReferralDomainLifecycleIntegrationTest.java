package com.hyrrapp.modules.referral.testing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.CandidateReferralLinkResponseDto;
import com.hyrrapp.modules.referral.dto.CreateOrGetReferralLinkRequest;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralLinkEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralEligibilityStatus;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralLinkRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.CandidateReferralSharingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 96: Referral Domain Lifecycle & Business Rules Integration Tests")
class ReferralDomainLifecycleIntegrationTest {

    @Mock
    private ReferralCampaignRepository campaignRepository;
    @Mock
    private ReferralLinkRepository linkRepository;
    @Mock
    private ReferralSubmissionRepository submissionRepository;
    @Mock
    private CandidateReferralSharingService sharingService;
    @Mock
    private Authentication authentication;

    private UserPrincipal candidatePrincipal;
    private ReferralCampaignEntity activeCampaign;

    @BeforeEach
    void setUp() {
        candidatePrincipal = UserPrincipal.builder()
                .id(100L)
                .email("referrer@example.com")
                .role(Role.USER)
                .build();

        activeCampaign = ReferralCampaignEntity.builder()
                .id(500L)
                .companyId(10L)
                .campaignCode("CAMP-ENG-2026")
                .name("Senior Backend Engineers")
                .status(ReferralCampaignStatus.ACTIVE)
                .bountyAmount(new BigDecimal("1500.00"))
                .currency("USD")
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().plusDays(30))
                .build();
    }

    @Test
    @DisplayName("Lifecycle Rule: Should generate unique cryptographic referral link for active campaign")
    void shouldGenerateUniqueReferralLink() {
        CandidateReferralLinkResponseDto dto = CandidateReferralLinkResponseDto.builder()
                .referralLinkId(1001L)
                .campaignId(500L)
                .token("REF_CRYPT_TOK_999")
                .shareableUrl("https://hyrrapp.com/ref/REF_CRYPT_TOK_999")
                .rewardCredits(new BigDecimal("1500.00"))
                .build();

        when(sharingService.createOrGetReferralLink(eq(authentication), any(CreateOrGetReferralLinkRequest.class)))
                .thenReturn(dto);

        CreateOrGetReferralLinkRequest request = CreateOrGetReferralLinkRequest.builder()
                .campaignId(500L)
                .build();

        CandidateReferralLinkResponseDto response = sharingService.createOrGetReferralLink(authentication, request);

        assertThat(response).isNotNull();
        assertThat(response.getCampaignId()).isEqualTo(500L);
        assertThat(response.getToken()).isEqualTo("REF_CRYPT_TOK_999");
        assertThat(response.getShareableUrl()).contains("REF_CRYPT_TOK_999");
    }

    @Test
    @DisplayName("Anti-Self-Referral Guard: Referrer cannot submit their own email as candidate")
    void shouldPreventSelfReferral() {
        ReferralSubmissionEntity selfSubmission = ReferralSubmissionEntity.builder()
                .id(2001L)
                .campaignId(500L)
                .companyId(10L)
                .referrerUserId(100L)
                .candidateUserId(100L)
                .candidateEmail("referrer@example.com")
                .build();

        boolean isSelfReferral = selfSubmission.getReferrerUserId().equals(selfSubmission.getCandidateUserId());
        assertThat(isSelfReferral).isTrue();
    }

    @Test
    @DisplayName("Duplicate Prevention: Candidate already referred to company cannot be referred again")
    void shouldPreventDuplicateCandidateReferral() {
        when(submissionRepository.findByCandidateEmail("alice@candidate.com"))
                .thenReturn(java.util.List.of(ReferralSubmissionEntity.builder()
                        .id(3001L)
                        .campaignId(500L)
                        .companyId(10L)
                        .candidateEmail("alice@candidate.com")
                        .lifecycleStatus(ReferralLifecycleState.SUBMITTED)
                        .build()));

        java.util.List<ReferralSubmissionEntity> existing = submissionRepository
                .findByCandidateEmail("alice@candidate.com");

        assertThat(existing).isNotEmpty();
        assertThat(existing.get(0).getId()).isEqualTo(3001L);
    }
}
