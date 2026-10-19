package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.calendar.entity.MeetingMode;
import com.hyrrapp.modules.calendar.entity.MeetingProvider;
import com.hyrrapp.modules.calendar.entity.MeetingStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MeetingDetailsDto {
    private MeetingMode meetingMode;
    private MeetingProvider meetingProvider;
    private MeetingStatus meetingStatus;
    private String joinUrl;
    private String location;
    private String conferenceId;
    private String dialInNumber;
    private String dialInPin;
    private String meetingInstructions;
    private String providerError;

    public String getMeetingUrl() {
        return joinUrl;
    }

    public void setMeetingUrl(String meetingUrl) {
        this.joinUrl = meetingUrl;
    }

    public String getMeetingLink() {
        return joinUrl;
    }

    public void setMeetingLink(String meetingLink) {
        this.joinUrl = meetingLink;
    }

    public static class MeetingDetailsDtoBuilder {
        public MeetingDetailsDtoBuilder meetingUrl(String meetingUrl) {
            this.joinUrl = meetingUrl;
            return this;
        }

        public MeetingDetailsDtoBuilder meetingLink(String meetingLink) {
            this.joinUrl = meetingLink;
            return this;
        }
    }
}

