package com.hyrrapp.common.tenant.isolation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ValidateTenantAccessRequest {
    @NotNull(message = "Resource company ID is required")
    private Long resourceCompanyId;

    @NotBlank(message = "Resource type is required")
    private String resourceType; // SUPPORT_TICKET, TICKET_MESSAGE, ATTACHMENT, BILLING_CASE, COMPANY_REPORT

    @NotBlank(message = "Resource ID is required")
    private String resourceId;

    private Long parentCompanyId; // For nested hierarchy validation
    private String parentResourceType;
    private String requestedOperation; // READ, WRITE, DELETE, EXPORT, DOWNLOAD
}

