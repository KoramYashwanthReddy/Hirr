package com.hyrrapp.modules.support.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidationErrorDetailDto {
    private String fieldPath;
    private String errorCode;
    private String message;
    private String severity; // ERROR, WARNING
    private boolean blocksPublication;
}

