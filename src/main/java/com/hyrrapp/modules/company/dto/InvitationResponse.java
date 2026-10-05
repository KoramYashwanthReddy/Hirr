package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.InvitationStatus;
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
public class InvitationResponse {
    private Long id;
    private Long companyId;
    private String companyName;
    private String email;
    private String fullName;
    private String department;
    private CompanyRole role;
    private String accessType;
    private List<String> permissions;
    private String personalMessage;
    private String token;
    private InvitationStatus status;
    private String statusFormatted;
    private String invitedByName;
    private String invitedByEmail;
    private LocalDateTime expiresAt;
    private String expiresAtFormatted;
    private LocalDateTime lastEmailSentAt;
    private String lastEmailSentAtFormatted;
    private String lastEmailStatus;
    private LocalDateTime createdAt;
    private String createdAtFormatted;
}
