package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.IntegrationScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationOwnershipDto {

    private Long instanceId;
    private String instanceKey;
    private String name;
    private String providerId;
    private IntegrationScope scope;

    // Tenant / Company ownership
    private Long companyId;
    private String companyName;
    private String companyStatus;
    private boolean companyActive;

    // Personal user ownership
    private Long userId;
    private String userEmail;
    private String userName;
    private boolean userActive;

    // Audit and actor tracking
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Caller authorization in context
    private String callerRole;
    private boolean canModify;
    private boolean canTransfer;
    private boolean canDisconnect;

    // Integrity diagnostic checks
    private boolean invariantsValid;
    private List<String> integrityIssues;
}
