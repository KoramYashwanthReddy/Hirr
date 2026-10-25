package com.hyrrapp.search.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReindexRequest {
    private String entityType; // JOBS, COMPANIES, CANDIDATES, ALL
}
