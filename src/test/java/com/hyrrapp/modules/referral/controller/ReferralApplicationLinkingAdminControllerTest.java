package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.linking.controller.ReferralApplicationLinkingAdminController;
import com.hyrrapp.modules.referral.linking.dto.LinkageConflictDto;
import com.hyrrapp.modules.referral.linking.dto.LinkageHistoryDto;
import com.hyrrapp.modules.referral.linking.dto.ReferralApplicationLinkageDto;
import com.hyrrapp.modules.referral.linking.dto.ResolveLinkageConflictRequest;
import com.hyrrapp.modules.referral.linking.model.LinkageConflictStatus;
import com.hyrrapp.modules.referral.linking.model.LinkageConflictType;
import com.hyrrapp.modules.referral.linking.model.LinkageResolutionDecision;
import com.hyrrapp.modules.referral.linking.service.ReferralApplicationLinkingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 30: Referral Application Linking Admin Controller Tests")
class ReferralApplicationLinkingAdminControllerTest {

    @Mock
    private ReferralApplicationLinkingService linkingService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private UserPrincipal testAdmin;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        testAdmin = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testAdmin, null, testAdmin.getAuthorities())
        );

        ReferralApplicationLinkingAdminController controller = new ReferralApplicationLinkingAdminController(linkingService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/admin/referral-application-linking/conflicts/company/{companyId} returns conflicts")
    void testGetPendingConflicts() throws Exception {
        LinkageConflictDto conflict = LinkageConflictDto.builder()
                .id(10L)
                .conflictReference("CNF-REF-10")
                .jobApplicationId(501L)
                .companyId(10L)
                .conflictType(LinkageConflictType.EXISTING_AUTHORITATIVE_ATTRIBUTION)
                .conflictStatus(LinkageConflictStatus.PENDING_REVIEW)
                .build();

        when(linkingService.getPendingConflictsForCompany(eq(10L), any()))
                .thenReturn(List.of(conflict));

        mockMvc.perform(get("/api/v1/admin/referral-application-linking/conflicts/company/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].conflictReference").value("CNF-REF-10"));
    }

    @Test
    @DisplayName("POST /api/v1/admin/referral-application-linking/conflicts/{conflictId}/resolve resolves conflict")
    void testResolveConflict() throws Exception {
        ResolveLinkageConflictRequest req = ResolveLinkageConflictRequest.builder()
                .resolutionDecision(LinkageResolutionDecision.PRESERVE_EXISTING)
                .resolutionReason("Original referrer confirmed genuine")
                .build();

        ReferralApplicationLinkageDto dto = ReferralApplicationLinkageDto.builder()
                .id(888L)
                .linkageReference("LNK-PRESERVED")
                .build();

        when(linkingService.resolveLinkageConflict(eq(10L), any(ResolveLinkageConflictRequest.class), any()))
                .thenReturn(dto);

        mockMvc.perform(post("/api/v1/admin/referral-application-linking/conflicts/10/resolve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.linkageReference").value("LNK-PRESERVED"));
    }

    @Test
    @DisplayName("GET /api/v1/admin/referral-application-linking/history/{linkageId} returns audit history")
    void testGetLinkageHistory() throws Exception {
        LinkageHistoryDto history = LinkageHistoryDto.builder()
                .id(1L)
                .linkageId(888L)
                .actionType("CREATED")
                .changeReason("Candidate applied with referral")
                .createdAt(LocalDateTime.now())
                .build();

        when(linkingService.getLinkageHistory(eq(888L), any()))
                .thenReturn(List.of(history));

        mockMvc.perform(get("/api/v1/admin/referral-application-linking/history/888"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].actionType").value("CREATED"));
    }
}

