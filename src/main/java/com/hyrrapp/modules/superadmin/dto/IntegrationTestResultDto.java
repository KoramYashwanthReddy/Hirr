package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationTestResultDto {
    private String integrationKey;
    private String name;
    private Boolean success;
    private String message;
    private String latency;
    private String timestamp;
}
