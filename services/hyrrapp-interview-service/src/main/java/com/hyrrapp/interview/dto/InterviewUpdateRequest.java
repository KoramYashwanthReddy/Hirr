package com.hyrrapp.interview.dto;

import com.hyrrapp.interview.entity.InterviewRound;
import com.hyrrapp.interview.entity.InterviewType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewUpdateRequest {

    private String interviewTitle;
    private String description;
    private InterviewRound round;
    private InterviewType interviewType;
    private Integer durationMinutes;
    private String timezone;
    private String location;
    private String meetingLink;
    private String meetingPlatform;
    private String keyFocusAreas;
    private String notes;
}
