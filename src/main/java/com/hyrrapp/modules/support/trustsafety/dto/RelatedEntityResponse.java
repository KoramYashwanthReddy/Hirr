package com.hyrrapp.modules.support.trustsafety.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RelatedEntityResponse {

    private Long id;
    private Long investigationId;
    private String investigationReference;
    private String entityType;
    private String entityId;
    private String entityName;
    private String relationshipRole;
    private String notes;
    private String createdById;
    private LocalDateTime createdAt;
}

