package com.hyrrapp.modules.support.technical.problem.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewDetectionRequest {

    @NotBlank(message = "Review status is required")
    private String status;

    private String reviewNotes;

    private Long linkToProblemId;
}
