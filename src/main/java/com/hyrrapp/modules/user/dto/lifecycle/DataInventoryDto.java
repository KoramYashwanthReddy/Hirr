package com.hyrrapp.modules.user.dto.lifecycle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataInventoryDto {
    private String categoryName;
    private String description;
    private String storageLocation;
    private String classification; // PERSONAL, COMPANY_OWNED, OPERATIONAL, SECURITY
    private boolean accessibleBySelf;
    private boolean includedInExport;
    private String correctionMethod; // DIRECT_EDIT, FORMAL_REQUEST, NOT_APPLICABLE
    private String retentionRule;
    private String lifecycleOwner;
    private String dependencyImpact;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InventoryListResponse {
        private List<DataInventoryDto> categories;
        private int totalCategories;
    }
}
