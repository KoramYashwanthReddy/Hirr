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
public class UpdateReadinessCheckRequest {

    @NotBlank(message = "status is required (PASS, FAIL, WAIVED)")
    private String status;

    private String failureDetails;
}
