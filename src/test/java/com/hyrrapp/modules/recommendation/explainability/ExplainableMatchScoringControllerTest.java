package com.hyrrapp.modules.recommendation.explainability;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.controller.CandidateJobMatchingController;
import com.hyrrapp.modules.recommendation.explainability.dto.ExplainableMatchResultDto;
import com.hyrrapp.modules.recommendation.explainability.service.ExplainableMatchScoringService;
import com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 18: Explainable Match Scoring Controller Unit Tests")
class ExplainableMatchScoringControllerTest {

    @Mock
    private CandidateJobMatchingService matchingService;

    @Mock
    private ExplainableMatchScoringService explainableService;

    private CandidateJobMatchingController controller;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal recruiterPrincipal;

    @BeforeEach
    void setUp() {
        controller = new CandidateJobMatchingController(matchingService, explainableService);

        User candidate = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .role(Role.USER)
                .build();
        candidatePrincipal = UserPrincipal.create(candidate);

        User recruiter = User.builder()
                .id(202L)
                .email("recruiter@example.com")
                .role(Role.RECRUITER)
                .build();
        recruiterPrincipal = UserPrincipal.create(recruiter);
    }

    @Test
    @DisplayName("GET /match/jobs/{jobId}/explanation: Retrieves explainable match for candidate")
    void testGetExplainableMatch() {
        ExplainableMatchResultDto resultDto = ExplainableMatchResultDto.builder()
                .jobId(501L)
                .candidateId(101L)
                .score(84.5)
                .compatibilityLevel("STRONG_MATCH")
                .scoringRuleVersion("v18.1.0")
                .dataCompleteness("COMPLETE")
                .build();

        when(explainableService.evaluateExplainableMatch(candidatePrincipal, 501L, null, false))
                .thenReturn(resultDto);

        ResponseEntity<ApiResponse<ExplainableMatchResultDto>> response = controller.getExplainableMatch(candidatePrincipal, 501L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().getScore()).isEqualTo(84.5);
        assertThat(response.getBody().getData().getCompatibilityLevel()).isEqualTo("STRONG_MATCH");
        assertThat(response.getBody().getData().getScoringRuleVersion()).isEqualTo("v18.1.0");

        verify(explainableService).evaluateExplainableMatch(candidatePrincipal, 501L, null, false);
    }

    @Test
    @DisplayName("GET /match/jobs/{jobId}/candidates/{candidateId}/explanation: Retrieves explainable match for recruiter")
    void testGetExplainableCandidateMatch() {
        ExplainableMatchResultDto resultDto = ExplainableMatchResultDto.builder()
                .jobId(501L)
                .candidateId(101L)
                .score(78.0)
                .compatibilityLevel("STRONG_MATCH")
                .build();

        when(explainableService.evaluateExplainableMatch(recruiterPrincipal, 501L, 101L, false))
                .thenReturn(resultDto);

        ResponseEntity<ApiResponse<ExplainableMatchResultDto>> response =
                controller.getExplainableCandidateMatch(recruiterPrincipal, 501L, 101L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().getCandidateId()).isEqualTo(101L);

        verify(explainableService).evaluateExplainableMatch(recruiterPrincipal, 501L, 101L, false);
    }

    @Test
    @DisplayName("POST /match/jobs/{jobId}/recompute: Forces recalculation and returns fresh explainable match")
    void testRecomputeMatch() {
        ExplainableMatchResultDto refreshedDto = ExplainableMatchResultDto.builder()
                .jobId(501L)
                .candidateId(101L)
                .score(90.0)
                .compatibilityLevel("EXCELLENT_MATCH")
                .build();

        when(explainableService.evaluateExplainableMatch(candidatePrincipal, 501L, null, true))
                .thenReturn(refreshedDto);

        ResponseEntity<ApiResponse<ExplainableMatchResultDto>> response =
                controller.recomputeMatch(candidatePrincipal, 501L, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().getScore()).isEqualTo(90.0);

        verify(explainableService).evaluateExplainableMatch(candidatePrincipal, 501L, null, true);
    }
}

