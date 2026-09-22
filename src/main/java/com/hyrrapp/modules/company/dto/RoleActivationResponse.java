package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.ActivationStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoleActivationResponse {

    private Long activationId;
    private Long userId;
    private String userEmail;
    private String userName;
    private String phone;
    private Long companyId;
    private String companyName;
    private Long invitationId;
    private CompanyRole targetRole;
    private String targetRoleDisplayName;
    private ActivationStatus status;
    private Integer currentStep;
    private Integer completionPercentage;
    private Boolean verified;
    private LocalDateTime verifiedAt;
    
    // Parsed role onboarding payload
    private Map<String, Object> roleData;
    
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
