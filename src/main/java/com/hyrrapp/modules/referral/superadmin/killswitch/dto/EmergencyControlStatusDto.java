package com.hyrrapp.modules.referral.superadmin.killswitch.dto;

import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlScope;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType;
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
public class EmergencyControlStatusDto {

    private Long id;
    private ReferralEmergencyControlType controlType;
    private String displayName;
    private String description;
    private EmergencyControlScope scope;
    private Long targetCampaignId;
    private String targetCampaignTitle;
    private boolean active;
    private String reason;
    private String incidentReference;
    private String activatedByEmail;
    private LocalDateTime activatedAt;
    private String deactivatedByEmail;
    private LocalDateTime deactivatedAt;
    private Long version;
    private List<String> blockedOperations;
    private List<String> allowedOperations;
    private LocalDateTime updatedAt;
}

