package com.hyrrapp.modules.support.trustsafety.evidence.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvidenceItemResponse {

    private Long id;
    private String evidenceReference;
    private Long investigationId;
    private String investigationReference;
    private String evidenceType;
    private String title;
    private String description;
    private String sourceType;
    private String sourceReference;
    private Long sourceRecordId;
    private String sensitivityLevel;
    private String status;
    private String storageKey;
    private String originalFilename;
    private String mediaType;
    private Long fileSizeBytes;
    private String sha256Digest;
    private Boolean isVerified;
    private LocalDateTime lastVerifiedAt;
    private String registeredById;
    private String registeredByName;
    private LocalDateTime registeredAt;
    private LocalDateTime updatedAt;
}

