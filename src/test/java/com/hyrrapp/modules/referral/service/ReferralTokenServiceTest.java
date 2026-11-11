package com.hyrrapp.modules.referral.service;

import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.referral.dto.GenerateReferralTokenRequest;
import com.hyrrapp.modules.referral.dto.PublicReferralTokenResolutionDto;
import com.hyrrapp.modules.referral.dto.ReferralTokenDto;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignJobEntity;
import com.hyrrapp.modules.referral.entity.ReferralTokenEntity;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.ReferralCampaignJobStatus;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.TokenScope;
import com.hyrrapp.modules.referral.model.TokenStatus;
import com.hyrrapp.modules.referral.repository.ReferralCampaignJobRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralTokenRepository;
import com.hyrrapp.modules.referral.security.SecureReferralTokenGenerator;
import com.hyrrapp.modules.referral.service.impl.ReferralTokenServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 13: Referral Token Service Tests")
class ReferralTokenServiceTest {

    @Mock
    private ReferralTokenRepository tokenRepository;

    @Mock
    private ReferralCampaignRepository campaignRepository;

    @Mock
    private ReferralCampaignJobRepository campaignJobRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Spy
    private SecureReferralTokenGenerator tokenGenerator = new SecureReferralTokenGenerator();

    @Mock
    private ReferralAuthorizationService authorizationService;

    @Mock
    private ReferralTenantIsolationService tenantIsolationService;

    @Mock
    private ReferralAuditService auditService;

    @InjectMocks
    private ReferralTokenServiceImpl tokenService;

    private Authentication auth;
    private ReferralCampaignEntity testCampaign;
    private final Long companyId = 100L;
    private final Long campaignId = 50L;
    private final Long jobId = 200L;

    @BeforeEach
    void setUp() {
        TenantContextHolder.setContext(TenantContextDescriptor.builder()
                .tenantId(companyId)
                .tenantName("Acme Corp")
                .userId(1L)
                .userEmail("admin@test.com")
                .tenantRole(CompanyRole.COMPANY_ADMIN)
                .globalAdmin(false)
                .explicitTenantRequest(true)
                .build());

        UserPrincipal principal = UserPrincipal.builder()
                .id(1L)
                .email("admin@test.com")
                .role(Role.COMPANY_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();
        auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        lenient().when(authorizationService.hasCompanyPermission(any(), any(), any())).thenReturn(true);

        testCampaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .campaignCode("ENG-2026")
                .name("Engineering Referral Campaign")
                .status(ReferralCampaignStatus.ACTIVE)
                .startDate(LocalDateTime.now().minusDays(5))
                .endDate(LocalDateTime.now().plusDays(30))
                .createdByUserId(1L)
                .createdAt(LocalDateTime.now().minusDays(5))
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("Generate campaign-level token successfully")
    void testGenerateCampaignLevelTokenSuccess() {
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(testCampaign));
        when(tokenRepository.saveAndFlush(any(ReferralTokenEntity.class))).thenAnswer(invocation -> {
            ReferralTokenEntity entity = invocation.getArgument(0);
            return entity.toBuilder().id(999L).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build();
        });

        GenerateReferralTokenRequest request = GenerateReferralTokenRequest.builder()
                .reuseExistingActive(false)
                .notes("Campaign wide referral link")
                .build();

        ReferralTokenDto result = tokenService.generateToken(auth, companyId, campaignId, request);

        assertNotNull(result);
        assertEquals(999L, result.getId());
        assertEquals(companyId, result.getCompanyId());
        assertEquals(campaignId, result.getCampaignId());
        assertNull(result.getJobId());
        assertEquals(TokenScope.CAMPAIGN, result.getTokenScope());
        assertEquals(TokenStatus.ACTIVE, result.getStatus());
        assertTrue(result.getTokenValue().startsWith("ref_"));
        assertEquals(36, result.getTokenValue().length());
        assertEquals(192, result.getEntropyBits());

        verify(tokenRepository).saveAndFlush(any(ReferralTokenEntity.class));
        verify(auditService, atLeastOnce()).recordEvent(
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Generate job-specific token successfully when job is active and associated with campaign")
    void testGenerateJobSpecificTokenSuccess() {
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(testCampaign));

        JobPosting jobPosting = JobPosting.builder()
                .id(jobId)
                .companyId(companyId)
                .title("Senior Backend Engineer")
                .status("OPEN")
                .build();

        ReferralCampaignJobEntity campaignJob = ReferralCampaignJobEntity.builder()
                .id(77L)
                .companyId(companyId)
                .campaignId(campaignId)
                .jobId(jobId)
                .status(ReferralCampaignJobStatus.ACTIVE)
                .build();

        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(jobPosting));
        when(campaignJobRepository.findByCampaignIdAndJobId(campaignId, jobId))
                .thenReturn(Optional.of(campaignJob));
        when(tokenRepository.saveAndFlush(any(ReferralTokenEntity.class))).thenAnswer(invocation -> {
            ReferralTokenEntity entity = invocation.getArgument(0);
            return entity.toBuilder().id(1001L).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build();
        });

        GenerateReferralTokenRequest request = GenerateReferralTokenRequest.builder()
                .jobId(jobId)
                .reuseExistingActive(false)
                .build();

        ReferralTokenDto result = tokenService.generateToken(auth, companyId, campaignId, request);

        assertNotNull(result);
        assertEquals(1001L, result.getId());
        assertEquals(jobId, result.getJobId());
        assertEquals("Senior Backend Engineer", result.getJobTitle());
        assertEquals(TokenScope.JOB_SPECIFIC, result.getTokenScope());
    }

    @Test
    @DisplayName("Generate token fails if campaign is not active")
    void testGenerateTokenFailsIfCampaignNotActive() {
        testCampaign.setStatus(ReferralCampaignStatus.ARCHIVED);
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(testCampaign));

        GenerateReferralTokenRequest request = GenerateReferralTokenRequest.builder().build();

        assertThrows(ReferralDomainException.class, () -> tokenService.generateToken(auth, companyId, campaignId, request));
        verify(tokenRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Generate job-specific token fails if job is not associated with campaign")
    void testGenerateJobSpecificTokenFailsIfJobNotAssociated() {
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(testCampaign));

        JobPosting jobPosting = JobPosting.builder()
                .id(jobId)
                .companyId(companyId)
                .title("Senior Backend Engineer")
                .status("OPEN")
                .build();

        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(jobPosting));
        when(campaignJobRepository.findByCampaignIdAndJobId(campaignId, jobId))
                .thenReturn(Optional.empty());

        GenerateReferralTokenRequest request = GenerateReferralTokenRequest.builder()
                .jobId(jobId)
                .build();

        assertThrows(ReferralValidationException.class, () -> tokenService.generateToken(auth, companyId, campaignId, request));
        verify(tokenRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Idempotency key returns existing token if already generated")
    void testIdempotencyKeyReturnsExistingToken() {
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(testCampaign));

        String idempotencyKey = "key-idem-12345";
        ReferralTokenEntity existing = ReferralTokenEntity.builder()
                .id(555L)
                .tokenValue("ref_ExistingToken123456789012345678")
                .companyId(companyId)
                .campaignId(campaignId)
                .tokenScope(TokenScope.CAMPAIGN)
                .status(TokenStatus.ACTIVE)
                .idempotencyKey(idempotencyKey)
                .entropyBits(192)
                .tokenFormatVersion("v1")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(tokenRepository.findByIdempotencyKeyAndCompanyId(idempotencyKey, companyId))
                .thenReturn(Optional.of(existing));

        GenerateReferralTokenRequest request = GenerateReferralTokenRequest.builder()
                .idempotencyKey(idempotencyKey)
                .build();

        ReferralTokenDto result = tokenService.generateToken(auth, companyId, campaignId, request);

        assertNotNull(result);
        assertEquals(555L, result.getId());
        assertEquals("ref_ExistingToken123456789012345678", result.getTokenValue());
        verify(tokenRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Reuse existing active token returns existing token when option requested")
    void testReuseExistingActiveToken() {
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(testCampaign));

        ReferralTokenEntity existingActive = ReferralTokenEntity.builder()
                .id(777L)
                .tokenValue("ref_ActiveReusedToken012345678901234")
                .companyId(companyId)
                .campaignId(campaignId)
                .tokenScope(TokenScope.CAMPAIGN)
                .status(TokenStatus.ACTIVE)
                .entropyBits(192)
                .tokenFormatVersion("v1")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(tokenRepository.findFirstByCompanyIdAndCampaignIdAndJobIdIsNullAndStatus(companyId, campaignId, TokenStatus.ACTIVE))
                .thenReturn(Optional.of(existingActive));

        GenerateReferralTokenRequest request = GenerateReferralTokenRequest.builder()
                .reuseExistingActive(true)
                .build();

        ReferralTokenDto result = tokenService.generateToken(auth, companyId, campaignId, request);

        assertNotNull(result);
        assertEquals(777L, result.getId());
        assertEquals("ref_ActiveReusedToken012345678901234", result.getTokenValue());
        verify(tokenRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Collision retry loop: successfully retries on token_value collision and persists on attempt 2")
    void testCollisionRetryLoopRecovers() {
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(testCampaign));

        // First save throws collision DataIntegrityViolationException on token_value constraint
        DataIntegrityViolationException collisionEx = new DataIntegrityViolationException(
                "ERROR: duplicate key value violates unique constraint \"uq_ref_token_value\"");

        when(tokenRepository.saveAndFlush(any(ReferralTokenEntity.class)))
                .thenThrow(collisionEx)
                .thenAnswer(invocation -> {
                    ReferralTokenEntity entity = invocation.getArgument(0);
                    return entity.toBuilder().id(888L).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build();
                });

        GenerateReferralTokenRequest request = GenerateReferralTokenRequest.builder()
                .reuseExistingActive(false)
                .build();

        ReferralTokenDto result = tokenService.generateToken(auth, companyId, campaignId, request);

        assertNotNull(result);
        assertEquals(888L, result.getId());
        // Verify saveAndFlush was called twice due to the retry loop
        verify(tokenRepository, times(2)).saveAndFlush(any(ReferralTokenEntity.class));
    }

    @Test
    @DisplayName("Collision retry exhaustion throws ReferralDomainException after 5 failed attempts")
    void testCollisionRetryExhaustionThrowsException() {
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(testCampaign));

        DataIntegrityViolationException collisionEx = new DataIntegrityViolationException(
                "ERROR: duplicate key value violates unique constraint \"uq_ref_token_value\"");

        when(tokenRepository.saveAndFlush(any(ReferralTokenEntity.class))).thenThrow(collisionEx);

        GenerateReferralTokenRequest request = GenerateReferralTokenRequest.builder()
                .reuseExistingActive(false)
                .build();

        assertThrows(ReferralDomainException.class, () -> tokenService.generateToken(auth, companyId, campaignId, request));
        verify(tokenRepository, times(5)).saveAndFlush(any(ReferralTokenEntity.class));
    }

    @Test
    @DisplayName("Public token resolution returns safe campaign details without leaking tenant internals")
    void testResolvePublicTokenSafeDetails() {
        String tokenVal = "ref_PublicTestToken123456789012345";
        ReferralTokenEntity tokenEntity = ReferralTokenEntity.builder()
                .id(12L)
                .tokenValue(tokenVal)
                .companyId(companyId)
                .campaignId(campaignId)
                .tokenScope(TokenScope.CAMPAIGN)
                .status(TokenStatus.ACTIVE)
                .entropyBits(192)
                .tokenFormatVersion("v1")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(tokenRepository.findByTokenValue(tokenVal)).thenReturn(Optional.of(tokenEntity));
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(testCampaign));

        PublicReferralTokenResolutionDto resolution = tokenService.resolvePublicToken(tokenVal);

        assertNotNull(resolution);
        assertEquals(tokenVal, resolution.getTokenValue());
        assertEquals(TokenScope.CAMPAIGN, resolution.getTokenScope());
        assertEquals(campaignId, resolution.getCampaignId());
        assertEquals("Engineering Referral Campaign", resolution.getCampaignName());
        assertTrue(resolution.isActive());
        assertTrue(resolution.isValid());
    }

    @Test
    @DisplayName("Public token resolution returns valid=false for non-existent token without error")
    void testResolvePublicTokenNonExistent() {
        String invalidToken = "ref_NonExistentToken12345678901234";
        when(tokenRepository.findByTokenValue(invalidToken)).thenReturn(Optional.empty());

        PublicReferralTokenResolutionDto resolution = tokenService.resolvePublicToken(invalidToken);

        assertNotNull(resolution);
        assertEquals(invalidToken, resolution.getTokenValue());
        assertFalse(resolution.isActive());
        assertFalse(resolution.isValid());
    }
}
