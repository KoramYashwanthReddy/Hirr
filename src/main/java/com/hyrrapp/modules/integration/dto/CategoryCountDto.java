package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.IntegrationCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Category breakdown item with active provider count.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryCountDto {
    private IntegrationCategory category;
    private String displayName;
    private long providerCount;
}
