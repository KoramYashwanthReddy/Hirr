package com.hyrrapp.modules.support.incident.impact.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AffectedCompanyResponse {

    private Long id;
    private Long assessmentId;
    private Long companyId;
    private String companyName;
    private String associationStatus;
    private String inclusionBasis;
    private String assessmentSource;
    private Boolean isRemoved;
    private String removalReason;
    private String removedById;
    private String removedByName;
    private LocalDateTime removedAt;
    private String createdById;
    private String createdByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

