package com.hyrrapp.common.processing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompleteJobRequest {

    @NotBlank(message = "claimToken is required")
    private String claimToken;

    @NotBlank(message = "workerId is required")
    private String workerId;

    private Map<String, Object> resultSummary;
}

