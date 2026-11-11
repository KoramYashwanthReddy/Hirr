package com.hyrrapp.modules.referral.superadmin.policy.dto;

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
public class PolicyDiffResultDto {
    private String policyKey;
    private Integer draftVersionNumber;
    private Integer activeVersionNumber;
    private String summary;
    @Builder.Default
    private List<FieldDiffDto> fieldDifferences = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FieldDiffDto {
        private String fieldName;
        private String oldValue;
        private String newValue;
        private String impactExplanation;
    }
}

