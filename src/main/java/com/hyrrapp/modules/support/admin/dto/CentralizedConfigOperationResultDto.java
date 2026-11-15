package com.hyrrapp.modules.support.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CentralizedConfigOperationResultDto {

    private boolean success;
    private SupportConfigurationDomain domain;
    private String configId;
    private String resultingStatus;
    private String message;
    private String auditId;
}

