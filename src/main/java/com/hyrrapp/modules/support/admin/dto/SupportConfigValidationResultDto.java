package com.hyrrapp.modules.support.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportConfigValidationResultDto {

    private boolean valid;
    private SupportConfigurationDomain domain;
    private List<String> errors;
    private List<String> warnings;
    private boolean conflictDetected;
    private String conflictDetails;
    private String validatedBy;
}

