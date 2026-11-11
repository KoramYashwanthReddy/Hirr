package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ResumeProcessingIntegrationStatus;
import com.hyrrapp.modules.referral.service.ReferralResumeIntelligenceService;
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
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 28: Referral Resume Intelligence Controller Tests")
class ReferralResumeIntelligenceControllerTest {

    @Mock
    private ReferralResumeIntelligenceService referralResumeIntelligenceService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private UserPrincipal testPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        testPrincipal = UserPrincipal.builder()
                .id(42L)
                .email("test@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testPrincipal, null, testPrincipal.getAuthorities())
        );

        ReferralResumeIntelligenceController controller = new ReferralResumeIntelligenceController(referralResumeIntelligenceService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/referral/resume-intelligence/status/{submissionId} - Returns processing status")
    void shouldGetReferralResumeStatus() throws Exception {
        ResumeProcessingStatusDto dto = ResumeProcessingStatusDto.builder()
                .submissionId(10L)
                .candidateUserId(42L)
                .companyId(5L)
                .documentId(101L)
                .resumeVersion(2)
                .processingJobId("JOB-12345")
                .status(ResumeProcessingIntegrationStatus.COMPLETED)
                .progressPercentage(100)
                .currentStage("COMPLETED")
                .canonicalSkillsCount(15)
                .qualityScore(91.5)
                .canRetry(false)
                .isActive(true)
                .lastProcessedAt(LocalDateTime.now())
                .build();

        when(referralResumeIntelligenceService.getReferralResumeStatus(eq(10L), any()))
                .thenReturn(dto);

        mockMvc.perform(get("/api/v1/referral/resume-intelligence/status/10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.submissionId").value(10))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.progressPercentage").value(100))
                .andExpect(jsonPath("$.data.canonicalSkillsCount").value(15));
    }

    @Test
    @DisplayName("GET /api/v1/referral/resume-intelligence/profile/{submissionId} - Returns extracted structured profile")
    void shouldGetReferralResumeProfile() throws Exception {
        ExtractedResumeProfileDto profile = ExtractedResumeProfileDto.builder()
                .submissionId(10L)
                .candidateUserId(42L)
                .companyId(5L)
                .documentId(101L)
                .resumeVersion(1)
                .fullName("Sarah Connor")
                .email("sarah@example.com")
                .phone("+1 555-0144")
                .location("Los Angeles, CA")
                .qualityScore(94.0)
                .workExperiences(List.of(Map.of("company", "Cyberdyne Systems", "title", "Principal Architect")))
                .qualifications(List.of(Map.of("status", "EXTRACTED", "educationRecordsCount", 2)))
                .skills(List.of(NormalizedSkillDto.builder().name("Java").category("LANGUAGE").build()))
                .build();

        when(referralResumeIntelligenceService.getReferralResumeProfile(eq(10L), any()))
                .thenReturn(profile);

        mockMvc.perform(get("/api/v1/referral/resume-intelligence/profile/10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.fullName").value("Sarah Connor"))
                .andExpect(jsonPath("$.data.email").value("sarah@example.com"))
                .andExpect(jsonPath("$.data.qualityScore").value(94.0));
    }

    @Test
    @DisplayName("GET /api/v1/referral/resume-intelligence/skills/{submissionId} - Returns normalized canonical skills")
    void shouldGetReferralResumeSkills() throws Exception {
        List<NormalizedSkillDto> skills = List.of(
                NormalizedSkillDto.builder()
                        .canonicalId("skill_java")
                        .name("Java")
                        .category("LANGUAGE")
                        .confidenceScore(1.0)
                        .synonyms(List.of("Core Java"))
                        .complementarySkills(List.of("Spring Boot", "PostgreSQL"))
                        .build(),
                NormalizedSkillDto.builder()
                        .canonicalId("skill_spring_boot")
                        .name("Spring Boot")
                        .category("FRAMEWORK")
                        .confidenceScore(0.95)
                        .build()
        );

        when(referralResumeIntelligenceService.getReferralResumeSkills(eq(10L), any()))
                .thenReturn(skills);

        mockMvc.perform(get("/api/v1/referral/resume-intelligence/skills/10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].canonicalId").value("skill_java"))
                .andExpect(jsonPath("$.data[0].category").value("LANGUAGE"))
                .andExpect(jsonPath("$.data[1].name").value("Spring Boot"));
    }

    @Test
    @DisplayName("POST /api/v1/referral/resume-intelligence/reprocess/{submissionId} - Schedules reprocessing")
    void shouldReprocessReferralResume() throws Exception {
        ResumeProcessingStatusDto updated = ResumeProcessingStatusDto.builder()
                .submissionId(10L)
                .status(ResumeProcessingIntegrationStatus.RETRY_PENDING)
                .canRetry(false)
                .build();

        when(referralResumeIntelligenceService.reprocessReferralResume(eq(10L), any(), any()))
                .thenReturn(updated);

        ReprocessResumeRequest req = ReprocessResumeRequest.builder()
                .reason("Recruiter requested latest extraction")
                .build();

        mockMvc.perform(post("/api/v1/referral/resume-intelligence/reprocess/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("RETRY_PENDING"));
    }

    @Test
    @DisplayName("POST /api/v1/referral/resume-intelligence/link - Links candidate resume to submission")
    void shouldLinkCandidateResume() throws Exception {
        ReferralResumeLinkRequest request = ReferralResumeLinkRequest.builder()
                .submissionId(10L)
                .documentId(202L)
                .version(3)
                .build();

        ResumeProcessingStatusDto linked = ResumeProcessingStatusDto.builder()
                .submissionId(10L)
                .documentId(202L)
                .resumeVersion(3)
                .status(ResumeProcessingIntegrationStatus.PENDING)
                .build();

        when(referralResumeIntelligenceService.linkCandidateResume(any(), any()))
                .thenReturn(linked);

        mockMvc.perform(post("/api/v1/referral/resume-intelligence/link")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.documentId").value(202))
                .andExpect(jsonPath("$.data.resumeVersion").value(3));
    }

    @Test
    @DisplayName("GET /api/v1/referral/resume-intelligence/candidate/resumes - Returns candidate resumes status")
    void shouldGetCandidateResumes() throws Exception {
        List<ResumeProcessingStatusDto> resumes = List.of(
                ResumeProcessingStatusDto.builder()
                        .documentId(101L)
                        .resumeVersion(1)
                        .status(ResumeProcessingIntegrationStatus.COMPLETED)
                        .build(),
                ResumeProcessingStatusDto.builder()
                        .documentId(102L)
                        .resumeVersion(2)
                        .status(ResumeProcessingIntegrationStatus.PROCESSING)
                        .build()
        );

        when(referralResumeIntelligenceService.getCandidateResumes(any()))
                .thenReturn(resumes);

        mockMvc.perform(get("/api/v1/referral/resume-intelligence/candidate/resumes")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].documentId").value(101))
                .andExpect(jsonPath("$.data[1].status").value("PROCESSING"));
    }
}
