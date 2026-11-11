package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.GenerateReferralTokenRequest;
import com.hyrrapp.modules.referral.dto.PublicReferralTokenResolutionDto;
import com.hyrrapp.modules.referral.dto.ReferralTokenDto;
import com.hyrrapp.modules.referral.dto.RevokeReferralTokenRequest;
import com.hyrrapp.modules.referral.dto.ExtendTokenExpirationRequest;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.model.TokenScope;
import com.hyrrapp.modules.referral.model.TokenStatus;
import com.hyrrapp.modules.referral.service.ReferralTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 13 & 14: Referral Token Controller Tests")
class ReferralTokenControllerTest {

    @Mock
    private ReferralTokenService tokenService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        ReferralTokenController controller = new ReferralTokenController(tokenService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/referrals/campaigns/{campaignId}/tokens - Returns 201 Created")
    void testGenerateTokenSuccess() throws Exception {
        Long campaignId = 10L;
        ReferralTokenDto tokenDto = ReferralTokenDto.builder()
                .id(100L)
                .tokenValue("ref_SampleToken12345678901234567890")
                .companyId(1L)
                .campaignId(campaignId)
                .campaignCode("CAMP-10")
                .campaignName("Engineering Hiring Drive")
                .tokenScope(TokenScope.CAMPAIGN)
                .status(TokenStatus.ACTIVE)
                .entropyBits(192)
                .tokenFormatVersion("v1")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(tokenService.generateToken(any(), any(), eq(campaignId), any(GenerateReferralTokenRequest.class)))
                .thenReturn(tokenDto);

        GenerateReferralTokenRequest request = GenerateReferralTokenRequest.builder()
                .reuseExistingActive(true)
                .build();

        mockMvc.perform(post("/api/v1/referrals/campaigns/{campaignId}/tokens", campaignId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(100L))
                .andExpect(jsonPath("$.data.tokenValue").value("ref_SampleToken12345678901234567890"))
                .andExpect(jsonPath("$.data.tokenScope").value("CAMPAIGN"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.entropyBits").value(192));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/campaigns/{campaignId}/tokens - Returns 200 OK")
    void testGetTokensForCampaign() throws Exception {
        Long campaignId = 10L;
        ReferralTokenDto tokenDto = ReferralTokenDto.builder()
                .id(101L)
                .tokenValue("ref_SampleTokenList1234567890123456")
                .companyId(1L)
                .campaignId(campaignId)
                .tokenScope(TokenScope.CAMPAIGN)
                .status(TokenStatus.ACTIVE)
                .entropyBits(192)
                .build();

        when(tokenService.getTokensForCampaign(any(), any(), eq(campaignId), isNull()))
                .thenReturn(List.of(tokenDto));

        mockMvc.perform(get("/api/v1/referrals/campaigns/{campaignId}/tokens", campaignId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(101L))
                .andExpect(jsonPath("$.data[0].tokenValue").value("ref_SampleTokenList1234567890123456"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/tokens/{tokenId} - Returns 200 OK")
    void testGetTokenByIdSuccess() throws Exception {
        Long tokenId = 105L;
        ReferralTokenDto tokenDto = ReferralTokenDto.builder()
                .id(tokenId)
                .tokenValue("ref_SampleTokenById1234567890123456")
                .companyId(1L)
                .campaignId(10L)
                .tokenScope(TokenScope.CAMPAIGN)
                .status(TokenStatus.ACTIVE)
                .entropyBits(192)
                .build();

        when(tokenService.getTokenById(any(), any(), eq(tokenId))).thenReturn(tokenDto);

        mockMvc.perform(get("/api/v1/referrals/tokens/{tokenId}", tokenId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(tokenId))
                .andExpect(jsonPath("$.data.tokenValue").value("ref_SampleTokenById1234567890123456"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/tokens/{tokenId} - Returns 404 when not found")
    void testGetTokenByIdNotFound() throws Exception {
        Long tokenId = 9999L;
        when(tokenService.getTokenById(any(), any(), eq(tokenId)))
                .thenThrow(new ReferralNotFoundException("Referral token not found: " + tokenId));

        mockMvc.perform(get("/api/v1/referrals/tokens/{tokenId}", tokenId))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/v1/referrals/tokens/resolve/{tokenValue} - Public endpoint returns 200 OK")
    void testResolvePublicToken() throws Exception {
        String tokenVal = "ref_PublicResolution12345678901234";
        PublicReferralTokenResolutionDto resolutionDto = PublicReferralTokenResolutionDto.builder()
                .tokenValue(tokenVal)
                .tokenScope(TokenScope.CAMPAIGN)
                .campaignId(10L)
                .campaignName("Engineering Hiring Drive")
                .status("ACTIVE")
                .active(true)
                .valid(true)
                .build();

        when(tokenService.resolvePublicToken(eq(tokenVal))).thenReturn(resolutionDto);

        mockMvc.perform(get("/api/v1/referrals/tokens/resolve/{tokenValue}", tokenVal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.tokenValue").value(tokenVal))
                .andExpect(jsonPath("$.data.campaignId").value(10L))
                .andExpect(jsonPath("$.data.campaignName").value("Engineering Hiring Drive"))
                .andExpect(jsonPath("$.data.active").value(true))
                .andExpect(jsonPath("$.data.valid").value(true));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/campaigns/{campaignId}/tokens - Returns 403 Forbidden on access denied")
    void testGenerateTokenAccessDenied() throws Exception {
        Long campaignId = 10L;
        when(tokenService.generateToken(any(), any(), eq(campaignId), any(GenerateReferralTokenRequest.class)))
                .thenThrow(new ReferralAccessDeniedException("Missing REFERRAL_CAMPAIGN_MANAGE permission"));

        GenerateReferralTokenRequest request = GenerateReferralTokenRequest.builder().build();

        mockMvc.perform(post("/api/v1/referrals/campaigns/{campaignId}/tokens", campaignId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/v1/referrals/tokens/{tokenId}/revoke - Returns 200 OK with revoked token")
    void testRevokeTokenSuccess() throws Exception {
        Long tokenId = 10L;
        ReferralTokenDto revokedDto = ReferralTokenDto.builder()
                .id(tokenId)
                .tokenValue("ref_RevokedToken123456789012345678")
                .companyId(1L)
                .campaignId(50L)
                .status(TokenStatus.REVOKED)
                .revoked(true)
                .revocationReason("Compromised link")
                .revocationReasonCode("COMPROMISED")
                .revokedAt(LocalDateTime.now())
                .build();

        when(tokenService.revokeToken(any(), any(), eq(tokenId), any(RevokeReferralTokenRequest.class)))
                .thenReturn(revokedDto);

        RevokeReferralTokenRequest request = RevokeReferralTokenRequest.builder()
                .reason("Compromised link")
                .reasonCode("COMPROMISED")
                .build();

        mockMvc.perform(post("/api/v1/referrals/tokens/{tokenId}/revoke", tokenId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(tokenId))
                .andExpect(jsonPath("$.data.status").value("REVOKED"))
                .andExpect(jsonPath("$.data.revocationReason").value("Compromised link"))
                .andExpect(jsonPath("$.data.revocationReasonCode").value("COMPROMISED"));
    }

    @Test
    @DisplayName("PUT /api/v1/referrals/tokens/{tokenId}/expiration - Returns 200 OK with extended expiration")
    void testExtendTokenExpirationSuccess() throws Exception {
        Long tokenId = 10L;
        LocalDateTime futureDate = LocalDateTime.now().plusDays(30);
        ReferralTokenDto extendedDto = ReferralTokenDto.builder()
                .id(tokenId)
                .tokenValue("ref_ExtendedToken12345678901234567")
                .companyId(1L)
                .campaignId(50L)
                .status(TokenStatus.ACTIVE)
                .expiresAt(futureDate)
                .currentlyValid(true)
                .build();

        when(tokenService.extendTokenExpiration(any(), any(), eq(tokenId), any(ExtendTokenExpirationRequest.class)))
                .thenReturn(extendedDto);

        ExtendTokenExpirationRequest request = ExtendTokenExpirationRequest.builder()
                .newExpiresAt(futureDate)
                .extensionReason("Extending for another 30 days")
                .build();

        mockMvc.perform(put("/api/v1/referrals/tokens/{tokenId}/expiration", tokenId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(tokenId))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.currentlyValid").value(true));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/tokens/sweep-expired - Returns 200 OK with swept count")
    void testSweepExpiredTokensSuccess() throws Exception {
        when(tokenService.sweepExpiredTokens()).thenReturn(4);

        mockMvc.perform(post("/api/v1/referrals/tokens/sweep-expired"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.sweptCount").value(4));
    }
}
