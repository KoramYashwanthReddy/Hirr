package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.CompanyRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicInvitationValidationResponse {

    private boolean valid;
    private String invitationToken;
    private Long companyId;
    private String companyName;
    private String invitedEmail;
    private String fullName;
    private String department;
    private CompanyRole role;
    private String roleDisplayName;
    private String invitedByName;
    private String expiresAtFormatted;
    private LocalDateTime expiresAt;
    private String companyDomain;
    private String companyLogoUrl;
    private String companyDescription;
    private String companyIndustry;
    private Integer jobsCount;
    private boolean requiresAccountCreation;
    private boolean isAlreadyMember;
    private String statusMessage;
}
