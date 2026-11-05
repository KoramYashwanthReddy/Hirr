package com.hyrrapp.notification.portability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantImportResultDto {

    private boolean success;
    private Long tenantId;
    private int recordsImported;
    private boolean checksumVerified;
    private String message;

    @Builder.Default
    private List<String> validationErrors = new ArrayList<>();
}

