package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.modules.calendar.dto.*;

import java.time.LocalDate;
import java.util.List;

public interface CalendarAvailabilityService {

    WorkingHoursDto getWorkingHours(Long userId, String actorEmail);

    WorkingHoursDto updateWorkingHours(Long userId, UpdateWorkingHoursRequest request, String actorEmail);

    List<UserAvailabilityExceptionDto> getExceptions(Long userId, LocalDate fromDate, LocalDate toDate, String actorEmail);

    UserAvailabilityExceptionDto createException(Long userId, CreateAvailabilityExceptionRequest request, String actorEmail);

    void deleteException(Long exceptionId, String actorEmail);

    ConflictCheckResultDto checkConflicts(CheckConflictRequest request, String actorEmail);

    void validateNoConflicts(CheckConflictRequest request, String actorEmail);

    List<UserAvailabilityScheduleDto> queryAvailability(QueryAvailabilityRequest request, String actorEmail);

    List<AvailabilityIntervalDto> findAvailableSlots(QueryAvailabilityRequest request, String actorEmail);

    List<AvailabilitySlotDto> getSlots(Long userId, java.time.LocalDateTime from, java.time.LocalDateTime to, String actorEmail);

    AvailabilitySlotDto createSlot(Long userId, CreateAvailabilitySlotRequest request, String actorEmail);

    void deleteSlot(Long slotId, String actorEmail);

    InterviewSlotReservationDto reserveInterviewSlot(ReserveInterviewSlotRequest request, String actorEmail);

    void releaseInterviewSlot(Long interviewId, String actorEmail);
}
