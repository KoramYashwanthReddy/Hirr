package com.hyrrapp.modules.integration.adapter.core;

import com.hyrrapp.modules.integration.dto.ConfigFieldSchemaDto;
import lombok.Builder;
import lombok.Getter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Result of validating provider configuration parameters.
 */
@Getter
@Builder
public class AdapterConfigValidationResult {

    private final boolean valid;

    @Builder.Default
    private final List<String> errors = new ArrayList<>();

    @Builder.Default
    private final Map<String, String> fieldErrors = new HashMap<>();

    @Builder.Default
    private final List<ConfigFieldSchemaDto> expectedFields = new ArrayList<>();

    public static AdapterConfigValidationResult success(List<ConfigFieldSchemaDto> fields) {
        return AdapterConfigValidationResult.builder()
                .valid(true)
                .expectedFields(fields != null ? fields : Collections.emptyList())
                .build();
    }

    public static AdapterConfigValidationResult failure(List<String> errors, Map<String, String> fieldErrors, List<ConfigFieldSchemaDto> fields) {
        return AdapterConfigValidationResult.builder()
                .valid(false)
                .errors(errors != null ? errors : Collections.emptyList())
                .fieldErrors(fieldErrors != null ? fieldErrors : Collections.emptyMap())
                .expectedFields(fields != null ? fields : Collections.emptyList())
                .build();
    }
}
