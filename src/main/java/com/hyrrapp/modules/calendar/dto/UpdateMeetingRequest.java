package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.calendar.entity.MeetingMode;
import com.hyrrapp.modules.calendar.entity.MeetingProvider;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateMeetingRequest {

    private MeetingMode meetingMode;

    private MeetingProvider meetingProvider;

    @Size(max = 500, message = "Location must not exceed 500 characters")
    private String location;

    @Size(max = 1000, message = "Meeting link must not exceed 1000 characters")
    private String meetingLink;

    @Size(max = 100, message = "Dial-in number must not exceed 100 characters")
    private String dialInNumber;

    @Size(max = 50, message = "Dial-in PIN must not exceed 50 characters")
    private String dialInPin;

    @Size(max = 1000, message = "Meeting instructions must not exceed 1000 characters")
    private String meetingInstructions;

    private Boolean regenerateProviderLink;

    public String getMeetingUrl() {
        return meetingLink;
    }

    public void setMeetingUrl(String meetingUrl) {
        this.meetingLink = meetingUrl;
    }

    public static class UpdateMeetingRequestBuilder {
        public UpdateMeetingRequestBuilder meetingUrl(String meetingUrl) {
            this.meetingLink = meetingUrl;
            return this;
        }
    }
}

