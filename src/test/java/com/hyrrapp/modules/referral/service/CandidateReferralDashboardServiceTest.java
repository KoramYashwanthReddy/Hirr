package com.hyrrapp.modules.referral.service;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.dto.CandidateReferralActivityItemDto;
import com.hyrrapp.modules.referral.dto.CandidateReferralDashboardDto;
import com.hyrrapp.modules.referral.dto.CandidateReferralMetricsDto;
import com.hyrrapp.modules.referral.entity.ReferralBountyRuleEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralLinkEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.BountyRuleStatus;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import com.hyrrapp.modules.referral.repository.ReferralBountyRuleRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralLinkRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.impl.CandidateReferralDashboardServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 73: Candidate Referral Center & Personalized Referral Dashboard Tests")
class CandidateReferralDashboardServiceTest {

    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;

    @Mock
    private ReferralCampaignRepository referralCampaignRepository;

    @Mock
    private ReferralBountyRuleRepository bountyRuleRepository;

    @Mock
    private ReferralLinkRepository referralLinkRepository;

    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRepository;

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanyRepository companyRepository;

    private CandidateReferralDashboardServiceImpl dashboardService;

    private static final Long TEST_USER_ID = 42L;
    private UserPrincipal testPrincipal;
    private Authentication testAuth;

    @BeforeEach
    void setUp() {
        dashboardService = new CandidateReferralDashboardServiceImpl(
                referralSubmissionRepository,
                referralCampaignRepository,
                bountyRuleRepository,
                referralLinkRepository,
                creditAwardRepository,
                accountPositionRepository,
                jobPostingRepository,
                companyRepository
        );

        testPrincipal = UserPrincipal.builder()
                .id(TEST_USER_ID)
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .role(Role.USER)
                .authorities(Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")))
                .enabled(true)
                .build();

        testAuth = new UsernamePasswordAuthenticationToken(testPrincipal, null, testPrincipal.getAuthorities());
    }

    @Test
    @DisplayName("Should aggregate complete candidate referral dashboard with metrics, wallet, activities, and opportunities")
    void testGetDashboard_FullAggregation_Success() {
        // 1. Mock Submissions
        ReferralSubmissionEntity sub1 = createSubmission(101L, "Alice", "Smith", "alice.smith@example.com", ReferralStatus.SUBMITTED, ReferralLifecycleState.SUBMITTED, LocalDateTime.now().minusDays(5));
        ReferralSubmissionEntity sub2 = createSubmission(102L, "Bob", "Jones", "bob.jones@testcorp.com", ReferralStatus.UNDER_REVIEW, ReferralLifecycleState.IN_RECRUITMENT, LocalDateTime.now().minusDays(4));
        ReferralSubmissionEntity sub3 = createSubmission(103L, "Carol", "White", "carol.white@domain.org", ReferralStatus.ACCEPTED, ReferralLifecycleState.ELIGIBLE, LocalDateTime.now().minusDays(3));
        ReferralSubmissionEntity sub4 = createSubmission(104L, "David", "Black", "david.black@company.net", ReferralStatus.ACCEPTED, ReferralLifecycleState.COMPLETED, LocalDateTime.now().minusDays(2));
        ReferralSubmissionEntity sub5 = createSubmission(105L, "Evan", "Green", "evan.green@sample.io", ReferralStatus.DISQUALIFIED, ReferralLifecycleState.DISQUALIFIED, LocalDateTime.now().minusDays(1));

        List<ReferralSubmissionEntity> submissions = Arrays.asList(sub1, sub2, sub3, sub4, sub5);
        when(referralSubmissionRepository.findByReferrerUserId(TEST_USER_ID)).thenReturn(submissions);

        // 2. Mock Wallet Account Position
        HirrCreditAccountPositionEntity position = HirrCreditAccountPositionEntity.builder()
                .id(1L)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(TEST_USER_ID)
                .availableCredits(new BigDecimal("450.00"))
                .pendingCredits(new BigDecimal("100.00"))
                .reservedCredits(new BigDecimal("50.00"))
                .accountReference("HCA-USR-42")
                .build();
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, TEST_USER_ID))
                .thenReturn(Optional.of(position));

        // 3. Mock Credit Awards
        ReferralCreditAwardRecordEntity award1 = ReferralCreditAwardRecordEntity.builder()
                .id(201L)
                .referrerUserId(TEST_USER_ID)
                .referralSubmissionId(104L)
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .creditQuantity(new BigDecimal("200.00"))
                .build();
        ReferralCreditAwardRecordEntity award2 = ReferralCreditAwardRecordEntity.builder()
                .id(202L)
                .referrerUserId(TEST_USER_ID)
                .referralSubmissionId(103L)
                .lifecycleState(CreditRewardLifecycleState.PENDING)
                .creditQuantity(new BigDecimal("100.00"))
                .build();
        ReferralCreditAwardRecordEntity award3 = ReferralCreditAwardRecordEntity.builder()
                .id(203L)
                .referrerUserId(TEST_USER_ID)
                .referralSubmissionId(102L)
                .lifecycleState(CreditRewardLifecycleState.APPROVED)
                .creditQuantity(new BigDecimal("50.00"))
                .build();
        when(creditAwardRepository.findByReferrerUserIdOrderByCreatedAtDesc(TEST_USER_ID))
                .thenReturn(Arrays.asList(award1, award2, award3));

        // 4. Mock Active Campaigns & Opportunities
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(501L)
                .campaignCode("CAMP-JAVA-01")
                .name("Senior Java Architect Campaign")
                .status(ReferralCampaignStatus.ACTIVE)
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().plusDays(30))
                .companyId(801L)
                .bountyAmount(new BigDecimal("500.00"))
                .build();
        when(referralCampaignRepository.findAll())
                .thenReturn(Collections.singletonList(campaign));

        ReferralBountyRuleEntity bountyRule = ReferralBountyRuleEntity.builder()
                .id(601L)
                .campaignId(501L)
                .companyId(801L)
                .status(BountyRuleStatus.ACTIVE)
                .creditRewardQuantity(new BigDecimal("500.00"))
                .build();
        when(bountyRuleRepository.findByCompanyIdAndCampaignIdOrderByRulePriorityDescCreatedAtDesc(801L, 501L))
                .thenReturn(Collections.singletonList(bountyRule));

        ReferralLinkEntity referralLink = ReferralLinkEntity.builder()
                .id(701L)
                .campaignId(501L)
                .companyId(801L)
                .referrerUserId(TEST_USER_ID)
                .token("REF-TOK-777")
                .build();
        when(referralLinkRepository.findByCompanyIdAndReferrerUserId(801L, TEST_USER_ID))
                .thenReturn(Collections.singletonList(referralLink));

        Company company = Company.builder()
                .id(801L)
                .name("TechCorp Solutions")
                .build();
        when(companyRepository.findById(801L)).thenReturn(Optional.of(company));

        // Execute
        CandidateReferralDashboardDto dto = dashboardService.getCandidateReferralDashboard(null, null, testAuth);

        // Assertions
        assertNotNull(dto);
        assertEquals(TEST_USER_ID, dto.getCandidateUserId());
        assertEquals("John Doe", dto.getCandidateDisplayName());
        assertEquals("john.doe@example.com", dto.getCandidateEmail());

        // Metrics Verification
        CandidateReferralMetricsDto metrics = dto.getMetrics();
        assertNotNull(metrics);
        assertEquals(5, metrics.getTotalReferralsSubmitted());
        assertEquals(2, metrics.getReferralsInProgress()); // sub1 (SUBMITTED) + sub2 (UNDER_REVIEW / IN_RECRUITMENT)
        assertEquals(2, metrics.getReferralsQualified());  // sub3 (ACCEPTED / ELIGIBLE) + sub4 (COMPLETED)
        assertEquals(1, metrics.getReferralsHired());      // sub4 (COMPLETED)
        assertEquals(3, metrics.getRewardsEligible());
        assertEquals(1, metrics.getRewardsPendingMaturation());
        assertEquals(0, new BigDecimal("350.00").compareTo(metrics.getHirrCreditsEarned()));
        assertEquals(0, new BigDecimal("450.00").compareTo(metrics.getHirrCreditsAvailable()));
        assertEquals(0, new BigDecimal("100.00").compareTo(metrics.getHirrCreditsPending()));
        assertEquals(0, new BigDecimal("50.00").compareTo(metrics.getHirrCreditsReserved()));

        // Recent Activities Verification (Masked PII)
        List<CandidateReferralActivityItemDto> activities = dto.getRecentActivity();
        assertNotNull(activities);
        assertEquals(5, activities.size());
        // Verify masking on first activity
        CandidateReferralActivityItemDto firstActivity = activities.get(0);
        assertTrue(firstActivity.getSafeDisplayLabel().contains("***"));
        assertFalse(firstActivity.getSafeDisplayLabel().contains("Evan Green"));

        // Opportunities Verification
        assertNotNull(dto.getEligibleCampaignOpportunities());
        assertEquals(1, dto.getEligibleCampaignOpportunities().size());
        assertEquals("Senior Java Architect Campaign", dto.getEligibleCampaignOpportunities().get(0).getName());
        assertEquals("TechCorp Solutions", dto.getEligibleCampaignOpportunities().get(0).getCompanyName());
        assertEquals(0, new BigDecimal("500.00").compareTo(dto.getEligibleCampaignOpportunities().get(0).getRewardCredits()));
        assertTrue(dto.getEligibleCampaignOpportunities().get(0).getShareableUrl().contains("REF-TOK-777"));
    }

    @Test
    @DisplayName("Should throw UnauthorizedException when authentication is missing or unauthenticated")
    void testGetDashboard_Unauthenticated_ThrowsException() {
        assertThrows(UnauthorizedException.class, () -> dashboardService.getCandidateReferralDashboard(null, null, null));

        Authentication unauthenticatedAuth = mock(Authentication.class);
        when(unauthenticatedAuth.getPrincipal()).thenReturn("anonymous");
        assertThrows(UnauthorizedException.class, () -> dashboardService.getCandidateReferralDashboard(null, null, unauthenticatedAuth));
    }

    @Test
    @DisplayName("Should filter referral submissions by date range")
    void testGetDashboard_DateRangeFilter_AppliesCorrectly() {
        LocalDateTime startDate = LocalDateTime.of(2026, 3, 1, 0, 0);
        LocalDateTime endDate = LocalDateTime.of(2026, 3, 31, 23, 59);

        ReferralSubmissionEntity insideWindow = createSubmission(101L, "Target", "User", "target@test.com", ReferralStatus.ACCEPTED, ReferralLifecycleState.ELIGIBLE, LocalDateTime.of(2026, 3, 15, 10, 0));
        ReferralSubmissionEntity outsideBefore = createSubmission(102L, "Before", "User", "before@test.com", ReferralStatus.SUBMITTED, ReferralLifecycleState.SUBMITTED, LocalDateTime.of(2026, 2, 28, 10, 0));
        ReferralSubmissionEntity outsideAfter = createSubmission(103L, "After", "User", "after@test.com", ReferralStatus.ACCEPTED, ReferralLifecycleState.COMPLETED, LocalDateTime.of(2026, 4, 1, 10, 0));

        when(referralSubmissionRepository.findByReferrerUserId(TEST_USER_ID))
                .thenReturn(Arrays.asList(insideWindow, outsideBefore, outsideAfter));

        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, TEST_USER_ID))
                .thenReturn(Optional.empty());
        when(creditAwardRepository.findByReferrerUserIdOrderByCreatedAtDesc(TEST_USER_ID))
                .thenReturn(Collections.emptyList());
        when(referralCampaignRepository.findAll())
                .thenReturn(Collections.emptyList());

        CandidateReferralDashboardDto dto = dashboardService.getCandidateReferralDashboard(startDate, endDate, testAuth);

        assertNotNull(dto);
        assertEquals(1, dto.getMetrics().getTotalReferralsSubmitted());
        assertEquals(1, dto.getMetrics().getReferralsQualified());
        assertEquals(0, dto.getMetrics().getReferralsHired());
        assertEquals(1, dto.getRecentActivity().size());
        assertEquals(ReferralStatus.ACCEPTED, dto.getRecentActivity().get(0).getSubmissionStatus());
    }

    @Test
    @DisplayName("Should handle empty referral history gracefully with default zero metrics")
    void testGetDashboard_ZeroActivity_ReturnsZeroMetrics() {
        when(referralSubmissionRepository.findByReferrerUserId(TEST_USER_ID)).thenReturn(Collections.emptyList());
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, TEST_USER_ID))
                .thenReturn(Optional.empty());
        when(creditAwardRepository.findByReferrerUserIdOrderByCreatedAtDesc(TEST_USER_ID))
                .thenReturn(Collections.emptyList());
        when(referralCampaignRepository.findAll())
                .thenReturn(Collections.emptyList());

        CandidateReferralDashboardDto dto = dashboardService.getCandidateReferralDashboard(null, null, testAuth);

        assertNotNull(dto);
        assertEquals(0, dto.getMetrics().getTotalReferralsSubmitted());
        assertEquals(0, dto.getMetrics().getReferralsInProgress());
        assertEquals(0, dto.getMetrics().getReferralsQualified());
        assertEquals(0, dto.getMetrics().getReferralsHired());
        assertEquals(BigDecimal.ZERO.setScale(2), dto.getMetrics().getHirrCreditsAvailable());
        assertTrue(dto.getRecentActivity().isEmpty());
        assertTrue(dto.getEligibleCampaignOpportunities().isEmpty());
    }

    @Test
    @DisplayName("Should format and mask candidate PII correctly in diverse naming and email structures")
    void testGetDashboard_PiiMasking_Validations() {
        ReferralSubmissionEntity subSingleWord = createSubmission(301L, "Cher", null, "c@example.com", ReferralStatus.SUBMITTED, ReferralLifecycleState.SUBMITTED, LocalDateTime.now());
        ReferralSubmissionEntity subNullNames = createSubmission(302L, null, null, "confidential@candidate.org", ReferralStatus.SUBMITTED, ReferralLifecycleState.SUBMITTED, LocalDateTime.now());

        when(referralSubmissionRepository.findByReferrerUserId(TEST_USER_ID))
                .thenReturn(Arrays.asList(subSingleWord, subNullNames));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, TEST_USER_ID))
                .thenReturn(Optional.empty());
        when(creditAwardRepository.findByReferrerUserIdOrderByCreatedAtDesc(TEST_USER_ID))
                .thenReturn(Collections.emptyList());
        when(referralCampaignRepository.findAll())
                .thenReturn(Collections.emptyList());

        CandidateReferralDashboardDto dto = dashboardService.getCandidateReferralDashboard(null, null, testAuth);

        assertNotNull(dto);
        assertEquals(2, dto.getRecentActivity().size());
        CandidateReferralActivityItemDto singleWordItem = dto.getRecentActivity().stream()
                .filter(a -> a.getSubmissionId().equals(301L))
                .findFirst()
                .orElseThrow();
        assertEquals("C***", singleWordItem.getSafeDisplayLabel());

        CandidateReferralActivityItemDto nullNameItem = dto.getRecentActivity().stream()
                .filter(a -> a.getSubmissionId().equals(302L))
                .findFirst()
                .orElseThrow();
        assertEquals("co***@candidate.org", nullNameItem.getSafeDisplayLabel());
    }

    private ReferralSubmissionEntity createSubmission(
            Long id,
            String firstName,
            String lastName,
            String email,
            ReferralStatus status,
            ReferralLifecycleState lifecycleState,
            LocalDateTime submittedAt
    ) {
        return ReferralSubmissionEntity.builder()
                .id(id)
                .companyId(801L)
                .campaignId(501L)
                .referrerUserId(TEST_USER_ID)
                .candidateFirstName(firstName)
                .candidateLastName(lastName)
                .candidateEmail(email)
                .candidatePhone("+1-555-0199")
                .submissionStatus(status)
                .lifecycleStatus(lifecycleState)
                .submittedAt(submittedAt)
                .notes("Strong profile referral")
                .jobId(901L)
                .build();
    }
}
