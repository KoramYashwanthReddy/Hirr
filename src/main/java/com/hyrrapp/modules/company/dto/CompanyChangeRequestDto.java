package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyChangeRequestDto {
    private String section;
    private String targetField;
    private String currentValue;
    private String requestedValue;
    private String reason;
}
