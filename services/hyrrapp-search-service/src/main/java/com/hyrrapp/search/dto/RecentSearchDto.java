package com.hyrrapp.search.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecentSearchDto {
    private Long id;
    private String query;
    private String category;
    private LocalDateTime createdAt;
}
