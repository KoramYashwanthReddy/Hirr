package com.hyrrapp.modules.support.quality.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RejectQualityReviewRequest {

    @NotBlank(message = "rejectionReason is required")
    private String rejectionReason;
}

