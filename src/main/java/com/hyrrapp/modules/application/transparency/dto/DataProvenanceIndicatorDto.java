package com.hyrrapp.modules.application.transparency.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DataProvenanceIndicatorDto {

    private String fieldKey;
    private String label;

    /**
     * CONFIRMED_FACT, EMPLOYER_SLA, HISTORICAL_AGGREGATE, NOT_AVAILABLE
     */
    private String provenanceType;

    private String explanation;
}

