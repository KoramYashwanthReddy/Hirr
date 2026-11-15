package com.hyrrapp.common.processing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FailJobRequest {

    @NotBlank(message = "claimToken is required")
    private String claimToken;

    @NotBlank(message = "workerId is required")
    private String workerId;

    @NotBlank(message = "errorCategory is required")
    private String errorCategory;

    @NotBlank(message = "errorMessage is required")
    private String errorMessage;
}

