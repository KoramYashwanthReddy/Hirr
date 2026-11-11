package com.hyrrapp.modules.referral.service;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.dto.CandidateReferralProgressItemDto;
import com.hyrrapp.modules.referral.dto.CandidateReferralProgressSummaryDto;
import com.hyrrapp.modules.referral.dto.ReferralProgressMilestoneDto;
import com.hyrrapp.modules.referral.entity.ReferralBountyRuleEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.lifecycle.entity.ReferralLifecycleHistoryEntity;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.lifecycle.repository.ReferralLifecycleHistoryRepository;
import com.hyrrapp.modules.referral.model.BountyRuleStatus;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import com.hyrrapp.modules.referral.repository.ReferralBountyRuleRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.impl.CandidateReferralProgressServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 75: Candidate Referral Progress Tracker & Candidate Lifecycle Visualization Tests")
class CandidateReferralProgressServiceTest {

    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;

    @Mock
    private ReferralLifecycleHistoryRepository lifecycleHistoryRepository;

    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRepository;

    @Mock
    private ReferralCampaignRepository referralCampaignRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanyRepository companyRepository;

    private CandidateReferralProgressServiceImpl progressService;

    private static final Long TEST_USER_ID = 55L;
    private UserPrincipal testPrincipal;
    private Authentication testAuth;

    @BeforeEach
    void setUp() {
        progressService = new CandidateReferralProgressServiceImpl(
                referralSubmissionRepository,
                lifecycleHistoryRepository,
                creditAwardRepository,
                referralCampaignRepository,
                jobPostingRepository,
                companyRepository
        );

        testPrincipal = UserPrincipal.builder()
                .id(TEST_USER_ID)
                .email("candidate@domain.com")
                .password("Password123!")
                .firstName("Candidate")
                .lastName("Tester")
                .role(Role.USER)
                .enabled(true)
                .authorities(Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        testAuth = new UsernamePasswordAuthenticationToken(testPrincipal, null, testPrincipal.getAuthorities());
    }

    @Test
    @DisplayName("Summary: Correctly calculates aggregate metrics from submissions and awards")
    void testGetProgressSummary_Success() {
        ReferralSubmissionEntity sub1 = createSubmission(1L, "Alice", "Smith", "alice@test.com",
                ReferralStatus.SUBMITTED, ReferralLifecycleState.SUBMITTED, LocalDateTime.now().minusDays(5));
        ReferralSubmissionEntity sub2 = createSubmission(2L, "Bob", "Jones", "bob@test.com",
                ReferralStatus.ACCEPTED, ReferralLifecycleState.COMPLETED, LocalDateTime.now().minusDays(3));
        ReferralSubmissionEntity sub3 = createSubmission(3L, "Carol", "Ray", "carol@test.com",
                ReferralStatus.DISQUALIFIED, ReferralLifecycleState.DISQUALIFIED, LocalDateTime.now().minusDays(1));

        when(referralSubmissionRepository.findByReferrerUserId(TEST_USER_ID))
                .thenReturn(List.of(sub1, sub2, sub3));

        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .id(10L)
                .referrerUserId(TEST_USER_ID)
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .creditQuantity(new BigDecimal("500.00"))
                .build();

        when(creditAwardRepository.findByReferrerUserIdOrderByCreatedAtDesc(TEST_USER_ID))
                .thenReturn(List.of(award));

        CandidateReferralProgressSummaryDto summary = progressService.getProgressSummary(testAuth);

        assertNotNull(summary);
        assertEquals(3, summary.getTotalReferrals());
        assertEquals(1, summary.getProgressing());
        assertEquals(1, summary.getQualifiedOrHired());
        assertEquals(1, summary.getRewardsMaturedOrAvailable());
    }

    @Test
    @DisplayName("List: Applies stage filtering and pagination")
    void testGetReferralProgressList_FiltersAndPaging() {
        ReferralSubmissionEntity subActive = createSubmission(101L, "Alice", "Smith", "alice@test.com",
                ReferralStatus.SUBMITTED, ReferralLifecycleState.IN_RECRUITMENT, LocalDateTime.now().minusDays(4));
        ReferralSubmissionEntity subHired = createSubmission(102L, "Bob", "Jones", "bob@test.com",
                ReferralStatus.ACCEPTED, ReferralLifecycleState.COMPLETED, LocalDateTime.now().minusDays(2));

        when(referralSubmissionRepository.findByReferrerUserId(TEST_USER_ID))
                .thenReturn(List.of(subActive, subHired));
        when(creditAwardRepository.findByReferrerUserIdOrderByCreatedAtDesc(TEST_USER_ID))
                .thenReturn(Collections.emptyList());

        JobPosting job = new JobPosting();
        job.setId(901L);
        job.setTitle("Cloud Architect");
        job.setCompanyId(801L);
        when(jobPostingRepository.findById(901L)).thenReturn(Optional.of(job));

        Company comp = new Company();
        comp.setId(801L);
        comp.setName("Enterprise Cloud Corp");
        when(companyRepository.findById(801L)).thenReturn(Optional.of(comp));

        // 1. Filter: ACTIVE -> only subActive
        Page<CandidateReferralProgressItemDto> activePage = progressService.getReferralProgressList(
                testAuth, "ACTIVE", PageRequest.of(0, 10)
        );
        assertEquals(1, activePage.getTotalElements());
        assertEquals(101L, activePage.getContent().get(0).getSubmissionId());

        // 2. Filter: COMPLETED -> only subHired
        Page<CandidateReferralProgressItemDto> completedPage = progressService.getReferralProgressList(
                testAuth, "COMPLETED", PageRequest.of(0, 10)
        );
        assertEquals(1, completedPage.getTotalElements());
        assertEquals(102L, completedPage.getContent().get(0).getSubmissionId());

        // 3. Filter: ALL -> both
        Page<CandidateReferralProgressItemDto> allPage = progressService.getReferralProgressList(
                testAuth, "ALL", PageRequest.of(0, 10)
        );
        assertEquals(2, allPage.getTotalElements());
    }

    @Test
    @DisplayName("Detail: Enforces object-level ownership check and throws AccessDeniedException for unauthorized access")
    void testGetReferralProgressDetail_AccessDenied_WhenNotOwner() {
        ReferralSubmissionEntity foreignSub = ReferralSubmissionEntity.builder()
                .id(999L)
                .referrerUserId(9999L) // Different user!
                .candidateFirstName("Confidential")
                .candidateLastName("User")
                .build();

        when(referralSubmissionRepository.findById(999L)).thenReturn(Optional.of(foreignSub));

        assertThrows(AccessDeniedException.class, () ->
                progressService.getReferralProgressDetail(testAuth, 999L)
        );
    }

    @Test
    @DisplayName("Detail: Builds authoritative 5-milestone timeline and masks PII")
    void testGetReferralProgressDetail_BuildsAuthoritativeMilestonesAndMasksPii() {
        LocalDateTime submissionTime = LocalDateTime.now().minusDays(10);
        ReferralSubmissionEntity sub = createSubmission(301L, "John", "Doe", "john.doe@enterprise.com",
                ReferralStatus.UNDER_REVIEW, ReferralLifecycleState.IN_RECRUITMENT, submissionTime);

        when(referralSubmissionRepository.findById(301L)).thenReturn(Optional.of(sub));

        JobPosting job = new JobPosting();
        job.setId(901L);
        job.setTitle("Staff Software Engineer");
        job.setCompanyId(801L);
        when(jobPostingRepository.findById(901L)).thenReturn(Optional.of(job));

        Company comp = new Company();
        comp.setId(801L);
        comp.setName("Enterprise AI Labs");
        when(companyRepository.findById(801L)).thenReturn(Optional.of(comp));

        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(501L)
                .name("Winter Tech Referral Push")
                .status(ReferralCampaignStatus.ACTIVE)
                .bountyAmount(new BigDecimal("750.00"))
                .build();
        when(referralCampaignRepository.findById(501L)).thenReturn(Optional.of(campaign));

        // Mock lifecycle audit history records
        ReferralLifecycleHistoryEntity h1 = ReferralLifecycleHistoryEntity.builder()
                .id(1L)
                .referralSubmissionId(301L)
                .fromState(ReferralLifecycleState.SUBMITTED)
                .toState(ReferralLifecycleState.ELIGIBLE)
                .occurredAt(submissionTime.plusHours(1))
                .build();

        ReferralLifecycleHistoryEntity h2 = ReferralLifecycleHistoryEntity.builder()
                .id(2L)
                .referralSubmissionId(301L)
                .fromState(ReferralLifecycleState.ELIGIBLE)
                .toState(ReferralLifecycleState.IN_RECRUITMENT)
                .occurredAt(submissionTime.plusDays(2))
                .build();

        when(lifecycleHistoryRepository.findByReferralSubmissionIdOrderByOccurredAtDesc(301L))
                .thenReturn(List.of(h2, h1));

        CandidateReferralProgressItemDto detail = progressService.getReferralProgressDetail(testAuth, 301L);

        assertNotNull(detail);
        assertEquals(301L, detail.getSubmissionId());
        // Verify masked PII
        assertEquals("J*** D***", detail.getDisplayCandidateLabel());
        assertEquals("Staff Software Engineer", detail.getJobTitle());
        assertEquals("Enterprise AI Labs", detail.getCompanyName());
        assertEquals("IN_RECRUITMENT", detail.getCurrentStageCode());
        assertEquals(new BigDecimal("750.00"), detail.getRewardCredits());

        // Verify 5 milestones structure
        List<ReferralProgressMilestoneDto> milestones = detail.getTimeline();
        assertNotNull(milestones);
        assertEquals(5, milestones.size());

        // Step 1: Referral Recorded
        assertEquals("REFERRAL_RECORDED", milestones.get(0).getMilestoneKey());
        assertEquals("COMPLETED", milestones.get(0).getStatus());

        // Step 2: Application Review
        assertEquals("APPLICATION_REVIEW", milestones.get(1).getMilestoneKey());
        assertEquals("COMPLETED", milestones.get(1).getStatus());

        // Step 3: Interview Assessment
        assertEquals("INTERVIEW_ASSESSMENT", milestones.get(2).getMilestoneKey());
        assertEquals("CURRENT", milestones.get(2).getStatus());

        // Step 4: Hiring Outcome
        assertEquals("HIRING_OUTCOME", milestones.get(3).getMilestoneKey());
        assertEquals("UPCOMING", milestones.get(3).getStatus());

        // Step 5: Reward Confirmation
        assertEquals("REWARD_CONFIRMATION", milestones.get(4).getMilestoneKey());
        assertEquals("UPCOMING", milestones.get(4).getStatus());
    }

    @Test
    @DisplayName("Detail: Handles terminal DISQUALIFIED state with safe INELIGIBLE milestone markers")
    void testGetReferralProgressDetail_TerminalDisqualified() {
        ReferralSubmissionEntity sub = createSubmission(401L, "David", "Miller", "david@example.com",
                ReferralStatus.DISQUALIFIED, ReferralLifecycleState.DISQUALIFIED, LocalDateTime.now().minusDays(5));

        when(referralSubmissionRepository.findById(401L)).thenReturn(Optional.of(sub));
        when(lifecycleHistoryRepository.findByReferralSubmissionIdOrderByOccurredAtDesc(401L))
                .thenReturn(Collections.emptyList());

        CandidateReferralProgressItemDto detail = progressService.getReferralProgressDetail(testAuth, 401L);

        assertNotNull(detail);
        assertEquals("DISQUALIFIED", detail.getCurrentStageCode());
        assertEquals("NOT_QUALIFIED", detail.getRewardStatus());

        List<ReferralProgressMilestoneDto> milestones = detail.getTimeline();
        assertEquals(5, milestones.size());
        assertEquals("INELIGIBLE", milestones.get(3).getStatus()); // Hiring outcome
        assertEquals("INELIGIBLE", milestones.get(4).getStatus()); // Reward confirmation
    }

    @Test
    @DisplayName("Detail: Throws ResourceNotFoundException for non-existent submission")
    void testGetReferralProgressDetail_NotFound() {
        when(referralSubmissionRepository.findById(888L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                progressService.getReferralProgressDetail(testAuth, 888L)
        );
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
                .jobId(901L)
                .build();
    }
}
