package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Tenant ownership classification, relational integrity chain, and RLS coverage for a referral table (Module 06).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralTableOwnershipDto {

    private String tableName;
    private String entityClass;
    private String ownershipCategory;
    private String tenantColumn;
    private String personalOwnerColumn;
    private String parentIntegrityChain;
    private List<String> compositeForeignKeys;
    private List<String> scopedRepositoryMethods;
    private boolean rlsEnabled;
    private List<String> rlsPolicyNames;
}

