package com.hyrrapp.modules.referral.superadmin.killswitch.dto;

import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlAction;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlScope;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmergencyControlAuditDto {

    private Long id;
    private Long controlId;
    private ReferralEmergencyControlType controlType;
    private EmergencyControlScope scope;
    private Long targetCampaignId;
    private EmergencyControlAction action;
    private String reason;
    private String incidentReference;
    private Long operatorUserId;
    private String operatorEmail;
    private Boolean previousStateActive;
    private Boolean newStateActive;
    private LocalDateTime createdAt;
}

