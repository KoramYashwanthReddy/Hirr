package com.hyrrapp.modules.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Paginated catalog response envelope.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CatalogPageResponse<T> {
    private List<T> items;
    private int currentPage;
    private int pageSize;
    private long totalItems;
    private int totalPages;
    private boolean isFirst;
    private boolean isLast;
}
