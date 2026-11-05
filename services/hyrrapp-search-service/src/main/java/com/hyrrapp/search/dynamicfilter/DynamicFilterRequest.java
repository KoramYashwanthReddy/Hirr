package com.hyrrapp.search.dynamicfilter;

import com.hyrrapp.search.document.SearchEntityType;
import lombok.*;

/**
 * Request payload for validating, previewing, and executing dynamic multi-criteria filter expressions (Module 65).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DynamicFilterRequest {

    private SearchEntityType domain;
    private String rawQuery;
    private DynamicFilterGroupDto filterGroup;
    private Integer page;
    private Integer size;
    private String sort;
}

