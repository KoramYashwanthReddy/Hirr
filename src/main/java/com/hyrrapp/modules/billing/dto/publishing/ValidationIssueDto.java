package com.hyrrapp.modules.billing.dto.publishing;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidationIssueDto {
    private String field;
    private String code;
    private String message;
    private String severity; // "ERROR" or "WARNING"
}
