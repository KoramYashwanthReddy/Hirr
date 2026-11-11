package com.hyrrapp.modules.referral.superadmin.killswitch.dto;

import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlScope;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActivateEmergencyControlRequest {

    @NotNull(message = "Control type is required")
    private ReferralEmergencyControlType controlType;

    @Builder.Default
    private EmergencyControlScope scope = EmergencyControlScope.GLOBAL;

    private Long targetCampaignId;

    @NotBlank(message = "Activation reason is mandatory for operational audit and governance")
    @Size(min = 5, max = 1000, message = "Reason must be between 5 and 1000 characters")
    private String reason;

    @Size(max = 100, message = "Incident reference cannot exceed 100 characters")
    private String incidentReference;
}

