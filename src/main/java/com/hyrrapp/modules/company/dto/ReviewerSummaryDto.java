package com.hyrrapp.modules.company.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewerSummaryDto {
    private Long id;
    private String name;
    private String email;
    private String role;
    private long activeCasesCount;
}
