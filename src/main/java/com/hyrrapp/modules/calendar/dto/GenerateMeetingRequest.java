package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.calendar.entity.MeetingMode;
import com.hyrrapp.modules.calendar.entity.MeetingProvider;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerateMeetingRequest {

    @Builder.Default
    private MeetingMode meetingMode = MeetingMode.VIDEO;

    private MeetingProvider meetingProvider;

    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private String timezone;

    @Size(max = 500, message = "Location must not exceed 500 characters")
    private String location;

    @Size(max = 1000, message = "Meeting link must not exceed 1000 characters")
    private String manualMeetingLink;

    @Size(max = 100, message = "Dial-in number must not exceed 100 characters")
    private String dialInNumber;

    @Size(max = 50, message = "Dial-in PIN must not exceed 50 characters")
    private String dialInPin;

    @Size(max = 255, message = "Conference ID must not exceed 255 characters")
    private String conferenceId;

    @Size(max = 1000, message = "Meeting instructions must not exceed 1000 characters")
    private String meetingInstructions;

    public MeetingProvider getProvider() {
        return meetingProvider;
    }

    public void setProvider(MeetingProvider provider) {
        this.meetingProvider = provider;
    }

    public static class GenerateMeetingRequestBuilder {
        public GenerateMeetingRequestBuilder provider(MeetingProvider provider) {
            this.meetingProvider = provider;
            return this;
        }
    }
}

