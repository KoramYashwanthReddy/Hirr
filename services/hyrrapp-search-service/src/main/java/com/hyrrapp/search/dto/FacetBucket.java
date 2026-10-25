package com.hyrrapp.search.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FacetBucket {
    private String key;
    private String label;
    private long count;
}
