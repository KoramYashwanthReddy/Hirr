package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DependencyValidationResult {

    private boolean valid;
    private String message;
    private List<String> detectedCycle;
}
