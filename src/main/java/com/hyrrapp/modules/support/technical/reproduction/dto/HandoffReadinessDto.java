package com.hyrrapp.modules.support.technical.reproduction.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HandoffReadinessDto {
    private Integer score;
    private Boolean isReady;
    private String recommendation;

    @Builder.Default
    private List<String> blockers = new ArrayList<>();

    @Builder.Default
    private List<String> passingChecks = new ArrayList<>();
}

