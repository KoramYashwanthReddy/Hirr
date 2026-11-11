package com.hyrrapp.modules.referral.privacy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.event.catalog.DataSensitivity;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.referral.privacy.classification.ReferralDataClassification;
import com.hyrrapp.modules.referral.privacy.controller.ReferralPrivacyCandidateController;
import com.hyrrapp.modules.referral.privacy.dto.ReferralDataClassificationDto;
import com.hyrrapp.modules.referral.privacy.dto.ReferralPrivacyRequestDto;
import com.hyrrapp.modules.referral.privacy.dto.SubmitReferralPrivacyRequest;
import com.hyrrapp.modules.referral.privacy.enums.ReferralPrivacyRequestStatus;
import com.hyrrapp.modules.referral.privacy.enums.ReferralPrivacyRequestType;
import com.hyrrapp.modules.referral.privacy.service.ReferralPrivacyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 95: Referral Privacy Candidate Controller Tests")
class ReferralPrivacyCandidateControllerTest {

    @Mock
    private ReferralPrivacyService privacyService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ReferralPrivacyCandidateController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private User testCandidate;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();

        testCandidate = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .firstName("Candidate")
                .lastName("One")
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/referrals/privacy/requests - Submits candidate privacy request")
    void submitPrivacyRequest_success() throws Exception {
        SubmitReferralPrivacyRequest req = SubmitReferralPrivacyRequest.builder()
                .requestType(ReferralPrivacyRequestType.CANDIDATE_ERASURE)
                .companyId(10L)
                .reason("GDPR Right to erasure")
                .idempotencyKey("IDEM-001")
                .build();

        ReferralPrivacyRequestDto dto = ReferralPrivacyRequestDto.builder()
                .id(1L)
                .requestRef("REQ-PRV-ABCD1234")
                .requestType(ReferralPrivacyRequestType.CANDIDATE_ERASURE)
                .status(ReferralPrivacyRequestStatus.COMPLETED)
                .candidateUserId(101L)
                .candidateEmail("candidate@example.com")
                .companyId(10L)
                .anonymizedRecordsCount(1)
                .purgedFilesCount(2)
                .createdAt(LocalDateTime.now())
                .completedAt(LocalDateTime.now())
                .build();

        when(privacyService.submitPrivacyRequest(any(SubmitReferralPrivacyRequest.class), any()))
                .thenReturn(dto);

        Authentication auth = mock(Authentication.class);
        when(auth.getName()).thenReturn("candidate@example.com");

        mockMvc.perform(post("/api/v1/referrals/privacy/requests")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.requestRef").value("REQ-PRV-ABCD1234"))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.anonymizedRecordsCount").value(1))
                .andExpect(jsonPath("$.data.purgedFilesCount").value(2));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/privacy/requests - Retrieves candidate's privacy requests")
    void getMyPrivacyRequests_success() throws Exception {
        Authentication auth = mock(Authentication.class);
        when(auth.getName()).thenReturn("candidate@example.com");
        when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(testCandidate));

        ReferralPrivacyRequestDto dto = ReferralPrivacyRequestDto.builder()
                .id(1L)
                .requestRef("REQ-PRV-1111")
                .requestType(ReferralPrivacyRequestType.CANDIDATE_ERASURE)
                .status(ReferralPrivacyRequestStatus.COMPLETED)
                .candidateUserId(101L)
                .build();

        Page<ReferralPrivacyRequestDto> page = new PageImpl<>(List.of(dto));
        when(privacyService.getCandidatePrivacyRequests(eq(101L), any(), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/referrals/privacy/requests")
                        .principal(auth)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].requestRef").value("REQ-PRV-1111"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/privacy/classification-catalog - Returns full data classification list")
    void getClassificationCatalog_success() throws Exception {
        ReferralDataClassificationDto catDto = ReferralDataClassificationDto.builder()
                .categoryCode("CANDIDATE_SUBMISSION_PII")
                .sensitivity(DataSensitivity.CONFIDENTIAL)
                .storageLocation("PostgreSQL referral_submissions")
                .purposeOfProcessing("Referral job matching")
                .build();

        when(privacyService.getClassificationCatalog()).thenReturn(List.of(catDto));

        mockMvc.perform(get("/api/v1/referrals/privacy/classification-catalog"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].categoryCode").value("CANDIDATE_SUBMISSION_PII"));
    }
}

