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
public class ReferralTableMetadataDto {
    private String tableName;
    private String entityClass;
    private String primaryKey;
    private int columnCount;
    private int foreignKeyCount;
    private int indexCount;
    private boolean tenantScoped;
    private String tenantColumn;
    private List<String> keyConstraints;
    private String status;
    private String description;
}

