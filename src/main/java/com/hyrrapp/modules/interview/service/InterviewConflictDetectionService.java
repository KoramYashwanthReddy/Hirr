package com.hyrrapp.modules.interview.service;

import com.hyrrapp.common.exception.InterviewScheduleConflictException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.calendar.entity.UserAvailabilityException;
import com.hyrrapp.modules.calendar.entity.UserWorkingHours;
import com.hyrrapp.modules.calendar.repository.UserAvailabilityExceptionRepository;
import com.hyrrapp.modules.calendar.repository.UserWorkingHoursRepository;
import com.hyrrapp.modules.interview.dto.InterviewConflictCheckResponse;
import com.hyrrapp.modules.interview.dto.InterviewConflictItemDto;
import com.hyrrapp.modules.interview.enums.AssignmentStatus;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewAssignment;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewAssignmentRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewConflictDetectionService {

    private static final Set<InterviewStatus> ACTIVE_STATUSES = Set.of(
            InterviewStatus.SCHEDULED,
            InterviewStatus.RESCHEDULED
    );

    private final InterviewRepository interviewRepository;
    private final InterviewAssignmentRepository interviewAssignmentRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserWorkingHoursRepository userWorkingHoursRepository;
    private final UserAvailabilityExceptionRepository userAvailabilityExceptionRepository;

    /**
     * Detects scheduling conflicts across interviewers, working hours, availability exceptions,
     * and candidate's other interviews using the half-open interval rule [startA, endA) and [startB, endB).
     */
    @Transactional(readOnly = true)
    public InterviewConflictCheckResponse detectConflicts(
            Long companyId,
            Long interviewId,
            Long applicationId,
            List<Long> interviewerIds,
            LocalDateTime proposedStartUtc,
            int durationMinutes,
            Long excludeInterviewId
    ) {
        if (proposedStartUtc == null || durationMinutes <= 0) {
            return InterviewConflictCheckResponse.noConflict();
        }

        LocalDateTime proposedEndUtc = proposedStartUtc.plusMinutes(durationMinutes);
        List<InterviewConflictItemDto> conflicts = new ArrayList<>();

        // 1. Resolve interviewers to validate
        Set<Long> targetInterviewerIds = new LinkedHashSet<>();
        if (interviewerIds != null && !interviewerIds.isEmpty()) {
            targetInterviewerIds.addAll(interviewerIds);
        }

        Interview currentInterview = null;
        if (interviewId != null) {
            currentInterview = interviewRepository.findById(interviewId).orElse(null);
            if (currentInterview != null) {
                if (currentInterview.getInterviewer() != null) {
                    targetInterviewerIds.add(currentInterview.getInterviewer().getId());
                }
                List<InterviewAssignment> assignments = interviewAssignmentRepository.findByInterviewId(interviewId);
                for (InterviewAssignment a : assignments) {
                    if (a.getStatus() != AssignmentStatus.DECLINED && a.getInterviewer() != null) {
                        targetInterviewerIds.add(a.getInterviewer().getId());
                    }
                }
                if (applicationId == null && currentInterview.getApplication() != null) {
                    applicationId = currentInterview.getApplication().getId();
                }
            }
        }

        // 2. Validate Interviewers Conflicts
        for (Long interviewerId : targetInterviewerIds) {
            validateInterviewerInterviewOverlap(interviewerId, proposedStartUtc, proposedEndUtc, excludeInterviewId, conflicts);
            validateInterviewerWorkingHours(interviewerId, proposedStartUtc, proposedEndUtc, conflicts);
            validateInterviewerExceptions(interviewerId, proposedStartUtc, proposedEndUtc, conflicts);
        }

        // 3. Validate Candidate Conflict
        if (applicationId != null) {
            validateCandidateConflict(applicationId, proposedStartUtc, proposedEndUtc, excludeInterviewId, conflicts);
        }

        if (conflicts.isEmpty()) {
            return InterviewConflictCheckResponse.noConflict();
        }
        return InterviewConflictCheckResponse.ofConflicts(conflicts);
    }

    /**
     * Validates that no conflicts exist. If conflicts exist, throws InterviewScheduleConflictException.
     */
    @Transactional(readOnly = true)
    public void validateNoConflict(
            Long companyId,
            Long interviewId,
            Long applicationId,
            List<Long> interviewerIds,
            LocalDateTime proposedStartUtc,
            int durationMinutes,
            Long excludeInterviewId
    ) {
        InterviewConflictCheckResponse result = detectConflicts(
                companyId, interviewId, applicationId, interviewerIds, proposedStartUtc, durationMinutes, excludeInterviewId
        );
        if (result.isHasConflict()) {
            InterviewConflictItemDto first = result.getConflicts().get(0);
            throw new InterviewScheduleConflictException(first.getMessage());
        }
    }

    private void validateInterviewerInterviewOverlap(
            Long interviewerId,
            LocalDateTime proposedStart,
            LocalDateTime proposedEnd,
            Long excludeInterviewId,
            List<InterviewConflictItemDto> conflicts
    ) {
        // Direct primary interviewer interviews
        List<Interview> primaryInterviews = interviewRepository.findByInterviewerIdAndStatusIn(interviewerId, ACTIVE_STATUSES);
        Set<Long> evaluatedInterviewIds = new HashSet<>();

        for (Interview iv : primaryInterviews) {
            evaluatedInterviewIds.add(iv.getId());
            checkAndAddInterviewConflict(iv, interviewerId, proposedStart, proposedEnd, excludeInterviewId, conflicts);
        }

        // Panel assignment interviews
        List<InterviewAssignment> panelAssignments = interviewAssignmentRepository.findByInterviewerId(interviewerId);
        for (InterviewAssignment assign : panelAssignments) {
            if (assign.getStatus() == AssignmentStatus.DECLINED) continue;
            Interview iv = assign.getInterview();
            if (iv != null && ACTIVE_STATUSES.contains(iv.getStatus()) && !evaluatedInterviewIds.contains(iv.getId())) {
                evaluatedInterviewIds.add(iv.getId());
                checkAndAddInterviewConflict(iv, interviewerId, proposedStart, proposedEnd, excludeInterviewId, conflicts);
            }
        }
    }

    private void checkAndAddInterviewConflict(
            Interview iv,
            Long interviewerId,
            LocalDateTime proposedStart,
            LocalDateTime proposedEnd,
            Long excludeInterviewId,
            List<InterviewConflictItemDto> conflicts
    ) {
        if (excludeInterviewId != null && iv.getId().equals(excludeInterviewId)) {
            return;
        }
        LocalDateTime start = iv.getScheduledAt();
        if (start == null) return;
        int dur = iv.getDurationMinutes() != null ? iv.getDurationMinutes() : 60;
        LocalDateTime end = start.plusMinutes(dur);

        // Half-open interval overlap rule: [startA, endA) and [startB, endB)
        if (start.isBefore(proposedEnd) && end.isAfter(proposedStart)) {
            conflicts.add(InterviewConflictItemDto.builder()
                    .category("INTERVIEW_OVERLAP")
                    .participantRole("INTERVIEWER")
                    .participantId(interviewerId)
                    .conflictingStartTime(start)
                    .conflictingEndTime(end)
                    .message("Interviewer (ID " + interviewerId + ") has a conflicting interview between " + start + " and " + end)
                    .build());
        }
    }

    private void validateInterviewerWorkingHours(
            Long interviewerId,
            LocalDateTime proposedStart,
            LocalDateTime proposedEnd,
            List<InterviewConflictItemDto> conflicts
    ) {
        DayOfWeek dayOfWeek = proposedStart.getDayOfWeek();
        List<UserWorkingHours> hoursList = userWorkingHoursRepository.findByUserIdAndDayOfWeekAndIsActiveTrueOrderByStartTimeAsc(interviewerId, dayOfWeek);
        if (hoursList == null || hoursList.isEmpty()) {
            // No strict working hours configured; open availability
            return;
        }

        LocalTime reqStartTime = proposedStart.toLocalTime();
        LocalTime reqEndTime = proposedEnd.toLocalTime();

        boolean covered = false;
        for (UserWorkingHours wh : hoursList) {
            if (!wh.isActive()) continue;
            // Proposed interview must fall entirely within configured working hours
            if (!reqStartTime.isBefore(wh.getStartTime()) && !reqEndTime.isAfter(wh.getEndTime())) {
                covered = true;
                break;
            }
        }

        if (!covered) {
            conflicts.add(InterviewConflictItemDto.builder()
                    .category("OUTSIDE_WORKING_HOURS")
                    .participantRole("INTERVIEWER")
                    .participantId(interviewerId)
                    .conflictingStartTime(proposedStart)
                    .conflictingEndTime(proposedEnd)
                    .message("Interviewer (ID " + interviewerId + ") is not scheduled within working hours on " + dayOfWeek)
                    .build());
        }
    }

    private void validateInterviewerExceptions(
            Long interviewerId,
            LocalDateTime proposedStart,
            LocalDateTime proposedEnd,
            List<InterviewConflictItemDto> conflicts
    ) {
        List<UserAvailabilityException> exceptions = userAvailabilityExceptionRepository.findByUserIdAndExceptionDateOrderByStartTimeAsc(
                interviewerId, proposedStart.toLocalDate()
        );

        for (UserAvailabilityException ex : exceptions) {
            if (ex.isAvailable()) continue; // Exception is marked available

            if (ex.isAllDay()) {
                conflicts.add(InterviewConflictItemDto.builder()
                        .category("UNAVAILABLE_EXCEPTION")
                        .participantRole("INTERVIEWER")
                        .participantId(interviewerId)
                        .conflictingStartTime(proposedStart.toLocalDate().atStartOfDay())
                        .conflictingEndTime(proposedStart.toLocalDate().atTime(23, 59, 59))
                        .message("Interviewer (ID " + interviewerId + ") has marked " + proposedStart.toLocalDate() + " as unavailable")
                        .build());
                return;
            }

            if (ex.getStartTime() != null && ex.getEndTime() != null) {
                LocalDateTime exStart = proposedStart.toLocalDate().atTime(ex.getStartTime());
                LocalDateTime exEnd = proposedStart.toLocalDate().atTime(ex.getEndTime());

                if (exStart.isBefore(proposedEnd) && exEnd.isAfter(proposedStart)) {
                    conflicts.add(InterviewConflictItemDto.builder()
                            .category("UNAVAILABLE_EXCEPTION")
                            .participantRole("INTERVIEWER")
                            .participantId(interviewerId)
                            .conflictingStartTime(exStart)
                            .conflictingEndTime(exEnd)
                            .message("Interviewer (ID " + interviewerId + ") is unavailable between " + exStart.toLocalTime() + " and " + exEnd.toLocalTime())
                            .build());
                }
            }
        }
    }

    private void validateCandidateConflict(
            Long applicationId,
            LocalDateTime proposedStart,
            LocalDateTime proposedEnd,
            Long excludeInterviewId,
            List<InterviewConflictItemDto> conflicts
    ) {
        JobApplication application = jobApplicationRepository.findById(applicationId).orElse(null);
        if (application == null || application.getUser() == null) {
            return;
        }

        Long candidateUserId = application.getUser().getId();
        List<Interview> candidateInterviews = interviewRepository.findByApplicationUserIdAndStatusIn(candidateUserId, ACTIVE_STATUSES);

        for (Interview iv : candidateInterviews) {
            if (excludeInterviewId != null && iv.getId().equals(excludeInterviewId)) {
                continue;
            }
            LocalDateTime start = iv.getScheduledAt();
            if (start == null) continue;
            int dur = iv.getDurationMinutes() != null ? iv.getDurationMinutes() : 60;
            LocalDateTime end = start.plusMinutes(dur);

            // Half-open interval overlap rule
            if (start.isBefore(proposedEnd) && end.isAfter(proposedStart)) {
                conflicts.add(InterviewConflictItemDto.builder()
                        .category("CANDIDATE_CONFLICT")
                        .participantRole("CANDIDATE")
                        .participantId(candidateUserId)
                        .conflictingStartTime(start)
                        .conflictingEndTime(end)
                        .message("Candidate has another interview scheduled between " + start + " and " + end)
                        .build());
            }
        }
    }
}
