package com.hyrrapp.modules.dashboard.dto;

import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpcomingInterviewResponse {

    private Long id;
    private Long applicationId;
    private String companyName;
    private String jobTitle;
    private InterviewRound round;
    private InterviewType interviewType;
    private LocalDateTime scheduledAt;
    private Integer durationMinutes;
    private String location;
    private String meetingLink;

    public static UpcomingInterviewResponse fromEntity(Interview interview) {
        if (interview == null) {
            return null;
        }
        return UpcomingInterviewResponse.builder()
                .id(interview.getId())
                .applicationId(interview.getApplication() != null ? interview.getApplication().getId() : null)
                .companyName(interview.getApplication() != null ? interview.getApplication().getCompanyName() : null)
                .jobTitle(interview.getApplication() != null ? interview.getApplication().getJobTitle() : null)
                .round(interview.getRound())
                .interviewType(interview.getInterviewType())
                .scheduledAt(interview.getScheduledAt())
                .durationMinutes(interview.getDurationMinutes())
                .location(interview.getLocation())
                .meetingLink(interview.getMeetingLink())
                .build();
    }
}
