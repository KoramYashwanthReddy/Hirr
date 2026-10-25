package com.hyrrapp.interview.dto;

import com.hyrrapp.interview.entity.InterviewStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewStatusHistoryResponse {

    private Long id;
    private Long interviewId;
    private InterviewStatus previousStatus;
    private InterviewStatus newStatus;
    private Long changedByUserId;
    private String reason;
    private LocalDateTime changedAt;
}
