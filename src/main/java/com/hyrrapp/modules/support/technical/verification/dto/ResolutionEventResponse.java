package com.hyrrapp.modules.support.technical.verification.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolutionEventResponse {

    private Long id;
    private Long resolutionId;
    private String eventType;
    private String previousState;
    private String newState;
    private String description;
    private String actorId;
    private String actorUsername;
    private LocalDateTime createdAt;
}

