package com.hyrrapp.modules.screening.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.screening.dto.*;
import com.hyrrapp.modules.screening.model.DomainClassification;
import com.hyrrapp.modules.screening.model.DomainIntelligenceSourceType;
import com.hyrrapp.modules.screening.model.ScreeningClassification;
import com.hyrrapp.modules.screening.model.ScreeningStatus;
import com.hyrrapp.modules.screening.service.AccountScreeningService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 22: Account Screening Controller Tests")
class AccountScreeningControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private AccountScreeningService accountScreeningService;

    @InjectMocks
    private AccountScreeningController accountScreeningController;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        mockMvc = MockMvcBuilders.standaloneSetup(accountScreeningController).build();
    }

    @Test
    @DisplayName("1. checkEmailDomain returns 200 and domain classification")
    void checkEmailDomain_success() throws Exception {
        EmailDomainClassificationDto dto = EmailDomainClassificationDto.builder()
                .domain("mailinator.com")
                .classification(DomainClassification.KNOWN_DISPOSABLE)
                .sourceType(DomainIntelligenceSourceType.APPROVED_LOCAL_LIST)
                .active(true)
                .explanation("Domain is a confirmed disposable inbox service")
                .build();

        when(accountScreeningService.checkEmailDomain(any(EmailDomainCheckRequest.class)))
                .thenReturn(dto);

        EmailDomainCheckRequest request = EmailDomainCheckRequest.builder()
                .email("test@mailinator.com")
                .build();

        mockMvc.perform(post("/api/v1/security/email-domain-checks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.domain").value("mailinator.com"))
                .andExpect(jsonPath("$.data.classification").value("KNOWN_DISPOSABLE"));
    }

    @Test
    @DisplayName("2. screenAccount returns 200 and screening case")
    void screenAccount_success() throws Exception {
        AccountScreeningCaseDto dto = AccountScreeningCaseDto.builder()
                .id(1L)
                .screeningReference("ASC-TEST-001")
                .subjectId(101L)
                .subjectEmail("candidate@test.com")
                .normalizedDomain("test.com")
                .screeningStatus(ScreeningStatus.COMPLETED)
                .overallClassification(ScreeningClassification.CLEAR)
                .screenedAt(LocalDateTime.now())
                .findings(Collections.emptyList())
                .build();

        when(accountScreeningService.screenAccount(any(), eq(101L), any()))
                .thenReturn(dto);

        AccountScreeningRequest request = AccountScreeningRequest.builder()
                .companyId(10L)
                .build();

        mockMvc.perform(post("/api/v1/accounts/101/screenings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.screeningReference").value("ASC-TEST-001"))
                .andExpect(jsonPath("$.data.overallClassification").value("CLEAR"));
    }

    @Test
    @DisplayName("3. getAccountScreenings returns paginated results")
    void getAccountScreenings_success() throws Exception {
        AccountScreeningCaseDto dto = AccountScreeningCaseDto.builder()
                .id(1L)
                .screeningReference("ASC-TEST-001")
                .subjectId(101L)
                .overallClassification(ScreeningClassification.CLEAR)
                .build();

        when(accountScreeningService.getAccountScreenings(any(), eq(101L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(dto)));

        mockMvc.perform(get("/api/v1/accounts/101/screenings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].screeningReference").value("ASC-TEST-001"));
    }

    @Test
    @DisplayName("4. screenCandidate returns 200 and screening case")
    void screenCandidate_success() throws Exception {
        AccountScreeningCaseDto dto = AccountScreeningCaseDto.builder()
                .id(2L)
                .screeningReference("ASC-CAND-002")
                .subjectId(202L)
                .overallClassification(ScreeningClassification.REVIEW_RECOMMENDED)
                .build();

        when(accountScreeningService.screenCandidate(any(), eq(202L), eq(10L), any()))
                .thenReturn(dto);

        AccountScreeningRequest request = AccountScreeningRequest.builder()
                .companyId(10L)
                .build();

        mockMvc.perform(post("/api/v1/candidates/202/screenings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.screeningReference").value("ASC-CAND-002"));
    }

    @Test
    @DisplayName("5. getFindingDetails returns individual finding")
    void getFindingDetails_success() throws Exception {
        ScreeningFindingDto finding = ScreeningFindingDto.builder()
                .id(55L)
                .reasonCode("DISPOSABLE_EMAIL_DOMAIN")
                .evidenceReference("DOMAIN:tempmail.com")
                .explanation("Domain is a known disposable provider")
                .build();

        when(accountScreeningService.getFindingById(any(), eq(55L)))
                .thenReturn(finding);

        mockMvc.perform(get("/api/v1/screening-findings/55"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.reasonCode").value("DISPOSABLE_EMAIL_DOMAIN"));
    }

    @Test
    @DisplayName("6. getCompanyOverview returns company metrics")
    void getCompanyOverview_success() throws Exception {
        CompanyScreeningOverviewDto overview = CompanyScreeningOverviewDto.builder()
                .companyId(10L)
                .totalScreeningsCount(45L)
                .clearScreeningsCount(38L)
                .elevatedConcernCount(2L)
                .build();

        when(accountScreeningService.getCompanyOverview(any(), eq(10L)))
                .thenReturn(overview);

        mockMvc.perform(get("/api/v1/screening/company/10/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalScreeningsCount").value(45));
    }

    @Test
    @DisplayName("7. getDomainClassifications returns paginated domains for admin")
    void getDomainClassifications_success() throws Exception {
        EmailDomainClassificationDto dto = EmailDomainClassificationDto.builder()
                .domain("guerrillamail.com")
                .classification(DomainClassification.KNOWN_DISPOSABLE)
                .build();

        when(accountScreeningService.getDomainClassifications(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(dto)));

        mockMvc.perform(get("/api/v1/admin/email-domains"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].domain").value("guerrillamail.com"));
    }
}

