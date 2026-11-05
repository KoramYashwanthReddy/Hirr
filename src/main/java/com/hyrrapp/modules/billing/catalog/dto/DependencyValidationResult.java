package com.hyrrapp.modules.billing.catalog.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DependencyValidationResult {

    @Builder.Default
    private boolean valid = true;

    @Builder.Default
    private List<String> errors = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    @Builder.Default
    private Set<String> missingDependencies = new LinkedHashSet<>();

    @Builder.Default
    private Set<String> incompatibleFeatures = new LinkedHashSet<>();

    @Builder.Default
    private List<String> circularDependencyChains = new ArrayList<>();

    public void addError(String error) {
        this.valid = false;
        if (this.errors == null) {
            this.errors = new ArrayList<>();
        }
        this.errors.add(error);
    }

    public void addWarning(String warning) {
        if (this.warnings == null) {
            this.warnings = new ArrayList<>();
        }
        this.warnings.add(warning);
    }
}

