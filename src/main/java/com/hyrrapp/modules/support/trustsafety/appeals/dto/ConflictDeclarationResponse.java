package com.hyrrapp.modules.support.trustsafety.appeals.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConflictDeclarationResponse {

    private Long id;
    private Long appealId;
    private String appealReference;
    private String reviewerId;
    private String reviewerName;
    private String conflictCategory;
    private String conflictDescription;
    private String reassignmentAction;
    private String reassignedToId;
    private LocalDateTime declaredAt;
}

