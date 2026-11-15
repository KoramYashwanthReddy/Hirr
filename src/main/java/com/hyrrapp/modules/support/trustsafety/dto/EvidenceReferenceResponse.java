package com.hyrrapp.modules.support.trustsafety.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvidenceReferenceResponse {

    private Long id;
    private Long investigationId;
    private String investigationReference;
    private String evidenceType;
    private String title;
    private String uriOrReference;
    private String description;
    private String hashOrFingerprint;
    private String uploadedById;
    private String uploadedByName;
    private LocalDateTime createdAt;
}

