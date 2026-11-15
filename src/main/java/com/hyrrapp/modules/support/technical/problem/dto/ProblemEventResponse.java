package com.hyrrapp.modules.support.technical.problem.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProblemEventResponse {

    private Long eventId;
    private Long problemId;
    private String eventType;
    private String actorId;
    private String actorName;
    private String previousState;
    private String newState;
    private String details;
    private LocalDateTime createdAt;
}
