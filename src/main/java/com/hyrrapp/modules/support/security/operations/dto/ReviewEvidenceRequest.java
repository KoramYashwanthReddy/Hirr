package com.hyrrapp.modules.support.security.operations.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewEvidenceRequest {

    @NotBlank(message = "Review status cannot be blank")
    private String status; // VERIFIED, REJECTED, SUPERSEDED

    private String rationale;
}

