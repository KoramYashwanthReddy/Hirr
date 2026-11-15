package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IngestAdoptionSignalRequest {

    @NotNull(message = "companyId is required")
    private Long companyId;

    @NotBlank(message = "signalKey is required")
    private String signalKey;

    @NotBlank(message = "signalCategory is required")
    private String signalCategory;

    private String source;

    private Double valueNumeric;

    private String metadataJson;

    private LocalDateTime occurredAt;

    private String idempotencyKey;
}

