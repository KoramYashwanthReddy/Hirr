package com.hyrrapp.modules.support.technical.problem.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateWorkaroundStatusRequest {

    @NotBlank(message = "Status is required")
    private String status;

    private String notes;
}
