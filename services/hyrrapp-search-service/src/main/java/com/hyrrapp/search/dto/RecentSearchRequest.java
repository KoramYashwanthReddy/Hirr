package com.hyrrapp.search.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecentSearchRequest {
    private String query;
    private String category;
}
