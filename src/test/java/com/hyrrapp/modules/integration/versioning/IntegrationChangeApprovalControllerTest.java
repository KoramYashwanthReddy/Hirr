package com.hyrrapp.modules.integration.versioning;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.versioning.controller.IntegrationChangeApprovalController;
import com.hyrrapp.modules.integration.versioning.dto.ChangeApprovalDto;
import com.hyrrapp.modules.integration.versioning.dto.ReviewDecisionRequest;
import com.hyrrapp.modules.integration.versioning.dto.SubmitChangeReviewRequest;
import com.hyrrapp.modules.integration.versioning.model.ChangeApprovalStatus;
import com.hyrrapp.modules.integration.versioning.service.IntegrationChangeApprovalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IntegrationChangeApprovalControllerTest {

    @Mock
    private IntegrationChangeApprovalService approvalService;

    @InjectMocks
    private IntegrationChangeApprovalController controller;

    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        principal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.COMPANY_OWNER)
                .build();
    }

    @Test
    @DisplayName("submitForReview: Returns HTTP 200 and approval request dto")
    void submitForReview_returnsOk() {
        SubmitChangeReviewRequest req = SubmitChangeReviewRequest.builder().changeSummary("Increase timeout").build();
        ChangeApprovalDto dto = ChangeApprovalDto.builder().id(101L).approvalStatus(ChangeApprovalStatus.PENDING_REVIEW).build();
        when(approvalService.submitForReview(principal, 10L, 201L, req)).thenReturn(dto);

        ResponseEntity<ChangeApprovalDto> response = controller.submitForReview(principal, 10L, 201L, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getApprovalStatus()).isEqualTo(ChangeApprovalStatus.PENDING_REVIEW);
    }

    @Test
    @DisplayName("reviewDecision: Returns HTTP 200 and updated decision")
    void reviewDecision_returnsOk() {
        ReviewDecisionRequest req = ReviewDecisionRequest.builder().decision(ChangeApprovalStatus.APPROVED).build();
        ChangeApprovalDto dto = ChangeApprovalDto.builder().id(101L).approvalStatus(ChangeApprovalStatus.APPROVED).build();
        when(approvalService.reviewDecision(principal, 10L, 201L, req)).thenReturn(dto);

        ResponseEntity<ChangeApprovalDto> response = controller.reviewDecision(principal, 10L, 201L, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getApprovalStatus()).isEqualTo(ChangeApprovalStatus.APPROVED);
    }

    @Test
    @DisplayName("listPendingReviews: Returns HTTP 200 and list of pending reviews")
    void listPendingReviews_returnsOk() {
        ChangeApprovalDto dto = ChangeApprovalDto.builder().id(101L).approvalStatus(ChangeApprovalStatus.PENDING_REVIEW).build();
        when(approvalService.listPendingReviews(principal, 10L)).thenReturn(List.of(dto));

        ResponseEntity<List<ChangeApprovalDto>> response = controller.listPendingReviews(principal, 10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).hasSize(1);
    }
}
