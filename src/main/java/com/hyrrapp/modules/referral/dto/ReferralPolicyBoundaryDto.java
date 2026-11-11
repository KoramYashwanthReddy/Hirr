package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralPolicyBoundaryDto {
    private String boundaryId;
    private String name;
    private String description;
    private String platformAuthority;
    private String companyConfigurability;
    private List<String> immutableInvariants;
    private String financialDecouplingPolicy;
}

