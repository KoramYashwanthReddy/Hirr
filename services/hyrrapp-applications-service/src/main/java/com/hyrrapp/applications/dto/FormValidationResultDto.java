package com.hyrrapp.applications.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FormValidationResultDto {
    private boolean valid;
    private List<String> errors;
    private Map<String, Object> sanitizedAnswers;
}
