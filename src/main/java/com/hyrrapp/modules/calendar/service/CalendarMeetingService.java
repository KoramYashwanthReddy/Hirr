package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.modules.calendar.dto.GenerateMeetingRequest;
import com.hyrrapp.modules.calendar.dto.MeetingDetailsDto;
import com.hyrrapp.modules.calendar.dto.MeetingProviderStatusDto;
import com.hyrrapp.modules.calendar.dto.UpdateMeetingRequest;
import com.hyrrapp.modules.calendar.dto.ValidateMeetingUrlResponse;

import java.util.List;

public interface CalendarMeetingService {

    List<MeetingProviderStatusDto> getMeetingProviders(String userEmail);

    MeetingDetailsDto generateMeeting(GenerateMeetingRequest request, String userEmail);

    MeetingDetailsDto getEventMeetingDetails(Long eventId, String userEmail);

    MeetingDetailsDto updateEventMeetingDetails(Long eventId, UpdateMeetingRequest request, String userEmail);

    MeetingDetailsDto getInterviewMeetingDetails(Long interviewId, String userEmail);

    MeetingDetailsDto updateInterviewMeetingDetails(Long interviewId, UpdateMeetingRequest request, String userEmail);

    ValidateMeetingUrlResponse validateMeetingUrl(String url);
}
