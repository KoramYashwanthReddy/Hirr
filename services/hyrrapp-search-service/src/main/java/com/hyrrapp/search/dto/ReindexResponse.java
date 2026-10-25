package com.hyrrapp.search.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReindexResponse {
    private String entityType;
    private long totalIndexed;
    private long executionTimeMs;
    private String status;
}
