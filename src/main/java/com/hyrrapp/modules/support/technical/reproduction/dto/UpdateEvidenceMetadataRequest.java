package com.hyrrapp.modules.support.technical.reproduction.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateEvidenceMetadataRequest {
    private String title;
    private String description;
    private String visibility;
    private Boolean isSensitive;
    private String lifecycleStatus;
    private String verificationStatus;
}

