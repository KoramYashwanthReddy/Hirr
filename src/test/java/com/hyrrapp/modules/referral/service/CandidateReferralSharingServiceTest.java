package com.hyrrapp.modules.referral.service;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.RateLimitExceededException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.referral.dto.CandidateCampaignDiscoveryDto;
import com.hyrrapp.modules.referral.dto.CandidateReferralLinkResponseDto;
import com.hyrrapp.modules.referral.dto.CreateOrGetReferralLinkRequest;
import com.hyrrapp.modules.referral.entity.ReferralBountyRuleEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignJobEntity;
import com.hyrrapp.modules.referral.entity.ReferralLinkEntity;
import com.hyrrapp.modules.referral.entity.ReferralTokenEntity;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.BountyRuleStatus;
import com.hyrrapp.modules.referral.model.ReferralCampaignJobStatus;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.repository.ReferralBountyRuleRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignJobRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralLinkRepository;
import com.hyrrapp.modules.referral.repository.ReferralTokenRepository;
import com.hyrrapp.modules.referral.security.SecureReferralTokenGenerator;
import com.hyrrapp.modules.referral.security.SecureTokenGenerationResult;
import com.hyrrapp.modules.referral.service.impl.CandidateReferralSharingServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 74: Candidate Referral Link Creation, Sharing Drawer & Campaign Discovery Tests")
class CandidateReferralSharingServiceTest {

    @Mock
    private ReferralCampaignRepository referralCampaignRepository;

    @Mock
    private ReferralCampaignJobRepository campaignJobRepository;

    @Mock
    private ReferralLinkRepository referralLinkRepository;

    @Mock
    private ReferralTokenRepository referralTokenRepository;

    @Mock
    private ReferralBountyRuleRepository bountyRuleRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private SecureReferralTokenGenerator tokenGenerator;

    @Mock
    private com.hyrrapp.modules.velocity.service.ReferralVelocityService velocityService;

    private CandidateReferralSharingServiceImpl sharingService;

    private static final Long TEST_USER_ID = 55L;
    private static final Long TEST_COMPANY_ID = 100L;
    private static final Long TEST_CAMPAIGN_ID = 500L;
    private static final Long TEST_JOB_ID = 900L;

    private UserPrincipal testPrincipal;
    private Authentication testAuth;

    @BeforeEach
    void setUp() {
        sharingService = new CandidateReferralSharingServiceImpl(
                referralCampaignRepository,
                campaignJobRepository,
                referralLinkRepository,
                referralTokenRepository,
                bountyRuleRepository,
                jobPostingRepository,
                companyRepository,
                tokenGenerator,
                velocityService
        );
        lenient().when(velocityService.checkVelocity(any())).thenReturn(
                com.hyrrapp.modules.velocity.dto.VelocityDecisionDto.defaultAllow(
                        com.hyrrapp.modules.velocity.model.VelocityActivityType.REFERRAL_LINK_CREATE));

        testPrincipal = UserPrincipal.builder()
                .id(TEST_USER_ID)
                .firstName("Jane")
                .lastName("Candidate")
                .email("jane.candidate@example.com")
                .role(Role.USER)
                .authorities(Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")))
                .enabled(true)
                .build();

        testAuth = new UsernamePasswordAuthenticationToken(testPrincipal, null, testPrincipal.getAuthorities());
    }

    @Test
    @DisplayName("Should discover active campaigns and pre-resolve existing link status")
    void testDiscoverCampaigns_ReturnsActiveCampaignsWithLinkStatus() {
        ReferralCampaignEntity camp1 = ReferralCampaignEntity.builder()
                .id(501L)
                .companyId(TEST_COMPANY_ID)
                .campaignCode("CAMP-ENG-01")
                .name("Backend Engineers Campaign")
                .description("Hiring senior Java backend developers")
                .status(ReferralCampaignStatus.ACTIVE)
                .bountyAmount(new BigDecimal("750.00"))
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().plusDays(20))
                .build();

        ReferralCampaignEntity camp2 = ReferralCampaignEntity.builder()
                .id(502L)
                .companyId(TEST_COMPANY_ID)
                .campaignCode("CAMP-PM-02")
                .name("Product Managers Campaign")
                .description("Hiring technical product managers")
                .status(ReferralCampaignStatus.ACTIVE)
                .bountyAmount(new BigDecimal("600.00"))
                .startDate(LocalDateTime.now().minusDays(5))
                .endDate(LocalDateTime.now().plusDays(15))
                .build();

        when(referralCampaignRepository.findAll()).thenReturn(Arrays.asList(camp1, camp2));

        // Mock existing link for camp1 only
        ReferralLinkEntity existingLink = ReferralLinkEntity.builder()
                .id(77L)
                .campaignId(501L)
                .companyId(TEST_COMPANY_ID)
                .referrerUserId(TEST_USER_ID)
                .token("ref_existing_token_abc")
                .status("ACTIVE")
                .build();
        when(referralLinkRepository.findByReferrerUserId(TEST_USER_ID))
                .thenReturn(Collections.singletonList(existingLink));

        Company company = Company.builder()
                .id(TEST_COMPANY_ID)
                .name("Acme Corp")
                .logoUrl("https://acme.org/logo.png")
                .build();
        when(companyRepository.findById(TEST_COMPANY_ID)).thenReturn(Optional.of(company));

        // Execute
        Page<CandidateCampaignDiscoveryDto> page = sharingService.discoverCampaigns(
                testAuth, null, null, PageRequest.of(0, 10)
        );

        assertNotNull(page);
        assertEquals(2, page.getTotalElements());

        CandidateCampaignDiscoveryDto dto1 = page.getContent().stream()
                .filter(c -> c.getCampaignId().equals(501L))
                .findFirst().orElseThrow();
        assertEquals("Backend Engineers Campaign", dto1.getCampaignName());
        assertEquals("Acme Corp", dto1.getCompanyName());
        assertTrue(dto1.isHasActiveLink());
        assertEquals("ref_existing_token_abc", dto1.getExistingToken());
        assertTrue(dto1.getShareableUrl().contains("ref_existing_token_abc"));

        CandidateCampaignDiscoveryDto dto2 = page.getContent().stream()
                .filter(c -> c.getCampaignId().equals(502L))
                .findFirst().orElseThrow();
        assertEquals("Product Managers Campaign", dto2.getCampaignName());
        assertFalse(dto2.isHasActiveLink());
        assertNull(dto2.getExistingToken());
    }

    @Test
    @DisplayName("Should filter campaign discovery by search query")
    void testDiscoverCampaigns_SearchFilter_MatchesKeywords() {
        ReferralCampaignEntity campMatch = ReferralCampaignEntity.builder()
                .id(501L)
                .companyId(TEST_COMPANY_ID)
                .name("Distributed Systems Specialist")
                .status(ReferralCampaignStatus.ACTIVE)
                .build();

        ReferralCampaignEntity campNoMatch = ReferralCampaignEntity.builder()
                .id(502L)
                .companyId(TEST_COMPANY_ID)
                .name("Junior Designer")
                .status(ReferralCampaignStatus.ACTIVE)
                .build();

        when(referralCampaignRepository.findAll()).thenReturn(Arrays.asList(campMatch, campNoMatch));
        when(referralLinkRepository.findByReferrerUserId(TEST_USER_ID)).thenReturn(Collections.emptyList());

        Page<CandidateCampaignDiscoveryDto> page = sharingService.discoverCampaigns(
                testAuth, "Distributed", null, PageRequest.of(0, 10)
        );

        assertNotNull(page);
        assertEquals(1, page.getTotalElements());
        assertEquals("Distributed Systems Specialist", page.getContent().get(0).getCampaignName());
    }

    @Test
    @DisplayName("Should generate new referral link when candidate does not yet have an active link")
    void testCreateOrGetReferralLink_GeneratesNewLink() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(TEST_CAMPAIGN_ID)
                .companyId(TEST_COMPANY_ID)
                .campaignCode("CAMP-CLOUD-01")
                .name("Cloud Architects 2026")
                .status(ReferralCampaignStatus.ACTIVE)
                .bountyAmount(new BigDecimal("1000.00"))
                .endDate(LocalDateTime.now().plusDays(30))
                .build();
        when(referralCampaignRepository.findById(TEST_CAMPAIGN_ID)).thenReturn(Optional.of(campaign));

        // No existing active link
        when(referralLinkRepository.findByCompanyIdAndReferrerUserId(TEST_COMPANY_ID, TEST_USER_ID))
                .thenReturn(Collections.emptyList());

        SecureTokenGenerationResult tokenResult = SecureTokenGenerationResult.builder()
                .tokenValue("ref_sec_tok_xyz123")
                .entropyBits(192)
                .formatVersion("v1")
                .generatedAt(LocalDateTime.now())
                .build();
        when(tokenGenerator.generateToken()).thenReturn(tokenResult);

        when(referralLinkRepository.save(any(ReferralLinkEntity.class))).thenAnswer(invocation -> {
            ReferralLinkEntity l = invocation.getArgument(0);
            l.setId(101L);
            return l;
        });

        Company company = Company.builder().id(TEST_COMPANY_ID).name("CloudCorp").build();
        when(companyRepository.findById(TEST_COMPANY_ID)).thenReturn(Optional.of(company));

        CreateOrGetReferralLinkRequest request = CreateOrGetReferralLinkRequest.builder()
                .campaignId(TEST_CAMPAIGN_ID)
                .build();

        CandidateReferralLinkResponseDto response = sharingService.createOrGetReferralLink(testAuth, request);

        assertNotNull(response);
        assertEquals(101L, response.getReferralLinkId());
        assertEquals("ref_sec_tok_xyz123", response.getToken());
        assertTrue(response.getShareableUrl().contains("ref_sec_tok_xyz123"));
        assertFalse(response.isReusedExisting());
        assertEquals("CloudCorp", response.getCompanyName());
        assertEquals("Cloud Architects 2026", response.getCampaignName());

        // Verify pre-composed safe share content
        assertNotNull(response.getDefaultShareText());
        assertTrue(response.getDefaultShareText().contains("ref_sec_tok_xyz123"));
        assertTrue(response.getEmailBody().contains("Jane Candidate"));

        // Verify link and token persistence
        verify(referralLinkRepository).save(any(ReferralLinkEntity.class));
        verify(referralTokenRepository).save(any(ReferralTokenEntity.class));
        verify(velocityService).checkVelocity(argThat(v -> v.getActivityType() ==
                com.hyrrapp.modules.velocity.model.VelocityActivityType.REFERRAL_LINK_CREATE
                && TEST_USER_ID.toString().equals(v.getActorId())
                && TEST_COMPANY_ID.equals(v.getCompanyId())));
    }

    @Test
    @DisplayName("Should idempotently return existing link without generating duplicate when active link exists")
    void testCreateOrGetReferralLink_IdempotentReuse() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(TEST_CAMPAIGN_ID)
                .companyId(TEST_COMPANY_ID)
                .name("Cloud Architects 2026")
                .status(ReferralCampaignStatus.ACTIVE)
                .bountyAmount(new BigDecimal("1000.00"))
                .build();
        when(referralCampaignRepository.findById(TEST_CAMPAIGN_ID)).thenReturn(Optional.of(campaign));

        // Existing active link
        ReferralLinkEntity existingLink = ReferralLinkEntity.builder()
                .id(202L)
                .campaignId(TEST_CAMPAIGN_ID)
                .companyId(TEST_COMPANY_ID)
                .referrerUserId(TEST_USER_ID)
                .token("ref_cached_existing_token")
                .status("ACTIVE")
                .build();

        when(referralLinkRepository.findByCompanyIdAndReferrerUserId(TEST_COMPANY_ID, TEST_USER_ID))
                .thenReturn(Collections.singletonList(existingLink));

        Company company = Company.builder().id(TEST_COMPANY_ID).name("CloudCorp").build();
        when(companyRepository.findById(TEST_COMPANY_ID)).thenReturn(Optional.of(company));

        CreateOrGetReferralLinkRequest request = CreateOrGetReferralLinkRequest.builder()
                .campaignId(TEST_CAMPAIGN_ID)
                .build();

        CandidateReferralLinkResponseDto response = sharingService.createOrGetReferralLink(testAuth, request);

        assertNotNull(response);
        assertEquals(202L, response.getReferralLinkId());
        assertEquals("ref_cached_existing_token", response.getToken());
        assertTrue(response.isReusedExisting());

        // Verify tokenGenerator was NOT called (no new link created!)
        verify(tokenGenerator, never()).generateToken();
        verify(referralLinkRepository, never()).save(any(ReferralLinkEntity.class));
        verify(velocityService, never()).checkVelocity(any());
    }

    @Test
    void deniesNewLinkWhenVelocityPolicyBlocksIt() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(TEST_CAMPAIGN_ID).companyId(TEST_COMPANY_ID)
                .status(ReferralCampaignStatus.ACTIVE).build();
        when(referralCampaignRepository.findById(TEST_CAMPAIGN_ID)).thenReturn(Optional.of(campaign));
        when(referralLinkRepository.findByCompanyIdAndReferrerUserId(TEST_COMPANY_ID, TEST_USER_ID))
                .thenReturn(Collections.emptyList());
        when(velocityService.checkVelocity(any())).thenReturn(
                com.hyrrapp.modules.velocity.dto.VelocityDecisionDto.builder()
                        .allowed(false).retryAfterSeconds(60).build());

        RateLimitExceededException failure = assertThrows(RateLimitExceededException.class,
                () -> sharingService.createOrGetReferralLink(testAuth,
                        CreateOrGetReferralLinkRequest.builder().campaignId(TEST_CAMPAIGN_ID).build()));
        assertEquals(60, failure.getRetryAfterSeconds());
        verify(tokenGenerator, never()).generateToken();
        verify(referralLinkRepository, never()).save(any());
        verify(referralTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw ReferralValidationException when campaign is not active")
    void testCreateOrGetReferralLink_InactiveCampaign_ThrowsException() {
        ReferralCampaignEntity draftCampaign = ReferralCampaignEntity.builder()
                .id(TEST_CAMPAIGN_ID)
                .companyId(TEST_COMPANY_ID)
                .status(ReferralCampaignStatus.DRAFT)
                .build();
        when(referralCampaignRepository.findById(TEST_CAMPAIGN_ID)).thenReturn(Optional.of(draftCampaign));

        CreateOrGetReferralLinkRequest request = CreateOrGetReferralLinkRequest.builder()
                .campaignId(TEST_CAMPAIGN_ID)
                .build();

        assertThrows(ReferralValidationException.class, () -> sharingService.createOrGetReferralLink(testAuth, request));
    }

    @Test
    @DisplayName("Should throw ReferralValidationException when campaign has expired")
    void testCreateOrGetReferralLink_ExpiredCampaign_ThrowsException() {
        ReferralCampaignEntity expiredCampaign = ReferralCampaignEntity.builder()
                .id(TEST_CAMPAIGN_ID)
                .companyId(TEST_COMPANY_ID)
                .status(ReferralCampaignStatus.ACTIVE)
                .endDate(LocalDateTime.now().minusDays(1)) // Expired yesterday
                .build();
        when(referralCampaignRepository.findById(TEST_CAMPAIGN_ID)).thenReturn(Optional.of(expiredCampaign));

        CreateOrGetReferralLinkRequest request = CreateOrGetReferralLinkRequest.builder()
                .campaignId(TEST_CAMPAIGN_ID)
                .build();

        assertThrows(ReferralValidationException.class, () -> sharingService.createOrGetReferralLink(testAuth, request));
    }

    @Test
    @DisplayName("Should throw UnauthorizedException when session is unauthenticated")
    void testCreateOrGetReferralLink_Unauthenticated_ThrowsException() {
        CreateOrGetReferralLinkRequest request = CreateOrGetReferralLinkRequest.builder()
                .campaignId(TEST_CAMPAIGN_ID)
                .build();

        assertThrows(UnauthorizedException.class, () -> sharingService.createOrGetReferralLink(null, request));
    }

    @Test
    @DisplayName("Should retrieve sharing details for campaign with active link")
    void testGetSharingDetails_Success() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(TEST_CAMPAIGN_ID)
                .companyId(TEST_COMPANY_ID)
                .name("Mobile Dev Campaign")
                .status(ReferralCampaignStatus.ACTIVE)
                .bountyAmount(new BigDecimal("500.00"))
                .build();
        when(referralCampaignRepository.findById(TEST_CAMPAIGN_ID)).thenReturn(Optional.of(campaign));

        ReferralLinkEntity link = ReferralLinkEntity.builder()
                .id(303L)
                .campaignId(TEST_CAMPAIGN_ID)
                .companyId(TEST_COMPANY_ID)
                .referrerUserId(TEST_USER_ID)
                .token("ref_share_tok_777")
                .status("ACTIVE")
                .build();
        when(referralLinkRepository.findByCompanyIdAndReferrerUserId(TEST_COMPANY_ID, TEST_USER_ID))
                .thenReturn(Collections.singletonList(link));

        Company company = Company.builder().id(TEST_COMPANY_ID).name("MobileWorks").build();
        when(companyRepository.findById(TEST_COMPANY_ID)).thenReturn(Optional.of(company));

        CandidateReferralLinkResponseDto details = sharingService.getSharingDetails(testAuth, TEST_CAMPAIGN_ID, null);

        assertNotNull(details);
        assertEquals("ref_share_tok_777", details.getToken());
        assertEquals("MobileWorks", details.getCompanyName());
        assertEquals("Mobile Dev Campaign", details.getCampaignName());
        assertNotNull(details.getDefaultShareText());
        assertNotNull(details.getEmailSubject());
        assertNotNull(details.getEmailBody());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when no active link exists for sharing details")
    void testGetSharingDetails_NoActiveLink_ThrowsException() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(TEST_CAMPAIGN_ID)
                .companyId(TEST_COMPANY_ID)
                .status(ReferralCampaignStatus.ACTIVE)
                .build();
        when(referralCampaignRepository.findById(TEST_CAMPAIGN_ID)).thenReturn(Optional.of(campaign));

        when(referralLinkRepository.findByCompanyIdAndReferrerUserId(TEST_COMPANY_ID, TEST_USER_ID))
                .thenReturn(Collections.emptyList());

        assertThrows(ResourceNotFoundException.class, () -> sharingService.getSharingDetails(testAuth, TEST_CAMPAIGN_ID, null));
    }
}

