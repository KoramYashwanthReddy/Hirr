package com.hyrrapp.modules.application.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.InvalidApplicationStatusTransitionException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import com.hyrrapp.modules.application.dto.ApplicationPipelineResponse;
import com.hyrrapp.modules.application.dto.ApplicationPipelineSummaryResponse;
import com.hyrrapp.modules.application.dto.ApplicationStatusHistoryResponse;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.service.impl.ApplicationPipelineServiceImpl;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApplicationPipelineServiceTest {

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private ApplicationStatusHistoryRepository statusHistoryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private com.hyrrapp.modules.automation.event.DomainEventPublisher domainEventPublisher;

    @InjectMocks
    private ApplicationPipelineServiceImpl pipelineService;

    private User sampleUser;
    private JobApplication sampleApplication;

    @BeforeEach
    void setUp() {
        sampleUser = User.builder()
                .id(1L)
                .name("Jane Doe")
                .email("jane.doe@example.com")
                .role(Role.USER)
                .active(true)
                .build();

        sampleApplication = JobApplication.builder()
                .id(100L)
                .user(sampleUser)
                .companyName("Google")
                .jobTitle("Software Engineer")
                .appliedDate(LocalDate.of(2026, 9, 1))
                .status(ApplicationStatus.APPLIED)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @ParameterizedTest
    @CsvSource({
            "APPLIED, WITHDRAWN",
            "SCREENING, WITHDRAWN",
            "INTERVIEW, WITHDRAWN",
            "OFFER, WITHDRAWN"
    })
    @DisplayName("Should permit valid status transitions")
    void testValidStatusTransitions(ApplicationStatus initialStatus, ApplicationStatus targetStatus) {
        sampleApplication.setStatus(initialStatus);

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(sampleApplication));
        when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(i -> i.getArgument(0));

        JobApplicationResponse response = pipelineService.updateStatus(100L, targetStatus, "jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(targetStatus);
        verify(jobApplicationRepository).save(sampleApplication);
        verify(statusHistoryRepository).save(any(ApplicationStatusHistory.class));
    }

    @Test
    @DisplayName("Candidate cannot request a recruiter-only application status")
    void candidateCannotSetRecruiterStatus() {
        sampleApplication.setStatus(ApplicationStatus.APPLIED);

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(sampleApplication));

        assertThatThrownBy(() -> pipelineService.updateStatus(100L, ApplicationStatus.HIRED, "jane.doe@example.com"))
                .isInstanceOf(AccessDeniedException.class);

        verify(jobApplicationRepository, never()).save(any());
        verify(statusHistoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("Candidate cannot request a nonterminal recruiter pipeline stage")
    void candidateCannotSetShortlistedStatus() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(sampleApplication));

        assertThatThrownBy(() -> pipelineService.updateStatus(100L, ApplicationStatus.SHORTLISTED, "jane.doe@example.com"))
                .isInstanceOf(AccessDeniedException.class);

        verify(jobApplicationRepository, never()).save(any());
        verify(statusHistoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("Reject candidate withdrawal when the application is rejected")
    void candidateCannotWithdrawRejectedApplication() {
        sampleApplication.setStatus(ApplicationStatus.REJECTED);
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(sampleApplication));

        assertThatThrownBy(() -> pipelineService.updateStatus(100L, ApplicationStatus.WITHDRAWN, "jane.doe@example.com"))
                .isInstanceOf(InvalidApplicationStatusTransitionException.class);

        verify(jobApplicationRepository, never()).save(any());
        verify(statusHistoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should reject same status transition")
    void testSameStatusTransition() {
        sampleApplication.setStatus(ApplicationStatus.WITHDRAWN);

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(sampleApplication));

        assertThatThrownBy(() -> pipelineService.updateStatus(100L, ApplicationStatus.WITHDRAWN, "jane.doe@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already in WITHDRAWN status");

        verify(jobApplicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should withdraw active application")
    void testWithdrawActiveApplication() {
        sampleApplication.setStatus(ApplicationStatus.INTERVIEW);

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(sampleApplication));
        when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(i -> i.getArgument(0));

        JobApplicationResponse response = pipelineService.withdrawApplication(100L, "jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
        verify(jobApplicationRepository).save(sampleApplication);
        verify(statusHistoryRepository).save(any(ApplicationStatusHistory.class));
    }

    @Test
    @DisplayName("Should reject withdraw if application already withdrawn")
    void testWithdrawAlreadyWithdrawn() {
        sampleApplication.setStatus(ApplicationStatus.WITHDRAWN);

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(sampleApplication));

        assertThatThrownBy(() -> pipelineService.withdrawApplication(100L, "jane.doe@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already withdrawn");
    }

    @Test
    @DisplayName("Should reopen REJECTED application to APPLIED")
    void testReopenRejectedApplication() {
        sampleApplication.setStatus(ApplicationStatus.REJECTED);

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(sampleApplication));
        when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(i -> i.getArgument(0));

        JobApplicationResponse response = pipelineService.reopenApplication(100L, "jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        verify(jobApplicationRepository).save(sampleApplication);
        verify(statusHistoryRepository).save(any(ApplicationStatusHistory.class));
    }

    @Test
    @DisplayName("Should reopen WITHDRAWN application to APPLIED")
    void testReopenWithdrawnApplication() {
        sampleApplication.setStatus(ApplicationStatus.WITHDRAWN);

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(sampleApplication));
        when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(i -> i.getArgument(0));

        JobApplicationResponse response = pipelineService.reopenApplication(100L, "jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    @DisplayName("Should reject reopen for active application")
    void testReopenActiveApplication() {
        sampleApplication.setStatus(ApplicationStatus.INTERVIEW);

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(sampleApplication));

        assertThatThrownBy(() -> pipelineService.reopenApplication(100L, "jane.doe@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Only REJECTED or WITHDRAWN applications can be reopened");
    }

    @Test
    @DisplayName("Should retrieve chronological status history for application")
    void testGetStatusHistory() {
        ApplicationStatusHistory h1 = ApplicationStatusHistory.builder()
                .id(1L)
                .application(sampleApplication)
                .previousStatus(null)
                .newStatus(ApplicationStatus.APPLIED)
                .changedAt(LocalDateTime.now().minusDays(3))
                .changedBy(sampleUser)
                .build();

        ApplicationStatusHistory h2 = ApplicationStatusHistory.builder()
                .id(2L)
                .application(sampleApplication)
                .previousStatus(ApplicationStatus.APPLIED)
                .newStatus(ApplicationStatus.SCREENING)
                .changedAt(LocalDateTime.now().minusDays(1))
                .changedBy(sampleUser)
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(sampleApplication));
        when(statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(100L)).thenReturn(List.of(h1, h2));

        List<ApplicationStatusHistoryResponse> history = pipelineService.getStatusHistory(100L, "jane.doe@example.com");

        assertThat(history).hasSize(2);
        assertThat(history.get(0).getNewStatus()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(history.get(1).getNewStatus()).isEqualTo(ApplicationStatus.SCREENING);
    }

    @Test
    @DisplayName("Should retrieve grouped pipeline for user")
    void testGetPipeline() {
        JobApplication app1 = JobApplication.builder().id(1L).companyName("C1").status(ApplicationStatus.APPLIED).build();
        JobApplication app2 = JobApplication.builder().id(2L).companyName("C2").status(ApplicationStatus.SCREENING).build();
        JobApplication app3 = JobApplication.builder().id(3L).companyName("C3").status(ApplicationStatus.INTERVIEW).build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(app1, app2, app3));

        ApplicationPipelineResponse pipeline = pipelineService.getPipeline("jane.doe@example.com");

        assertThat(pipeline.getApplied()).hasSize(1);
        assertThat(pipeline.getScreening()).hasSize(1);
        assertThat(pipeline.getInterview()).hasSize(1);
        assertThat(pipeline.getOffer()).isEmpty();
    }

    @Test
    @DisplayName("Should retrieve pipeline summary counts for user")
    void testGetPipelineSummary() {
        JobApplication app1 = JobApplication.builder().id(1L).status(ApplicationStatus.APPLIED).build();
        JobApplication app2 = JobApplication.builder().id(2L).status(ApplicationStatus.APPLIED).build();
        JobApplication app3 = JobApplication.builder().id(3L).status(ApplicationStatus.OFFER).build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(app1, app2, app3));

        ApplicationPipelineSummaryResponse summary = pipelineService.getPipelineSummary("jane.doe@example.com");

        assertThat(summary.getApplied()).isEqualTo(2);
        assertThat(summary.getOffer()).isEqualTo(1);
        assertThat(summary.getTotal()).isEqualTo(3);
    }
}
