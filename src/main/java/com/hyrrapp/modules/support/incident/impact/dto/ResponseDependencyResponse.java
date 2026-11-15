package com.hyrrapp.modules.support.incident.impact.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResponseDependencyResponse {

    private Long id;
    private Long requestId;
    private String requestReference;
    private Long dependsOnRequestId;
    private String dependsOnRequestReference;
    private String createdById;
    private LocalDateTime createdAt;
}

