package com.hyrrapp.modules.support.quality.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignQualityReviewRequest {

    @NotBlank(message = "ticketReference is required")
    private String ticketReference;

    @NotNull(message = "reviewerId is required")
    private Long reviewerId;

    private String reviewerName;

    private String formId; // If null, defaults to active general form

    private Integer formVersion;
}

