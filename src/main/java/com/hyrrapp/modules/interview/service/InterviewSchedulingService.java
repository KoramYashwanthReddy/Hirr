package com.hyrrapp.modules.interview.service;

import com.hyrrapp.modules.calendar.dto.CreateAvailabilityExceptionRequest;
import com.hyrrapp.modules.calendar.dto.UpdateWorkingHoursRequest;
import com.hyrrapp.modules.calendar.dto.UserAvailabilityExceptionDto;
import com.hyrrapp.modules.calendar.dto.WorkingHoursDto;
import com.hyrrapp.modules.interview.dto.*;

import java.time.LocalDate;
import java.util.List;

public interface InterviewSchedulingService {

    InterviewConflictCheckResponse checkConflicts(Long companyId, InterviewScheduleConflictCheckRequest request, String actorEmail);

    InterviewResponse scheduleInterview(Long companyId, Long interviewId, ScheduleInterviewRequest request, String actorEmail);

    InterviewResponse rescheduleInterview(Long companyId, Long interviewId, InterviewRescheduleRequest request, String actorEmail);

    InterviewResponse cancelInterview(Long companyId, Long interviewId, CancelInterviewRequest request, String actorEmail);

    InterviewScheduleDetailDto getInterviewSchedule(Long companyId, Long interviewId, String actorEmail, String targetTimezone);

    InterviewScheduleDetailDto getCandidateSchedule(Long candidateUserId, Long interviewId, String targetTimezone);

    List<InterviewScheduleDetailDto> listCandidateInterviews(Long candidateUserId, Long applicationId);

    InterviewerAvailabilityDto getInterviewerAvailability(Long companyId, Long interviewerId, LocalDate fromDate, LocalDate toDate, String actorEmail);

    WorkingHoursDto updateInterviewerWorkingHours(Long companyId, Long interviewerId, UpdateWorkingHoursRequest request, String actorEmail);

    UserAvailabilityExceptionDto createInterviewerException(Long companyId, Long interviewerId, CreateAvailabilityExceptionRequest request, String actorEmail);

    void deleteInterviewerException(Long companyId, Long interviewerId, Long exceptionId, String actorEmail);

    List<String> findAvailableSlots(Long companyId, Long interviewId, FindAvailableSlotsRequest request, String actorEmail);
}

