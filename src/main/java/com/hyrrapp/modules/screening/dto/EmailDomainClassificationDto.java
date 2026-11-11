package com.hyrrapp.modules.screening.dto;

import com.hyrrapp.modules.screening.model.DomainClassification;
import com.hyrrapp.modules.screening.model.DomainIntelligenceSourceType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailDomainClassificationDto {

    private Long id;
    private String domain;
    private DomainClassification classification;
    private DomainIntelligenceSourceType sourceType;
    private String sourceReference;
    private Boolean active;
    private LocalDateTime effectiveAt;
    private LocalDateTime expiresAt;
    private LocalDateTime lastCheckedAt;
    private String version;
    private String notes;
    private String explanation;
}

