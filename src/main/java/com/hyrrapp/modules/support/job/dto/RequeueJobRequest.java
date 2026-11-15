package com.hyrrapp.modules.support.job.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequeueJobRequest {

    @NotBlank(message = "reason is required")
    private String reason;
}

