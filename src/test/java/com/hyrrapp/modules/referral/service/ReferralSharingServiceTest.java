package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralShareInteractionEntity;
import com.hyrrapp.modules.referral.entity.ReferralTokenEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralShareInteractionRepository;
import com.hyrrapp.modules.referral.repository.ReferralTokenRepository;
import com.hyrrapp.modules.referral.service.impl.ReferralSharingServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralSharingServiceTest {

    @Mock
    private ReferralTokenRepository tokenRepository;

    @Mock
    private ReferralCampaignRepository campaignRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private ReferralShareInteractionRepository interactionRepository;

    @Mock
    private ReferralTenantIsolationService tenantIsolationService;

    @Mock
    private ReferralAuthorizationService authorizationService;

    @Mock
    private ReferralAuditService auditService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private ReferralSharingServiceImpl sharingService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal referrerPrincipal;
    private Long companyId;
    private Long campaignId;
    private Long tokenId;
    private ReferralCampaignEntity activeCampaign;
    private ReferralTokenEntity activeToken;

    @BeforeEach
    void setUp() {
        companyId = 100L;
        campaignId = 200L;
        tokenId = 500L;

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@company.com")
                .role(Role.COMPANY_ADMIN)
                .build();

        referrerPrincipal = UserPrincipal.builder()
                .id(99L)
                .email("referrer@company.com")
                .role(Role.USER)
                .build();

        activeCampaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .name("Engineering Referral Drive 2026")
                .campaignCode("REF-ENG-2026")
                .status(ReferralCampaignStatus.ACTIVE)
                .build();

        activeToken = ReferralTokenEntity.builder()
                .id(tokenId)
                .tokenValue("ref_AbC123Def456Ghi789Jkl012Mno345Pq")
                .companyId(companyId)
                .campaignId(campaignId)
                .tokenScope(TokenScope.CAMPAIGN)
                .status(TokenStatus.ACTIVE)
                .createdByUserId(99L)
                .createdAt(LocalDateTime.now().minusDays(1))
                .expiresAt(LocalDateTime.now().plusDays(29))
                .build();
    }

    @Test
    void testGetShareableLinksForAdminReturnsAllCompanyTokens() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);
        lenient().when(authorizationService.hasCompanyPermission(any(), any(), any())).thenReturn(true);
        when(tokenRepository.findByCompanyId(companyId)).thenReturn(List.of(activeToken));
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(activeCampaign));

        List<ShareableReferralLinkDto> result = sharingService.getShareableLinks(authentication, companyId, null, null);

        assertNotNull(result);
        assertEquals(1, result.size());
        ShareableReferralLinkDto link = result.get(0);
        assertEquals(tokenId, link.getTokenId());
        assertTrue(link.isShareable());
        assertNull(link.getUnshareableReason());
        assertTrue(link.getCanonicalUrl().contains("ref_AbC123Def456Ghi789Jkl012Mno345Pq"));
        assertEquals(7, link.getSupportedChannels().size());
    }

    @Test
    void testGetShareableLinksForStandardUserFiltersToOwnTokens() {
        when(authentication.getPrincipal()).thenReturn(referrerPrincipal);
        lenient().when(authorizationService.hasCompanyPermission(any(), any(), any())).thenReturn(true);

        ReferralTokenEntity otherUserToken = ReferralTokenEntity.builder()
                .id(501L)
                .tokenValue("ref_OtherUserToken1234567890123456789")
                .companyId(companyId)
                .campaignId(campaignId)
                .createdByUserId(888L) // different user
                .status(TokenStatus.ACTIVE)
                .build();

        when(tokenRepository.findByCompanyId(companyId)).thenReturn(List.of(activeToken, otherUserToken));
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(activeCampaign));

        List<ShareableReferralLinkDto> result = sharingService.getShareableLinks(authentication, companyId, null, null);

        assertEquals(1, result.size());
        assertEquals(tokenId, result.get(0).getTokenId());
    }

    @Test
    void testGetShareableLinksMarksExpiredTokensAsUnshareable() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);
        lenient().when(authorizationService.hasCompanyPermission(any(), any(), any())).thenReturn(true);

        ReferralTokenEntity expiredToken = activeToken.toBuilder()
                .expiresAt(LocalDateTime.now().minusHours(2))
                .status(TokenStatus.ACTIVE)
                .build();

        when(tokenRepository.findByCompanyId(companyId)).thenReturn(List.of(expiredToken));
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(activeCampaign));

        List<ShareableReferralLinkDto> result = sharingService.getShareableLinks(authentication, companyId, null, null);

        assertEquals(1, result.size());
        assertFalse(result.get(0).isShareable());
        assertEquals("TOKEN_EXPIRED", result.get(0).getUnshareableReason());
    }

    @Test
    void testGetSharingPayloadSuccess() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);
        lenient().when(authorizationService.hasCompanyPermission(any(), any(), any())).thenReturn(true);
        when(tokenRepository.findByIdAndCompanyId(tokenId, companyId)).thenReturn(Optional.of(activeToken));
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(activeCampaign));
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(Company.builder().id(companyId).name("Acme Tech").build()));

        ReferralSharingPayloadDto payload = sharingService.getSharingPayload(authentication, companyId, tokenId);

        assertNotNull(payload);
        assertEquals(tokenId, payload.getTokenId());
        assertTrue(payload.isShareable());
        assertEquals("Acme Tech", payload.getCompanyDisplayName());
        assertTrue(payload.getSuggestedSubject().contains("Acme Tech"));
        assertTrue(payload.getSuggestedMessage().contains(activeToken.getTokenValue()));

        // Verify channel URLs
        Map<String, String> channelUrls = payload.getChannelUrls();
        assertNotNull(channelUrls);
        assertTrue(channelUrls.containsKey("whatsapp"));
        assertTrue(channelUrls.get("whatsapp").startsWith("https://api.whatsapp.com/send?text="));
        assertTrue(channelUrls.containsKey("telegram"));
        assertTrue(channelUrls.get("telegram").startsWith("https://t.me/share/url?url="));
        assertTrue(channelUrls.containsKey("linkedin"));
        assertTrue(channelUrls.get("linkedin").startsWith("https://www.linkedin.com/sharing/share-offsite/?url="));
        assertTrue(channelUrls.containsKey("email"));
        assertTrue(channelUrls.get("email").startsWith("mailto:?subject="));
    }

    @Test
    void testGetSharingPayloadRejectsRevokedToken() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);
        lenient().when(authorizationService.hasCompanyPermission(any(), any(), any())).thenReturn(true);

        ReferralTokenEntity revokedToken = activeToken.toBuilder()
                .status(TokenStatus.REVOKED)
                .revokedAt(LocalDateTime.now().minusHours(1))
                .build();

        when(tokenRepository.findByIdAndCompanyId(tokenId, companyId)).thenReturn(Optional.of(revokedToken));

        ReferralDomainException ex = assertThrows(ReferralDomainException.class, () ->
                sharingService.getSharingPayload(authentication, companyId, tokenId));

        assertEquals("REF-SHARE-REVOKED", ex.getRuleId());
        assertEquals(ReferralErrorCode.INVALID_STATUS_TRANSITION.name(), ex.getErrorCode());
    }

    @Test
    void testGetSharingPayloadRejectsExpiredToken() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);
        lenient().when(authorizationService.hasCompanyPermission(any(), any(), any())).thenReturn(true);

        ReferralTokenEntity expiredToken = activeToken.toBuilder()
                .expiresAt(LocalDateTime.now().minusDays(1))
                .build();

        when(tokenRepository.findByIdAndCompanyId(tokenId, companyId)).thenReturn(Optional.of(expiredToken));

        ReferralDomainException ex = assertThrows(ReferralDomainException.class, () ->
                sharingService.getSharingPayload(authentication, companyId, tokenId));

        assertEquals("REF-SHARE-EXPIRED", ex.getRuleId());
        assertEquals(ReferralErrorCode.REFERRAL_LINK_EXPIRED.name(), ex.getErrorCode());
    }

    @Test
    void testGetSharingPayloadRejectsInactiveCampaign() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);
        lenient().when(authorizationService.hasCompanyPermission(any(), any(), any())).thenReturn(true);

        ReferralCampaignEntity pausedCampaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .name("Engineering Referral Drive 2026")
                .campaignCode("REF-ENG-2026")
                .status(ReferralCampaignStatus.PAUSED)
                .build();

        when(tokenRepository.findByIdAndCompanyId(tokenId, companyId)).thenReturn(Optional.of(activeToken));
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(pausedCampaign));

        ReferralDomainException ex = assertThrows(ReferralDomainException.class, () ->
                sharingService.getSharingPayload(authentication, companyId, tokenId));

        assertEquals("REF-SHARE-CAMPAIGN-INACTIVE", ex.getRuleId());
        assertEquals(ReferralErrorCode.INACTIVE_CAMPAIGN.name(), ex.getErrorCode());
    }

    @Test
    void testGetSharingPayloadRejectsUnauthorizedCallerForOtherUserToken() {
        when(authentication.getPrincipal()).thenReturn(referrerPrincipal); // User id 99
        lenient().when(authorizationService.hasCompanyPermission(any(), any(), any())).thenReturn(true);

        ReferralTokenEntity otherToken = activeToken.toBuilder()
                .createdByUserId(777L) // owned by user 777
                .build();

        when(tokenRepository.findByIdAndCompanyId(tokenId, companyId)).thenReturn(Optional.of(otherToken));

        assertThrows(ReferralAccessDeniedException.class, () ->
                sharingService.getSharingPayload(authentication, companyId, tokenId));
    }

    @Test
    void testRecordShareInteractionSuccess() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);
        lenient().when(authorizationService.hasCompanyPermission(any(), any(), any())).thenReturn(true);
        when(tokenRepository.findByIdAndCompanyId(tokenId, companyId)).thenReturn(Optional.of(activeToken));

        RecordShareInteractionRequest request = RecordShareInteractionRequest.builder()
                .channel(SharingChannel.WHATSAPP)
                .outcome(ShareInteractionOutcome.HANDOFF_INITIATED)
                .idempotencyKey("idem-share-1234")
                .build();

        when(interactionRepository.findByCompanyIdAndIdempotencyKey(companyId, "idem-share-1234"))
                .thenReturn(Optional.empty());

        ReferralShareInteractionEntity savedEntity = ReferralShareInteractionEntity.builder()
                .id(901L)
                .tokenId(tokenId)
                .companyId(companyId)
                .campaignId(campaignId)
                .actorUserId(adminPrincipal.getId())
                .channel(SharingChannel.WHATSAPP)
                .outcome(ShareInteractionOutcome.HANDOFF_INITIATED)
                .idempotencyKey("idem-share-1234")
                .createdAt(LocalDateTime.now())
                .build();

        when(interactionRepository.save(any())).thenReturn(savedEntity);

        ReferralShareInteractionDto result = sharingService.recordShareInteraction(
                authentication, companyId, tokenId, request, "Mozilla/5.0", "192.168.1.1");

        assertNotNull(result);
        assertEquals(901L, result.getId());
        assertEquals(SharingChannel.WHATSAPP, result.getChannel());
        assertEquals(ShareInteractionOutcome.HANDOFF_INITIATED, result.getOutcome());
        verify(interactionRepository, times(1)).save(any());
        verify(auditService, times(1)).recordEvent(any(), eq(ReferralAuditEventType.REFERRAL_LINK_SHARED), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void testRecordShareInteractionIdempotencyReturnsExistingWithoutSaving() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);
        lenient().when(authorizationService.hasCompanyPermission(any(), any(), any())).thenReturn(true);
        when(tokenRepository.findByIdAndCompanyId(tokenId, companyId)).thenReturn(Optional.of(activeToken));

        RecordShareInteractionRequest request = RecordShareInteractionRequest.builder()
                .channel(SharingChannel.COPY_LINK)
                .outcome(ShareInteractionOutcome.COPIED)
                .idempotencyKey("duplicate-idem-key")
                .build();

        ReferralShareInteractionEntity existing = ReferralShareInteractionEntity.builder()
                .id(888L)
                .tokenId(tokenId)
                .companyId(companyId)
                .campaignId(campaignId)
                .actorUserId(adminPrincipal.getId())
                .channel(SharingChannel.COPY_LINK)
                .outcome(ShareInteractionOutcome.COPIED)
                .idempotencyKey("duplicate-idem-key")
                .createdAt(LocalDateTime.now().minusMinutes(5))
                .build();

        when(interactionRepository.findByCompanyIdAndIdempotencyKey(companyId, "duplicate-idem-key"))
                .thenReturn(Optional.of(existing));

        ReferralShareInteractionDto result = sharingService.recordShareInteraction(
                authentication, companyId, tokenId, request, "Mozilla/5.0", "127.0.0.1");

        assertNotNull(result);
        assertEquals(888L, result.getId());
        verify(interactionRepository, never()).save(any());
        verify(auditService, never()).recordEvent(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void testGetShareInteractionSummaryComputesCounts() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);
        lenient().when(authorizationService.hasCompanyPermission(any(), any(), any())).thenReturn(true);
        when(tokenRepository.findByIdAndCompanyId(tokenId, companyId)).thenReturn(Optional.of(activeToken));

        List<ReferralShareInteractionEntity> interactions = List.of(
                ReferralShareInteractionEntity.builder().channel(SharingChannel.COPY_LINK).outcome(ShareInteractionOutcome.COPIED).createdAt(LocalDateTime.now().minusHours(2)).build(),
                ReferralShareInteractionEntity.builder().channel(SharingChannel.WHATSAPP).outcome(ShareInteractionOutcome.HANDOFF_INITIATED).createdAt(LocalDateTime.now().minusHours(1)).build(),
                ReferralShareInteractionEntity.builder().channel(SharingChannel.WHATSAPP).outcome(ShareInteractionOutcome.HANDOFF_INITIATED).createdAt(LocalDateTime.now().minusMinutes(30)).build()
        );

        when(interactionRepository.findByTokenIdAndCompanyIdOrderByCreatedAtDesc(tokenId, companyId))
                .thenReturn(interactions);

        ShareInteractionSummaryDto summary = sharingService.getShareInteractionSummary(authentication, companyId, tokenId);

        assertNotNull(summary);
        assertEquals(tokenId, summary.getTokenId());
        assertEquals(3, summary.getTotalInteractions());
        assertEquals(1L, summary.getChannelCounts().get(SharingChannel.COPY_LINK));
        assertEquals(2L, summary.getChannelCounts().get(SharingChannel.WHATSAPP));
        assertEquals(0L, summary.getChannelCounts().get(SharingChannel.TELEGRAM));
        assertEquals(1L, summary.getOutcomeCounts().get(ShareInteractionOutcome.COPIED));
        assertEquals(2L, summary.getOutcomeCounts().get(ShareInteractionOutcome.HANDOFF_INITIATED));
    }
}
