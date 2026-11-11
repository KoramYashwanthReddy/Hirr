package com.hyrrapp.modules.referral.service;

import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.referral.dto.ExtendTokenExpirationRequest;
import com.hyrrapp.modules.referral.dto.PublicReferralTokenResolutionDto;
import com.hyrrapp.modules.referral.dto.ReferralTokenDto;
import com.hyrrapp.modules.referral.dto.RevokeReferralTokenRequest;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralTokenEntity;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.TokenScope;
import com.hyrrapp.modules.referral.model.TokenStatus;
import com.hyrrapp.modules.referral.repository.ReferralCampaignJobRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralTokenRepository;
import com.hyrrapp.modules.referral.security.SecureReferralTokenGenerator;
import com.hyrrapp.modules.referral.service.impl.ReferralTokenServiceImpl;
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
@DisplayName("Module 14: Referral Link Lifecycle, Expiration & Revocation Service Tests")
class ReferralTokenLifecycleTest {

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
    private ReferralTokenEntity activeToken;
    private final Long companyId = 100L;
    private final Long campaignId = 50L;
    private final Long tokenId = 500L;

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

        activeToken = ReferralTokenEntity.builder()
                .id(tokenId)
                .tokenValue("ref_ActiveToken123456789012345678")
                .companyId(companyId)
                .campaignId(campaignId)
                .tokenScope(TokenScope.CAMPAIGN)
                .status(TokenStatus.ACTIVE)
                .tokenFormatVersion("v1")
                .entropyBits(192)
                .expiresAt(LocalDateTime.now().plusDays(30))
                .createdAt(LocalDateTime.now().minusDays(1))
                .updatedAt(LocalDateTime.now().minusDays(1))
                .build();
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("Immediate revocation sets status to REVOKED, captures reason and audit metadata")
    void testRevokeTokenSuccess() {
        when(tokenRepository.findByIdAndCompanyId(tokenId, companyId)).thenReturn(Optional.of(activeToken));
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(testCampaign));
        when(tokenRepository.saveAndFlush(any(ReferralTokenEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RevokeReferralTokenRequest request = RevokeReferralTokenRequest.builder()
                .reason("Token leaked in public forum")
                .reasonCode("COMPROMISED")
                .build();

        ReferralTokenDto result = tokenService.revokeToken(auth, companyId, tokenId, request);

        assertNotNull(result);
        assertEquals(TokenStatus.REVOKED, result.getStatus());
        assertTrue(result.isRevoked());
        assertFalse(result.isCurrentlyValid());
        assertNotNull(result.getRevokedAt());
        assertEquals("Token leaked in public forum", result.getRevocationReason());
        assertEquals("COMPROMISED", result.getRevocationReasonCode());

        verify(tokenRepository).saveAndFlush(any(ReferralTokenEntity.class));
        verify(auditService, atLeastOnce()).recordEvent(
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Revocation is idempotent: repeating revocation on an already REVOKED token preserves original state")
    void testRevokeTokenIdempotent() {
        LocalDateTime originalRevokedAt = LocalDateTime.now().minusHours(2);
        ReferralTokenEntity alreadyRevoked = activeToken.toBuilder()
                .status(TokenStatus.REVOKED)
                .revokedAt(originalRevokedAt)
                .revokedByUserId(99L)
                .revocationReason("Original reason")
                .revocationReasonCode("MANUAL_OVERRIDE")
                .build();

        when(tokenRepository.findByIdAndCompanyId(tokenId, companyId)).thenReturn(Optional.of(alreadyRevoked));
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(testCampaign));

        RevokeReferralTokenRequest request = RevokeReferralTokenRequest.builder()
                .reason("New attempt reason")
                .reasonCode("OTHER")
                .build();

        ReferralTokenDto result = tokenService.revokeToken(auth, companyId, tokenId, request);

        assertNotNull(result);
        assertEquals(TokenStatus.REVOKED, result.getStatus());
        assertEquals(originalRevokedAt, result.getRevokedAt(), "Original revocation timestamp must be preserved");
        assertEquals("Original reason", result.getRevocationReason(), "Original reason must be preserved");
        assertEquals(99L, result.getRevokedByUserId());

        // Verify no duplicate database save occurred
        verify(tokenRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Extend expiration of active token updates expiration timestamp")
    void testExtendExpirationActiveToken() {
        when(tokenRepository.findByIdAndCompanyId(tokenId, companyId)).thenReturn(Optional.of(activeToken));
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(testCampaign));
        when(tokenRepository.saveAndFlush(any(ReferralTokenEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LocalDateTime newExpiresAt = LocalDateTime.now().plusDays(45);
        ExtendTokenExpirationRequest request = ExtendTokenExpirationRequest.builder()
                .newExpiresAt(newExpiresAt)
                .extensionReason("Extending summer recruitment drive")
                .build();

        ReferralTokenDto result = tokenService.extendTokenExpiration(auth, companyId, tokenId, request);

        assertNotNull(result);
        assertEquals(newExpiresAt, result.getExpiresAt());
        assertEquals(TokenStatus.ACTIVE, result.getStatus());
        assertTrue(result.isCurrentlyValid());

        verify(tokenRepository).saveAndFlush(any(ReferralTokenEntity.class));
    }

    @Test
    @DisplayName("Extend expiration of EXPIRED token reactivates it to ACTIVE")
    void testExtendExpirationExpiredTokenReactivates() {
        ReferralTokenEntity expiredToken = activeToken.toBuilder()
                .status(TokenStatus.EXPIRED)
                .expiresAt(LocalDateTime.now().minusDays(2))
                .build();

        when(tokenRepository.findByIdAndCompanyId(tokenId, companyId)).thenReturn(Optional.of(expiredToken));
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(testCampaign));
        when(tokenRepository.saveAndFlush(any(ReferralTokenEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LocalDateTime newExpiresAt = LocalDateTime.now().plusDays(20);
        ExtendTokenExpirationRequest request = ExtendTokenExpirationRequest.builder()
                .newExpiresAt(newExpiresAt)
                .extensionReason("Reopening hiring window")
                .build();

        ReferralTokenDto result = tokenService.extendTokenExpiration(auth, companyId, tokenId, request);

        assertNotNull(result);
        assertEquals(TokenStatus.ACTIVE, result.getStatus(), "Expired token must be reactivated to ACTIVE upon extension to future");
        assertEquals(newExpiresAt, result.getExpiresAt());
        assertFalse(result.isExpired());
        assertTrue(result.isCurrentlyValid());
    }

    @Test
    @DisplayName("Attempting to extend expiration of a REVOKED token is strictly rejected")
    void testExtendExpirationRevokedTokenFails() {
        ReferralTokenEntity revokedToken = activeToken.toBuilder()
                .status(TokenStatus.REVOKED)
                .revokedAt(LocalDateTime.now().minusDays(1))
                .build();

        when(tokenRepository.findByIdAndCompanyId(tokenId, companyId)).thenReturn(Optional.of(revokedToken));

        ExtendTokenExpirationRequest request = ExtendTokenExpirationRequest.builder()
                .newExpiresAt(LocalDateTime.now().plusDays(10))
                .build();

        ReferralDomainException ex = assertThrows(ReferralDomainException.class,
                () -> tokenService.extendTokenExpiration(auth, companyId, tokenId, request));

        assertTrue(ex.getMessage().contains("revoked"), "Exception message must state token is revoked");
        verify(tokenRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Extending expiration to a past timestamp is rejected")
    void testExtendExpirationPastDateFails() {
        when(tokenRepository.findByIdAndCompanyId(tokenId, companyId)).thenReturn(Optional.of(activeToken));

        ExtendTokenExpirationRequest request = ExtendTokenExpirationRequest.builder()
                .newExpiresAt(LocalDateTime.now().minusHours(1))
                .build();

        assertThrows(ReferralValidationException.class,
                () -> tokenService.extendTokenExpiration(auth, companyId, tokenId, request));
        verify(tokenRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Extending expiration beyond 365 days max validity limit is rejected")
    void testExtendExpirationBeyondMaxLimitFails() {
        when(tokenRepository.findByIdAndCompanyId(tokenId, companyId)).thenReturn(Optional.of(activeToken));

        ExtendTokenExpirationRequest request = ExtendTokenExpirationRequest.builder()
                .newExpiresAt(LocalDateTime.now().plusDays(370))
                .build();

        assertThrows(ReferralValidationException.class,
                () -> tokenService.extendTokenExpiration(auth, companyId, tokenId, request));
        verify(tokenRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("sweepExpiredTokens invokes repository batch update and returns count")
    void testSweepExpiredTokens() {
        when(tokenRepository.markExpiredTokens(eq(TokenStatus.ACTIVE), eq(TokenStatus.EXPIRED), any(LocalDateTime.class)))
                .thenReturn(5);

        int swept = tokenService.sweepExpiredTokens();

        assertEquals(5, swept);
        verify(tokenRepository).markExpiredTokens(eq(TokenStatus.ACTIVE), eq(TokenStatus.EXPIRED), any(LocalDateTime.class));
    }

    @Test
    @DisplayName("Public token resolution for REVOKED token returns invalidReason = REVOKED")
    void testResolvePublicTokenRevoked() {
        String tokenVal = "ref_RevokedPublicToken123456789012";
        ReferralTokenEntity revokedToken = activeToken.toBuilder()
                .tokenValue(tokenVal)
                .status(TokenStatus.REVOKED)
                .revokedAt(LocalDateTime.now().minusDays(1))
                .revocationReason("Abuse detected")
                .build();

        when(tokenRepository.findByTokenValue(tokenVal)).thenReturn(Optional.of(revokedToken));
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(testCampaign));

        PublicReferralTokenResolutionDto resolution = tokenService.resolvePublicToken(tokenVal);

        assertNotNull(resolution);
        assertEquals(tokenVal, resolution.getTokenValue());
        assertFalse(resolution.isActive());
        assertFalse(resolution.isValid());
        assertEquals("REVOKED", resolution.getStatus());
        assertEquals("REVOKED", resolution.getInvalidReason());
    }

    @Test
    @DisplayName("Public token resolution for past expiration returns invalidReason = EXPIRED")
    void testResolvePublicTokenExpiredByTimestamp() {
        String tokenVal = "ref_ExpiredPublicToken123456789012";
        ReferralTokenEntity expiredToken = activeToken.toBuilder()
                .tokenValue(tokenVal)
                .status(TokenStatus.ACTIVE) // Even if stored status is ACTIVE
                .expiresAt(LocalDateTime.now().minusMinutes(5)) // past timestamp!
                .build();

        when(tokenRepository.findByTokenValue(tokenVal)).thenReturn(Optional.of(expiredToken));
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(testCampaign));

        PublicReferralTokenResolutionDto resolution = tokenService.resolvePublicToken(tokenVal);

        assertNotNull(resolution);
        assertEquals(tokenVal, resolution.getTokenValue());
        assertFalse(resolution.isActive());
        assertFalse(resolution.isValid());
        assertEquals("EXPIRED", resolution.getStatus());
        assertEquals("EXPIRED", resolution.getInvalidReason());
    }

    @Test
    @DisplayName("Public token resolution for inactive campaign returns invalidReason = CAMPAIGN_INACTIVE")
    void testResolvePublicTokenCampaignInactive() {
        String tokenVal = "ref_CampaignClosedToken1234567890";
        ReferralCampaignEntity closedCampaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .campaignCode("ENG-2026")
                .name("Engineering Referral Campaign")
                .status(ReferralCampaignStatus.ARCHIVED)
                .build();

        when(tokenRepository.findByTokenValue(tokenVal)).thenReturn(Optional.of(activeToken));
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(closedCampaign));

        PublicReferralTokenResolutionDto resolution = tokenService.resolvePublicToken(tokenVal);

        assertNotNull(resolution);
        assertFalse(resolution.isActive());
        assertFalse(resolution.isValid());
        assertEquals("CAMPAIGN_INACTIVE", resolution.getInvalidReason());
    }
}

