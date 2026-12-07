package com.hyrrapp.modules.interview.service;

import com.hyrrapp.common.exception.ApplicationNotInInterviewStageException;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.InterviewScheduleConflictException;
import com.hyrrapp.common.exception.InvalidInterviewStatusTransitionException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.interview.dto.InterviewCreateRequest;
import com.hyrrapp.modules.interview.dto.InterviewEvaluationRequest;
import com.hyrrapp.modules.interview.dto.InterviewRescheduleRequest;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.dto.InterviewStatusHistoryResponse;
import com.hyrrapp.modules.interview.dto.InterviewUpdateRequest;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewStatusHistory;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
import com.hyrrapp.modules.interview.service.impl.InterviewServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InterviewServiceTest {

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private InterviewStatusHistoryRepository statusHistoryRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private ApplicationRecruiterAuthorization applicationRecruiterAuthorization;

    @Mock
    private UserRepository userRepository;

    @Mock
    private com.hyrrapp.modules.calendar.repository.CalendarRepository calendarRepository;

    @Mock
    private com.hyrrapp.modules.calendar.repository.CalendarEventRepository calendarEventRepository;

    @Mock
    private com.hyrrapp.modules.calendar.repository.CalendarParticipantRepository calendarParticipantRepository;

    @Mock
    private com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository;

    @Mock
    private com.hyrrapp.modules.automation.event.DomainEventPublisher domainEventPublisher;

    @Mock
    private com.hyrrapp.modules.calendar.service.CalendarAvailabilityService availabilityService;

    @Mock
    private com.hyrrapp.modules.calendar.service.CalendarNotificationService calendarNotificationService;

    @Mock
    private com.hyrrapp.modules.calendar.service.CalendarMeetingService calendarMeetingService;

    @InjectMocks
    private InterviewServiceImpl interviewService;

    private User sampleUser;
    private JobApplication sampleApplication;
    private Interview sampleInterview;

    @BeforeEach
    void setUp() {
        sampleUser = User.builder()
                .id(1L)
                .name("Jane Doe")
                .email("jane.doe@example.com")
                .role(Role.RECRUITER)
                .active(true)
                .build();

        sampleApplication = JobApplication.builder()
                .id(100L)
                .user(sampleUser)
                .companyName("Google")
                .jobTitle("Software Engineer")
                .status(ApplicationStatus.INTERVIEW)
                .build();

        sampleInterview = Interview.builder()
                .id(500L)
                .application(sampleApplication)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .meetingLink("https://meet.google.com/abc-defg-hij")
                .build();
    }

    @Test
    @DisplayName("Should successfully schedule an interview when application is in INTERVIEW status")
    void testCreateInterviewSuccess() {
        InterviewCreateRequest request = InterviewCreateRequest.builder()
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .meetingLink("https://meet.google.com/abc-defg-hij")
                .interviewerName("Tech Lead")
                .interviewerEmail("lead@google.com")
                .notes("Focus on system design")
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(sampleApplication));
        when(interviewRepository.findByApplicationUserIdAndStatusIn(eq(1L), anyCollection())).thenReturn(List.of());
        when(interviewRepository.save(any(Interview.class))).thenReturn(sampleInterview);

        InterviewResponse response = interviewService.createInterview(100L, request, "jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(500L);
        assertThat(response.getStatus()).isEqualTo(InterviewStatus.SCHEDULED);
        verify(interviewRepository).save(any(Interview.class));
        verify(statusHistoryRepository).save(any(InterviewStatusHistory.class));
        verify(applicationRecruiterAuthorization).authorizeApplication(sampleApplication,
                sampleUser.getEmail(), "MANAGE_INTERVIEWS");
    }

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = {"APPLIED", "SCREENING", "OFFER", "REJECTED", "WITHDRAWN"})
    @DisplayName("Should reject interview creation when application is not in INTERVIEW status")
    void testCreateInterviewWrongStage(ApplicationStatus nonInterviewStatus) {
        sampleApplication.setStatus(nonInterviewStatus);

        InterviewCreateRequest request = InterviewCreateRequest.builder()
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .meetingLink("https://meet.google.com/abc-defg-hij")
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(sampleApplication));

        assertThatThrownBy(() -> interviewService.createInterview(100L, request, "jane.doe@example.com"))
                .isInstanceOf(ApplicationNotInInterviewStageException.class)
                .hasMessageContaining("Interview can only be scheduled for applications in INTERVIEW status");

        verify(interviewRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should reject VIDEO interview without meeting link")
    void testCreateVideoInterviewMissingMeetingLink() {
        InterviewCreateRequest request = InterviewCreateRequest.builder()
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .meetingLink("") // missing
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(sampleApplication));

        assertThatThrownBy(() -> interviewService.createInterview(100L, request, "jane.doe@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Meeting link is required for VIDEO interviews");
    }

    @Test
    @DisplayName("Should reject ONSITE interview without location")
    void testCreateOnsiteInterviewMissingLocation() {
        InterviewCreateRequest request = InterviewCreateRequest.builder()
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.ONSITE)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .location("") // missing
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(sampleApplication));

        assertThatThrownBy(() -> interviewService.createInterview(100L, request, "jane.doe@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Location is required for ONSITE interviews");
    }

    @Test
    @DisplayName("Should detect schedule overlap with an existing interview and throw 409 Conflict")
    void testCreateInterviewScheduleConflict() {
        LocalDateTime baseTime = LocalDateTime.now().plusDays(2).withHour(15).withMinute(0);

        Interview existingInterview = Interview.builder()
                .id(400L)
                .status(InterviewStatus.SCHEDULED)
                .round(InterviewRound.HR)
                .scheduledAt(baseTime) // 15:00 - 16:00
                .durationMinutes(60)
                .build();

        InterviewCreateRequest conflictingRequest = InterviewCreateRequest.builder()
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.PHONE)
                .scheduledAt(baseTime.plusMinutes(30)) // 15:30 - 16:30 (overlaps!)
                .durationMinutes(60)
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(sampleApplication));
        when(interviewRepository.findByApplicationUserIdAndStatusIn(eq(1L), anyCollection())).thenReturn(List.of(existingInterview));

        assertThatThrownBy(() -> interviewService.createInterview(100L, conflictingRequest, "jane.doe@example.com"))
                .isInstanceOf(InterviewScheduleConflictException.class)
                .hasMessageContaining("Interview time conflicts with existing interview");
    }

    @Test
    @DisplayName("Should allow rescheduling to a new future time and set status to RESCHEDULED")
    void testRescheduleInterviewSuccess() {
        LocalDateTime newTime = LocalDateTime.now().plusDays(3);
        InterviewRescheduleRequest request = InterviewRescheduleRequest.builder()
                .scheduledAt(newTime)
                .durationMinutes(45)
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(interviewRepository.findById(500L)).thenReturn(Optional.of(sampleInterview));
        when(interviewRepository.findByApplicationUserIdAndStatusIn(eq(1L), anyCollection())).thenReturn(List.of(sampleInterview));
        when(interviewRepository.save(any(Interview.class))).thenAnswer(i -> i.getArgument(0));

        InterviewResponse response = interviewService.rescheduleInterview(500L, request, "jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(InterviewStatus.RESCHEDULED);
        assertThat(response.getScheduledAt()).isEqualTo(newTime);
        assertThat(response.getDurationMinutes()).isEqualTo(45);
        verify(statusHistoryRepository).save(any(InterviewStatusHistory.class));
    }

    @Test
    @DisplayName("Should cancel an active interview and set status to CANCELLED")
    void testCancelInterviewSuccess() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(interviewRepository.findById(500L)).thenReturn(Optional.of(sampleInterview));
        when(interviewRepository.save(any(Interview.class))).thenAnswer(i -> i.getArgument(0));

        InterviewResponse response = interviewService.cancelInterview(500L, "jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(InterviewStatus.CANCELLED);
        verify(statusHistoryRepository).save(any(InterviewStatusHistory.class));
    }

    @Test
    @DisplayName("Should complete an active interview and set status to COMPLETED")
    void testCompleteInterviewSuccess() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(interviewRepository.findById(500L)).thenReturn(Optional.of(sampleInterview));
        when(interviewRepository.save(any(Interview.class))).thenAnswer(i -> i.getArgument(0));

        InterviewResponse response = interviewService.completeInterview(500L, "jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(InterviewStatus.COMPLETED);
        verify(statusHistoryRepository).save(any(InterviewStatusHistory.class));
    }

    @Test
    @DisplayName("Should mark an active interview as NO_SHOW")
    void testMarkNoShowSuccess() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(interviewRepository.findById(500L)).thenReturn(Optional.of(sampleInterview));
        when(interviewRepository.save(any(Interview.class))).thenAnswer(i -> i.getArgument(0));

        InterviewResponse response = interviewService.markNoShow(500L, "jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(InterviewStatus.NO_SHOW);
        verify(statusHistoryRepository).save(any(InterviewStatusHistory.class));
    }

    @Test
    @DisplayName("Should reject state transitions from terminal states (COMPLETED, CANCELLED, NO_SHOW)")
    void testTerminalStateTransitionsRejected() {
        sampleInterview.setStatus(InterviewStatus.COMPLETED);

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(interviewRepository.findById(500L)).thenReturn(Optional.of(sampleInterview));

        assertThatThrownBy(() -> interviewService.cancelInterview(500L, "jane.doe@example.com"))
                .isInstanceOf(InvalidInterviewStatusTransitionException.class)
                .hasMessageContaining("Cannot cancel interview in status: COMPLETED");

        assertThatThrownBy(() -> interviewService.completeInterview(500L, "jane.doe@example.com"))
                .isInstanceOf(InvalidInterviewStatusTransitionException.class)
                .hasMessageContaining("Cannot complete interview in status: COMPLETED");
    }

    @Test
    @DisplayName("Should retrieve chronological interview status history")
    void testGetInterviewStatusHistory() {
        InterviewStatusHistory h1 = InterviewStatusHistory.builder()
                .id(1L)
                .interview(sampleInterview)
                .previousStatus(null)
                .newStatus(InterviewStatus.SCHEDULED)
                .changedAt(LocalDateTime.now().minusDays(2))
                .changedBy(sampleUser)
                .build();

        InterviewStatusHistory h2 = InterviewStatusHistory.builder()
                .id(2L)
                .interview(sampleInterview)
                .previousStatus(InterviewStatus.SCHEDULED)
                .newStatus(InterviewStatus.RESCHEDULED)
                .changedAt(LocalDateTime.now().minusDays(1))
                .changedBy(sampleUser)
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(interviewRepository.findByIdAndApplicationUserId(500L, 1L)).thenReturn(Optional.of(sampleInterview));
        when(statusHistoryRepository.findByInterviewIdOrderByChangedAtAsc(500L)).thenReturn(List.of(h1, h2));

        List<InterviewStatusHistoryResponse> history = interviewService.getInterviewStatusHistory(500L, "jane.doe@example.com");

        assertThat(history).hasSize(2);
        assertThat(history.get(0).getNewStatus()).isEqualTo(InterviewStatus.SCHEDULED);
        assertThat(history.get(1).getNewStatus()).isEqualTo(InterviewStatus.RESCHEDULED);
    }

    @Test
    void applicantCannotScheduleInterviewWithoutRecruitmentAuthority() {
        sampleUser.setRole(Role.USER);
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(sampleApplication));
        doThrow(new org.springframework.security.access.AccessDeniedException("denied"))
                .when(applicationRecruiterAuthorization)
                .authorizeApplication(sampleApplication, sampleUser.getEmail(), "MANAGE_INTERVIEWS");

        assertThatThrownBy(() -> interviewService.createInterview(100L, InterviewCreateRequest.builder().build(),
                sampleUser.getEmail())).isInstanceOf(ResourceNotFoundException.class);
        verify(interviewRepository, never()).save(any());
    }

    @Test
    void applicantCannotChangeInterviewOrSubmitEvaluation() {
        sampleUser.setRole(Role.USER);
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(interviewRepository.findById(500L)).thenReturn(Optional.of(sampleInterview));
        doThrow(new org.springframework.security.access.AccessDeniedException("denied"))
                .when(applicationRecruiterAuthorization)
                .authorizeApplication(sampleApplication, sampleUser.getEmail(), "MANAGE_INTERVIEWS");

        assertThatThrownBy(() -> interviewService.cancelInterview(500L, sampleUser.getEmail()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> interviewService.submitEvaluation(500L,
                InterviewEvaluationRequest.builder().build(), sampleUser.getEmail()))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(interviewRepository, never()).save(any());
    }

    @Test
    void applicantCanReadInterviewWithoutInternalNotesOrScore() {
        sampleUser.setRole(Role.USER);
        sampleInterview.setNotes("Internal hiring assessment");
        sampleInterview.setKeyFocusAreas("Confidential rubric");
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
        when(interviewRepository.findByIdAndApplicationUserId(500L, 1L))
                .thenReturn(Optional.of(sampleInterview));

        InterviewResponse response = interviewService.getInterviewById(500L, sampleUser.getEmail());

        assertThat(response.getId()).isEqualTo(500L);
        assertThat(response.getNotes()).isNull();
        assertThat(response.getKeyFocusAreas()).isNull();
        assertThat(response.getAiMatchScore()).isNull();
        assertThat(response.getCandidate().getAiMatchScore()).isNull();
    }

    @Test
    void applicantHasNoSchedulableRecruitmentApplications() {
        sampleUser.setRole(Role.USER);
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));

        assertThat(interviewService.getSchedulableApplications(sampleUser.getEmail())).isEmpty();
        verify(jobApplicationRepository, never()).findByUserIdOrderByCreatedAtDesc(1L);
    }

    @Test
    void revokedAssignedInterviewerCannotReadInterview() {
        sampleApplication.setUser(User.builder().id(2L).build());
        sampleInterview.setInterviewer(sampleUser);
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
        when(interviewRepository.findById(500L)).thenReturn(Optional.of(sampleInterview));
        when(applicationRecruiterAuthorization.resolveCompanyId(sampleApplication)).thenReturn(20L);
        when(companyMemberRepository.findByCompanyIdAndUserId(20L, 1L))
                .thenReturn(Optional.of(CompanyMember.builder().status(
                        com.hyrrapp.modules.company.entity.CompanyMemberStatus.INACTIVE).build()));

        assertThatThrownBy(() -> interviewService.getInterviewById(500L, sampleUser.getEmail()))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
