package com.hyrrapp.modules.support.selfservice.portal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SelfServiceAuthContext {
    private Long userId;
    private String userEmail;
    private String userName;
    private String userRole; // ROLE_ANONYMOUS, ROLE_CANDIDATE, ROLE_RECRUITER, ROLE_COMPANY_ADMIN, ROLE_SUPPORT_ADMIN, etc.
    private String companyId;
    private boolean authenticated;
    private boolean supportStaff;
    private boolean contentAdmin;
    private boolean auditor;
}

