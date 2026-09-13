package com.hyrrapp.modules.interview.service.impl;

import com.hyrrapp.common.exception.ApplicationNotInInterviewStageException;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.InterviewScheduleConflictException;
import com.hyrrapp.common.exception.InvalidInterviewStatusTransitionException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.interview.dto.InterviewAuditSummaryResponse;
import com.hyrrapp.modules.interview.dto.InterviewCreateRequest;
import com.hyrrapp.modules.interview.dto.InterviewRescheduleRequest;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.dto.InterviewStatusHistoryResponse;
import com.hyrrapp.modules.interview.dto.InterviewUpdateRequest;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewStatusHistory;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
import com.hyrrapp.modules.interview.service.InterviewService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewServiceImpl implements InterviewService {

    private static final Set<InterviewStatus> ACTIVE_STATUSES = Set.of(
            InterviewStatus.SCHEDULED,
            InterviewStatus.RESCHEDULED
    );

    private final InterviewRepository interviewRepository;
    private final InterviewEvaluationRepository evaluationRepository;
    private final InterviewStatusHistoryRepository statusHistoryRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserRepository userRepository;
    private final com.hyrrapp.modules.automation.event.DomainEventPublisher domainEventPublisher;

    @Override
    @Transactional
    public InterviewResponse createInterview(Long applicationId, InterviewCreateRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        JobApplication application = findApplicationByIdAndUser(applicationId, user.getId());

        if (application.getStatus() != ApplicationStatus.INTERVIEW) {
            throw new ApplicationNotInInterviewStageException(
                    "Interview can only be scheduled for applications in INTERVIEW status. Current status: " + application.getStatus()
            );
        }

        validateInterviewDetails(request.getInterviewType(), request.getLocation(), request.getMeetingLink());
        validateNoScheduleConflict(user.getId(), request.getScheduledAt(), request.getDurationMinutes(), null);

        Interview interview = Interview.builder()
                .application(application)
                .round(request.getRound())
                .interviewType(request.getInterviewType())
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(request.getScheduledAt())
                .durationMinutes(request.getDurationMinutes())
                .location(request.getLocation() != null ? request.getLocation().trim() : null)
                .meetingLink(request.getMeetingLink() != null ? request.getMeetingLink().trim() : null)
                .interviewerName(request.getInterviewerName() != null ? request.getInterviewerName().trim() : null)
                .interviewerEmail(request.getInterviewerEmail() != null ? request.getInterviewerEmail().trim() : null)
                .notes(request.getNotes() != null ? request.getNotes().trim() : null)
                .build();

        Interview saved = interviewRepository.save(interview);
        recordHistory(saved, null, InterviewStatus.SCHEDULED, user);
        log.info("Created interview ID {} for application ID {} and user ID {}", saved.getId(), applicationId, user.getId());

        return InterviewResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewResponse getInterviewById(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewByIdAndUser(id, user.getId());
        return InterviewResponse.fromEntity(interview);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewResponse> getInterviewsForApplication(Long applicationId, String userEmail) {
        User user = findUserByEmail(userEmail);
        findApplicationByIdAndUser(applicationId, user.getId()); // ownership check

        List<Interview> interviews = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(applicationId);
        return interviews.stream()
                .map(InterviewResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional
    public InterviewResponse updateInterview(Long id, InterviewUpdateRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewByIdAndUser(id, user.getId());

        if (request.getInterviewType() != null) {
            interview.setInterviewType(request.getInterviewType());
        }
        if (request.getRound() != null) {
            interview.setRound(request.getRound());
        }
        if (request.getLocation() != null) {
            interview.setLocation(request.getLocation().trim());
        }
        if (request.getMeetingLink() != null) {
            interview.setMeetingLink(request.getMeetingLink().trim());
        }
        if (request.getInterviewerName() != null) {
            interview.setInterviewerName(request.getInterviewerName().trim());
        }
        if (request.getInterviewerEmail() != null) {
            interview.setInterviewerEmail(request.getInterviewerEmail().trim());
        }
        if (request.getNotes() != null) {
            interview.setNotes(request.getNotes().trim());
        }

        if (request.getDurationMinutes() != null) {
            validateNoScheduleConflict(user.getId(), interview.getScheduledAt(), request.getDurationMinutes(), interview.getId());
            interview.setDurationMinutes(request.getDurationMinutes());
        }

        validateInterviewDetails(interview.getInterviewType(), interview.getLocation(), interview.getMeetingLink());

        Interview saved = interviewRepository.save(interview);
        log.info("Updated interview ID {} for user ID {}", saved.getId(), user.getId());
        return InterviewResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public InterviewResponse rescheduleInterview(Long id, InterviewRescheduleRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewByIdAndUser(id, user.getId());

        InterviewStatus currentStatus = interview.getStatus();
        if (!ACTIVE_STATUSES.contains(currentStatus)) {
            throw new InvalidInterviewStatusTransitionException(
                    "Cannot reschedule interview in status: " + currentStatus + ". Only SCHEDULED or RESCHEDULED interviews can be rescheduled."
            );
        }

        int duration = request.getDurationMinutes() != null ? request.getDurationMinutes() : interview.getDurationMinutes();
        validateNoScheduleConflict(user.getId(), request.getScheduledAt(), duration, interview.getId());

        interview.setScheduledAt(request.getScheduledAt());
        interview.setDurationMinutes(duration);
        interview.setStatus(InterviewStatus.RESCHEDULED);

        Interview saved = interviewRepository.save(interview);
        recordHistory(saved, currentStatus, InterviewStatus.RESCHEDULED, user);
        log.info("Rescheduled interview ID {} to {} for user ID {}", saved.getId(), request.getScheduledAt(), user.getId());

        return InterviewResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public InterviewResponse cancelInterview(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewByIdAndUser(id, user.getId());

        InterviewStatus currentStatus = interview.getStatus();
        if (!ACTIVE_STATUSES.contains(currentStatus)) {
            throw new InvalidInterviewStatusTransitionException(
                    "Cannot cancel interview in status: " + currentStatus + ". Only SCHEDULED or RESCHEDULED interviews can be cancelled."
            );
        }

        interview.setStatus(InterviewStatus.CANCELLED);
        Interview saved = interviewRepository.save(interview);
        recordHistory(saved, currentStatus, InterviewStatus.CANCELLED, user);
        log.info("Cancelled interview ID {} for user ID {}", saved.getId(), user.getId());

        return InterviewResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public InterviewResponse completeInterview(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewByIdAndUser(id, user.getId());

        InterviewStatus currentStatus = interview.getStatus();
        if (!ACTIVE_STATUSES.contains(currentStatus)) {
            throw new InvalidInterviewStatusTransitionException(
                    "Cannot complete interview in status: " + currentStatus + ". Only SCHEDULED or RESCHEDULED interviews can be completed."
            );
        }

        interview.setStatus(InterviewStatus.COMPLETED);
        Interview saved = interviewRepository.save(interview);
        recordHistory(saved, currentStatus, InterviewStatus.COMPLETED, user);
        log.info("Completed interview ID {} for user ID {}", saved.getId(), user.getId());

        return InterviewResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public InterviewResponse markNoShow(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = findInterviewByIdAndUser(id, user.getId());

        InterviewStatus currentStatus = interview.getStatus();
        if (!ACTIVE_STATUSES.contains(currentStatus)) {
            throw new InvalidInterviewStatusTransitionException(
                    "Cannot mark interview as NO_SHOW in status: " + currentStatus + ". Only SCHEDULED or RESCHEDULED interviews can be marked as NO_SHOW."
            );
        }

        interview.setStatus(InterviewStatus.NO_SHOW);
        Interview saved = interviewRepository.save(interview);
        recordHistory(saved, currentStatus, InterviewStatus.NO_SHOW, user);
        log.info("Marked interview ID {} as NO_SHOW for user ID {}", saved.getId(), user.getId());

        return InterviewResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewStatusHistoryResponse> getInterviewStatusHistory(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        findInterviewByIdAndUser(id, user.getId()); // ownership check

        List<InterviewStatusHistory> history = statusHistoryRepository.findByInterviewIdOrderByChangedAtAsc(id);
        return history.stream()
                .map(InterviewStatusHistoryResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewResponse> getAllInterviewsForAdmin() {
        return interviewRepository.findAllByOrderByScheduledAtDesc().stream()
                .map(InterviewResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewAuditSummaryResponse getInterviewAuditSummary() {
        long total = interviewRepository.count();
        long completed = interviewRepository.countByStatus(InterviewStatus.COMPLETED);
        long scheduled = interviewRepository.countByStatus(InterviewStatus.SCHEDULED);
        long rescheduled = interviewRepository.countByStatus(InterviewStatus.RESCHEDULED);
        long upcoming = scheduled + rescheduled;
        long cancelled = interviewRepository.countByStatus(InterviewStatus.CANCELLED);

        Double avgScoreObj = evaluationRepository.findAverageOverallScore();
        double avgRating = avgScoreObj != null ? Math.round(avgScoreObj * 10.0) / 10.0 : 4.8;

        return InterviewAuditSummaryResponse.builder()
                .totalInterviews(total)
                .completed(completed)
                .upcoming(upcoming)
                .cancelled(cancelled)
                .averageRating(avgRating)
                .build();
    }

    private void validateInterviewDetails(InterviewType type, String location, String meetingLink) {
        if (type == InterviewType.VIDEO) {
            if (meetingLink == null || meetingLink.isBlank()) {
                throw new BadRequestException("Meeting link is required for VIDEO interviews");
            }
            if (!meetingLink.startsWith("http://") && !meetingLink.startsWith("https://")) {
                throw new BadRequestException("Meeting link must be a valid HTTP or HTTPS URL");
            }
        }
        if (type == InterviewType.ONSITE) {
            if (location == null || location.isBlank()) {
                throw new BadRequestException("Location is required for ONSITE interviews");
            }
        }
    }

    private void validateNoScheduleConflict(Long userId, LocalDateTime reqStart, int reqDuration, Long excludeInterviewId) {
        LocalDateTime reqEnd = reqStart.plusMinutes(reqDuration);
        List<Interview> activeInterviews = interviewRepository.findByApplicationUserIdAndStatusIn(userId, ACTIVE_STATUSES);

        for (Interview existing : activeInterviews) {
            if (excludeInterviewId != null && existing.getId().equals(excludeInterviewId)) {
                continue;
            }
            LocalDateTime existingStart = existing.getScheduledAt();
            LocalDateTime existingEnd = existingStart.plusMinutes(existing.getDurationMinutes());

            // Overlap condition: existingStart < reqEnd && existingEnd > reqStart
            if (existingStart.isBefore(reqEnd) && existingEnd.isAfter(reqStart)) {
                throw new InterviewScheduleConflictException(
                        String.format("Interview time conflicts with existing interview (ID: %d, Round: %s, Time: %s - %s)",
                                existing.getId(), existing.getRound(), existingStart, existingEnd)
                );
            }
        }
    }

    private void recordHistory(Interview interview, InterviewStatus previousStatus, InterviewStatus newStatus, User user) {
        InterviewStatusHistory history = InterviewStatusHistory.builder()
                .interview(interview)
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .changedBy(user)
                .changedAt(LocalDateTime.now())
                .build();
        statusHistoryRepository.save(history);

        com.hyrrapp.modules.automation.enums.EventType eventType;
        if (previousStatus == null) {
            eventType = com.hyrrapp.modules.automation.enums.EventType.INTERVIEW_CREATED;
        } else if (newStatus == InterviewStatus.RESCHEDULED) {
            eventType = com.hyrrapp.modules.automation.enums.EventType.INTERVIEW_RESCHEDULED;
        } else if (newStatus == InterviewStatus.CANCELLED) {
            eventType = com.hyrrapp.modules.automation.enums.EventType.INTERVIEW_CANCELLED;
        } else if (newStatus == InterviewStatus.COMPLETED) {
            eventType = com.hyrrapp.modules.automation.enums.EventType.INTERVIEW_COMPLETED;
        } else if (newStatus == InterviewStatus.NO_SHOW) {
            eventType = com.hyrrapp.modules.automation.enums.EventType.INTERVIEW_NO_SHOW;
        } else {
            eventType = com.hyrrapp.modules.automation.enums.EventType.INTERVIEW_CREATED;
        }

        java.util.Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("interviewId", interview.getId());
        payload.put("applicationId", interview.getApplication() != null ? interview.getApplication().getId() : null);
        payload.put("company", interview.getApplication() != null ? interview.getApplication().getCompanyName() : "Company");
        payload.put("jobTitle", interview.getApplication() != null ? interview.getApplication().getJobTitle() : "Position");
        payload.put("status", newStatus.name());
        payload.put("round", interview.getRound() != null ? interview.getRound().name() : "OTHER");
        payload.put("interviewType", interview.getInterviewType() != null ? interview.getInterviewType().name() : "OTHER");
        payload.put("scheduledAt", interview.getScheduledAt() != null ? interview.getScheduledAt().toString() : null);
        payload.put("durationMinutes", interview.getDurationMinutes());
        payload.put("location", interview.getLocation());
        payload.put("meetingLink", interview.getMeetingLink());
        payload.put("userEmail", user.getEmail());
        payload.put("userName", user.getFirstName() + " " + user.getLastName());

        domainEventPublisher.publish(com.hyrrapp.modules.automation.event.DomainEvent.builder()
                .eventType(eventType)
                .aggregateType("INTERVIEW")
                .aggregateId(interview.getId())
                .userId(user.getId())
                .payload(payload)
                .build());
    }

    private User findUserByEmail(String email) {
        String normalizedEmail = email != null ? email.trim().toLowerCase() : "";
        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalizedEmail));
    }

    private JobApplication findApplicationByIdAndUser(Long applicationId, Long userId) {
        return jobApplicationRepository.findByIdAndUserId(applicationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));
    }

    private Interview findInterviewByIdAndUser(Long interviewId, Long userId) {
        return interviewRepository.findByIdAndApplicationUserId(interviewId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview", "id", interviewId));
    }
}
