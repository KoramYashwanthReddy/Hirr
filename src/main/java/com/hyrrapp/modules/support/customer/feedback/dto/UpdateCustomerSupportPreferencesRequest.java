package com.hyrrapp.modules.support.customer.feedback.dto;

import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCustomerSupportPreferencesRequest {

    private Boolean emailNotificationsEnabled;

    private Boolean inAppNotificationsEnabled;

    private Boolean feedbackInvitationsEnabled;

    @Pattern(regexp = "^(?i)(IN_APP|EMAIL)$", message = "preferredChannel must be either 'IN_APP' or 'EMAIL'")
    private String preferredChannel;
}

