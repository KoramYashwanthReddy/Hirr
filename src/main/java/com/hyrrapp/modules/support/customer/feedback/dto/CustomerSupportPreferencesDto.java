package com.hyrrapp.modules.support.customer.feedback.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerSupportPreferencesDto {

    private Long userId;

    @Builder.Default
    private boolean emailNotificationsEnabled = true;

    @Builder.Default
    private boolean inAppNotificationsEnabled = true;

    @Builder.Default
    private boolean feedbackInvitationsEnabled = true;

    @Builder.Default
    private String preferredChannel = "IN_APP";

    @Builder.Default
    private boolean mandatorySecurityAlertsEnabled = true;

    private Instant updatedAt;
}

