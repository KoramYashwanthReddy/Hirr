package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationJobType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnqueueJobRequest {

    @NotNull(message = "Job type is required")
    private VerificationJobType jobType;

    private Long companyId;
    private String referenceId;
    private String referenceType;
    private String payloadJson;
    private Integer priority;
    private String idempotencyKey;
    private String correlationId;
}
