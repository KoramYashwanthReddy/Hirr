package com.hyrrapp.modules.support.incident.review.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewAuditLogResponse {

    private Long id;
    private Long reviewId;
    private String action;
    private String entityType;
    private Long entityId;
    private String details;
    private String previousState;
    private String newState;
    private String performedByUserId;
    private LocalDateTime timestamp;
}

