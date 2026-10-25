package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.CompanyOperationalStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Authoritative response DTO containing the complete Tenant and Company descriptor.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyTenantDetailsResponse {

    /** Canonical Tenant Identifier (maps 1:1 to Company ID) */
    private Long tenantId;

    private Long companyId;
    private String companyName;
    private String legalRegisteredName;
    private String domain;
    private String website;
    private String industry;
    private String companySize;
    private String email;
    private String phone;
    private String country;
    private String state;
    private String city;
    private String address;
    private String description;
    private String logoUrl;

    /** Operational lifecycle state (ACTIVE, SUSPENDED, DEACTIVATED, etc.) */
    private CompanyOperationalStatus operationalStatus;

    /** Verification lifecycle state (SUBMITTED, UNDER_REVIEW, APPROVED, REJECTED, etc.) */
    private String verificationStatus;

    private Integer membersCount;
    private Integer jobsCount;

    /** Verified primary company owner metadata */
    private Long ownerUserId;
    private String ownerEmail;
    private String ownerName;

    private String riskLevel;
    private Integer riskScore;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
