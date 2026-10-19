package com.hyrrapp.modules.interview.dto;

import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewUpdateRequest {

    private InterviewRound round;

    private InterviewType interviewType;

    @Min(value = 15, message = "Duration must be at least 15 minutes")
    @Max(value = 480, message = "Duration cannot exceed 480 minutes (8 hours)")
    private Integer durationMinutes;

    @Size(max = 500, message = "Location cannot exceed 500 characters")
    private String location;

    @Size(max = 1000, message = "Meeting link cannot exceed 1000 characters")
    private String meetingLink;

    private com.hyrrapp.modules.calendar.entity.MeetingMode meetingMode;

    private com.hyrrapp.modules.calendar.entity.MeetingProvider meetingProvider;

    @Size(max = 255, message = "Conference ID cannot exceed 255 characters")
    private String conferenceId;

    @Size(max = 100, message = "Dial-in number cannot exceed 100 characters")
    private String dialInNumber;

    @Size(max = 50, message = "Dial-in PIN cannot exceed 50 characters")
    private String dialInPin;

    @Size(max = 1000, message = "Meeting instructions cannot exceed 1000 characters")
    private String meetingInstructions;

    private Boolean regenerateMeetingLink;

    @Size(max = 150, message = "Interviewer name cannot exceed 150 characters")
    private String interviewerName;

    @Email(message = "Interviewer email must be a valid email format")
    @Size(max = 150, message = "Interviewer email cannot exceed 150 characters")
    private String interviewerEmail;

    @Size(max = 2000, message = "Notes cannot exceed 2000 characters")
    private String notes;
}
