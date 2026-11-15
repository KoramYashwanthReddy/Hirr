package com.hyrrapp.common.tenant.isolation.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class TenantSecurityPolicyDto {
    private String policyId;
    private String policyName;
    private String defaultMode; // FAIL_CLOSED, TIME_BOUNDED_GRANT
    private Boolean antiIdorEnabled;
    private String maskingStatus; // NOT_FOUND_404, FORBIDDEN_403
    private Boolean crossCompanyAllowed;
    private String description;
    private Instant createdAt;
}

