package com.hyrrapp.common.secrets.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SecretsSummaryDto {
    private Integer hygieneScore;
    private Integer totalSecrets;
    private Integer activeSecrets;
    private Integer inFlightRotations;
    private Integer insecureConfigCount;
    private Integer upcomingRotationsCount;
}

