package com.hyrrapp.common.continuity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApproveObjectiveRequest {

    @NotBlank(message = "decision is required (APPROVED or REJECTED)")
    private String decision;

    private String justification;
}
