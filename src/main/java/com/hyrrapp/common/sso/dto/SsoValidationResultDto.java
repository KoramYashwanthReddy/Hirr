package com.hyrrapp.common.sso.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SsoValidationResultDto {
    private boolean valid;
    private String configId;
    private String issuer;
    private List<String> passedChecks;
    private List<String> warnings;
    private List<String> errors;
}

