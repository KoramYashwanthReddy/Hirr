package com.hyrrapp.interview.dto;

import com.hyrrapp.interview.entity.ParticipantRole;
import com.hyrrapp.interview.entity.ParticipantStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewParticipantResponse {

    private Long id;
    private Long interviewId;
    private Long userId;
    private String name;
    private String email;
    private ParticipantRole role;
    private ParticipantStatus status;
    private LocalDateTime assignedAt;
}
