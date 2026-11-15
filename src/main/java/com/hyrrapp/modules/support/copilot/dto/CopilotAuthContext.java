package com.hyrrapp.modules.support.copilot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CopilotAuthContext {
    private Long userId;
    private String userEmail;
    private String userName;
    private String userRole;
    private String companyScope; // GLOBAL or specific companyId
    private boolean canReadInternalNotes;
    private boolean auditor;
}

