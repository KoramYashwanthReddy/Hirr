package com.hyrrapp.modules.support.quality.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCalibrationSessionRequest {

    @NotBlank(message = "title is required")
    private String title;

    private String description;

    @NotBlank(message = "sampleTicketReference is required")
    private String sampleTicketReference;

    private String formId;

    private Integer formVersion;

    private LocalDateTime scheduledAt;

    @NotEmpty(message = "participantReviewerIds must not be empty")
    private List<Long> participantReviewerIds;
}

