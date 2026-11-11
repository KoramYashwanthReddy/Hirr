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
public class ReferralDomainConceptDto {
    private String conceptId;
    private String name;
    private String description;
    private String ownership;
    private List<String> keyInvariants;
    private List<String> referencedEntities;
    private String responsibleModule;
    private String deferredScope;
}

