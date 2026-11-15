package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdoptionSignalDto {
    private String signalId;
    private Long companyId;
    private String signalKey;
    private String signalCategory;
    private String source;
    private Double valueNumeric;
    private String metadataJson;
    private LocalDateTime occurredAt;
    private LocalDateTime ingestedAt;
    private String idempotencyKey;
}

