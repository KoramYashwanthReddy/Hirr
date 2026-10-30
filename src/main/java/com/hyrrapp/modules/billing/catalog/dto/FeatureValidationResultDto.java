package com.hyrrapp.modules.billing.catalog.dto;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureValidationResultDto {
    private boolean valid;
    @Builder.Default
    private List<String> errors = new ArrayList<>();
    @Builder.Default
    private List<String> warnings = new ArrayList<>();
    private String validatedConfigJson;

    public static FeatureValidationResultDto success(String configJson) {
        return FeatureValidationResultDto.builder()
                .valid(true)
                .validatedConfigJson(configJson)
                .build();
    }

    public static FeatureValidationResultDto failure(List<String> errors) {
        return FeatureValidationResultDto.builder()
                .valid(false)
                .errors(errors != null ? errors : new ArrayList<>())
                .build();
    }
}

