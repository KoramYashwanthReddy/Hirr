package com.hyrrapp.modules.support.audit.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerAuditRequest {

    @Size(max = 255, message = "Scope length must not exceed 255 characters")
    private String scope;

    @Size(max = 1000, message = "Notes length must not exceed 1000 characters")
    private String notes;
}

