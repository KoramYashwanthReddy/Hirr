package com.hyrrapp.modules.support.privacy.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewPrivacyRequest {

    @NotBlank(message = "Decision is required (APPROVE or REJECT)")
    private String decision; // APPROVE, REJECT

    private String notes;

    private String rejectionReason;
}

