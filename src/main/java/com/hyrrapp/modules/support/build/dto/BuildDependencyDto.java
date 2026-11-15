package com.hyrrapp.modules.support.build.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BuildDependencyDto {
    private String source;
    private String target;
    private String type;
    private String scope;
    private String purpose;
    private String classification;
    private String validationStatus;
}

