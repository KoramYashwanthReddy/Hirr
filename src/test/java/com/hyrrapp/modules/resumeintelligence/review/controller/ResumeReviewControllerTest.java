package com.hyrrapp.modules.resumeintelligence.review.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.review.dto.*;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewAuditAction;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus;
import com.hyrrapp.modules.resumeintelligence.review.service.ResumeExtractionStagingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 15: Resume Review REST Controller Unit Tests")
class ResumeReviewControllerTest {

    @Mock
    private ResumeExtractionStagingService stagingService;

    private ResumeReviewController controller;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        controller = new ResumeReviewController(stagingService);

        User user = User.builder()
                .id(101L)
                .email("user@example.com")
                .firstName("Alex")
                .lastName("Smith")
                .role(Role.USER)
                .build();
        principal = UserPrincipal.create(user);
    }

    @Test
    @DisplayName("POST /stages/create should return staging DTO")
    void testCreateOrGetStaging() {
        ResumeStagingProfileDto mockDto = ResumeStagingProfileDto.builder()
                .id(1L)
                .stagingKey("stg_101_v1")
                .documentId(202L)
                .status(ReviewWorkflowStatus.PENDING_REVIEW)
                .revisionNumber(1)
                .build();

        when(stagingService.createOrGetStaging(principal, 202L)).thenReturn(mockDto);

        ResponseEntity<ApiResponse<ResumeStagingProfileDto>> response = controller.createOrGetStaging(principal, 202L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getId()).isEqualTo(1L);
        assertThat(response.getBody().getData().getStatus()).isEqualTo(ReviewWorkflowStatus.PENDING_REVIEW);
    }

    @Test
    @DisplayName("GET /{stagingId} should return staging by ID")
    void testGetStagingById() {
        ResumeStagingProfileDto mockDto = ResumeStagingProfileDto.builder()
                .id(1L)
                .status(ReviewWorkflowStatus.IN_REVIEW)
                .revisionNumber(2)
                .build();

        when(stagingService.getStagingById(principal, 1L)).thenReturn(mockDto);

        ResponseEntity<ApiResponse<ResumeStagingProfileDto>> response = controller.getStagingById(principal, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getStatus()).isEqualTo(ReviewWorkflowStatus.IN_REVIEW);
    }

    @Test
    @DisplayName("GET /my-reviews should return list of candidate staging records")
    void testListMyStagings() {
        ResumeStagingProfileDto item = ResumeStagingProfileDto.builder()
                .id(1L)
                .documentId(500L)
                .status(ReviewWorkflowStatus.DRAFT_SAVED)
                .build();

        when(stagingService.listMyStagings(principal)).thenReturn(List.of(item));

        ResponseEntity<ApiResponse<List<ResumeStagingProfileDto>>> response = controller.listMyStagings(principal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("PUT /{stagingId}/draft should save candidate draft")
    void testSaveDraft() {
        SaveReviewDraftRequest req = SaveReviewDraftRequest.builder()
                .revisionNumber(1)
                .editedData(new StagedProfileData())
                .build();

        ResumeStagingProfileDto mockDto = ResumeStagingProfileDto.builder()
                .id(1L)
                .status(ReviewWorkflowStatus.DRAFT_SAVED)
                .revisionNumber(2)
                .build();

        when(stagingService.saveDraft(principal, 1L, req)).thenReturn(mockDto);

        ResponseEntity<ApiResponse<ResumeStagingProfileDto>> response = controller.saveDraft(principal, 1L, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getRevisionNumber()).isEqualTo(2);
    }

    @Test
    @DisplayName("POST /{stagingId}/submit should submit review")
    void testSubmitReview() {
        SubmitReviewRequest req = SubmitReviewRequest.builder()
                .revisionNumber(2)
                .build();

        ResumeStagingProfileDto mockDto = ResumeStagingProfileDto.builder()
                .id(1L)
                .status(ReviewWorkflowStatus.SUBMITTED)
                .revisionNumber(3)
                .build();

        when(stagingService.submitReview(principal, 1L, req)).thenReturn(mockDto);

        ResponseEntity<ApiResponse<ResumeStagingProfileDto>> response = controller.submitReview(principal, 1L, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getStatus()).isEqualTo(ReviewWorkflowStatus.SUBMITTED);
    }

    @Test
    @DisplayName("POST /{stagingId}/approve should approve review and publish profile")
    void testApproveReview() {
        ApproveReviewRequest req = ApproveReviewRequest.builder().notes("Approved").build();

        ResumeStagingProfileDto mockDto = ResumeStagingProfileDto.builder()
                .id(1L)
                .status(ReviewWorkflowStatus.APPROVED)
                .revisionNumber(4)
                .build();

        when(stagingService.approveReview(principal, 1L, req)).thenReturn(mockDto);

        ResponseEntity<ApiResponse<ResumeStagingProfileDto>> response = controller.approveReview(principal, 1L, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getStatus()).isEqualTo(ReviewWorkflowStatus.APPROVED);
    }

    @Test
    @DisplayName("GET /{stagingId}/history should return audit history list")
    void testGetReviewHistory() {
        ReviewAuditEventDto event = ReviewAuditEventDto.builder()
                .id(10L)
                .stagingId(1L)
                .actionType(ReviewAuditAction.STAGING_CREATED)
                .revisionNumber(1)
                .createdAt(LocalDateTime.now())
                .build();

        when(stagingService.getReviewHistory(principal, 1L)).thenReturn(List.of(event));

        ResponseEntity<ApiResponse<List<ReviewAuditEventDto>>> response = controller.getReviewHistory(principal, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData()).hasSize(1);
        assertThat(response.getBody().getData().get(0).getActionType()).isEqualTo(ReviewAuditAction.STAGING_CREATED);
    }
}

