package com.hyrrapp.search.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

/**
 * Privacy-safe DTO for public or tenant-scoped popular searches (Module 33).
 *
 * <p>Never exposes individual user identifiers, user counts, or exact submission logs.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PopularSearchDto {
    private String query;
    private String category;
    private Integer rank;
}

