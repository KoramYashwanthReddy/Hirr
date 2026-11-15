package com.hyrrapp.modules.support.trustsafety.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AddRelatedEntityRequest {

    @NotBlank(message = "Entity type is required")
    private String entityType; // USER, COMPANY, JOB, RECRUITER, SUPPORT_CASE, PLATFORM_RESOURCE

    @NotBlank(message = "Entity ID is required")
    private String entityId;

    private String entityName;

    private String relationshipRole; // SUBJECT, REPORTED_ENTITY, REPORTER, WITNESS, AFFECTED_PARTY, RELATED_ENTITY

    private String notes;
}

