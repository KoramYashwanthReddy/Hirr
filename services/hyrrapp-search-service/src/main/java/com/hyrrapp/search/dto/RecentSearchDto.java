package com.hyrrapp.search.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RecentSearchDto {
    private Long id;
    private String query;
    private String category;
    private Long tenantId;
    private LocalDateTime createdAt;
}
