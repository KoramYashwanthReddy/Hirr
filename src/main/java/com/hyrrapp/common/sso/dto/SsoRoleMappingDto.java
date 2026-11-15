package com.hyrrapp.common.sso.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SsoRoleMappingDto {
    private Long id;
    private String mappingId;
    private String configId;
    private Long companyId;
    private String externalGroupName;
    private String targetCompanyRole;
    private Boolean isPrivileged;
    private Boolean isActive;
    private String approvedBy;
    private Instant createdAt;
}

