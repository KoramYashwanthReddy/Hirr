package com.hyrrapp.modules.referral.privacy.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.common.event.catalog.DataSensitivity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReferralDataClassificationDto {

    private String categoryCode;
    private DataSensitivity sensitivity;
    private String storageLocation;
    private String fieldsDescription;
    private String purposeOfProcessing;
    private String authorizedRoles;
    private String retentionPolicyDefault;
    private String deletionBehavior;
    private String financialAuditConstraints;
}

