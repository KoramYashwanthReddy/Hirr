package com.hyrrapp.modules.support.trustsafety.evidence.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateEvidenceMetadataRequest {

    private String title;
    private String description;
    private String status;

    @NotBlank(message = "Reason for modification is required")
    private String reason;
}

