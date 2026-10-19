package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.controller.CareerIntelligenceController;
import com.hyrrapp.modules.recommendation.dto.UserSkillDto;
import com.hyrrapp.modules.recommendation.dto.request.UserSkillCreateRequest;
import com.hyrrapp.modules.recommendation.dto.request.UserSkillUpdateRequest;
import com.hyrrapp.modules.recommendation.dto.response.CareerIntelligenceSummaryDto;
import com.hyrrapp.modules.recommendation.dto.response.SkillMatchResultDto;
import com.hyrrapp.modules.recommendation.enums.CareerLevel;
import com.hyrrapp.modules.recommendation.enums.ProficiencyLevel;
import com.hyrrapp.modules.recommendation.enums.SkillMatchStatus;
import com.hyrrapp.modules.recommendation.enums.SkillVerificationStatus;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CareerIntelligenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 09: Career Intelligence Controller Tests")
class CareerIntelligenceControllerTest {

    private MockMvc mockMvc;

    @Mock
    private CareerIntelligenceService careerIntelligenceService;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private UserPrincipal candidatePrincipal;
    private UserPrincipal adminPrincipal;
    private UserPrincipal currentPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper.registerModule(new JavaTimeModule());

        candidatePrincipal = UserPrincipal.builder()
                .id(100L)
                .email("candidate@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        adminPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("admin@hirrapp.com")
                .role(Role.ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        currentPrincipal = candidatePrincipal;

        HandlerMethodArgumentResolver authenticationPrincipalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.hasParameterAnnotation(AuthenticationPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter,
                                          ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest,
                                          WebDataBinderFactory binderFactory) {
                return currentPrincipal;
            }
        };

        CareerIntelligenceController controller = new CareerIntelligenceController(careerIntelligenceService, securityValidator);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(authenticationPrincipalResolver)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/career-intelligence/me returns 200 with summary")
    void testGetMyCareerSummary() throws Exception {
        CareerIntelligenceSummaryDto summary = CareerIntelligenceSummaryDto.builder()
                .userId(100L)
                .headline("Staff Software Engineer")
                .totalExperienceYears(8.0)
                .careerLevel(CareerLevel.SENIOR)
                .skillsCount(5)
                .calculatedAt(LocalDateTime.now())
                .build();

        when(careerIntelligenceService.getCareerIntelligenceSummary(100L)).thenReturn(summary);

        mockMvc.perform(get("/api/v1/recommendations/career-intelligence/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.userId").value(100))
                .andExpect(jsonPath("$.data.headline").value("Staff Software Engineer"))
                .andExpect(jsonPath("$.data.careerLevel").value("SENIOR"));

        verify(securityValidator).assertUserNotAdmin(candidatePrincipal);
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/career-intelligence/skills returns user skills")
    void testGetMySkills() throws Exception {
        UserSkillDto skillDto = UserSkillDto.builder()
                .id(1L)
                .skillName("Java")
                .category("Backend")
                .proficiencyLevel(ProficiencyLevel.EXPERT)
                .verificationStatus(SkillVerificationStatus.EVIDENCE_SUPPORTED)
                .build();

        when(careerIntelligenceService.getUserSkills(100L)).thenReturn(List.of(skillDto));

        mockMvc.perform(get("/api/v1/recommendations/career-intelligence/skills"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].skillName").value("Java"))
                .andExpect(jsonPath("$.data[0].proficiencyLevel").value("EXPERT"));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/career-intelligence/skills creates skill and returns 201")
    void testAddSkill() throws Exception {
        UserSkillCreateRequest request = UserSkillCreateRequest.builder()
                .skillName("PostgreSQL")
                .proficiencyLevel(ProficiencyLevel.ADVANCED)
                .yearsOfExperience(4.0)
                .isPrimary(true)
                .build();

        UserSkillDto createdDto = UserSkillDto.builder()
                .id(2L)
                .skillName("PostgreSQL")
                .proficiencyLevel(ProficiencyLevel.ADVANCED)
                .yearsOfExperience(4.0)
                .verificationStatus(SkillVerificationStatus.DECLARED)
                .build();

        when(careerIntelligenceService.addSkill(eq(100L), any(UserSkillCreateRequest.class))).thenReturn(createdDto);

        mockMvc.perform(post("/api/v1/recommendations/career-intelligence/skills")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.skillName").value("PostgreSQL"))
                .andExpect(jsonPath("$.data.yearsOfExperience").value(4.0));
    }

    @Test
    @DisplayName("PUT /api/v1/recommendations/career-intelligence/skills/{id} updates skill")
    void testUpdateSkill() throws Exception {
        UserSkillUpdateRequest request = UserSkillUpdateRequest.builder()
                .proficiencyLevel(ProficiencyLevel.EXPERT)
                .yearsOfExperience(7.0)
                .isPrimary(true)
                .build();

        UserSkillDto updatedDto = UserSkillDto.builder()
                .id(2L)
                .skillName("PostgreSQL")
                .proficiencyLevel(ProficiencyLevel.EXPERT)
                .yearsOfExperience(7.0)
                .build();

        when(careerIntelligenceService.updateSkill(eq(100L), eq(2L), any(UserSkillUpdateRequest.class)))
                .thenReturn(updatedDto);

        mockMvc.perform(put("/api/v1/recommendations/career-intelligence/skills/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.proficiencyLevel").value("EXPERT"));
    }

    @Test
    @DisplayName("DELETE /api/v1/recommendations/career-intelligence/skills/{id} removes skill")
    void testRemoveSkill() throws Exception {
        doNothing().when(careerIntelligenceService).removeSkill(100L, 2L);

        mockMvc.perform(delete("/api/v1/recommendations/career-intelligence/skills/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(careerIntelligenceService).removeSkill(100L, 2L);
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/career-intelligence/jobs/{jobId}/match returns match result")
    void testMatchJobSkills() throws Exception {
        SkillMatchResultDto matchResult = SkillMatchResultDto.builder()
                .jobId(42L)
                .jobTitle("Principal Engineer")
                .companyName("Enterprise Inc")
                .totalJobSkills(4)
                .matchedSkillsCount(3)
                .missingSkillsCount(1)
                .skillCoveragePercentage(75.0)
                .matchStatus(SkillMatchStatus.HIGH_MATCH)
                .explanation("Matched 3 of 4 skills (75.0% coverage)")
                .build();

        when(careerIntelligenceService.matchSkillsToJob(100L, 42L)).thenReturn(matchResult);

        mockMvc.perform(get("/api/v1/recommendations/career-intelligence/jobs/42/match"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.jobId").value(42))
                .andExpect(jsonPath("$.data.matchStatus").value("HIGH_MATCH"))
                .andExpect(jsonPath("$.data.skillCoveragePercentage").value(75.0));
    }

    @Test
    @DisplayName("Security: Admin accounts are rejected with 403 Forbidden")
    void testAdminAccessRejected() throws Exception {
        currentPrincipal = adminPrincipal;
        doThrow(new AccessDeniedException("Administrative accounts are strictly excluded from recommendation feeds"))
                .when(securityValidator).assertUserNotAdmin(adminPrincipal);

        mockMvc.perform(get("/api/v1/recommendations/career-intelligence/me"))
                .andExpect(status().isForbidden());

        verify(careerIntelligenceService, never()).getCareerIntelligenceSummary(any());
    }
}
