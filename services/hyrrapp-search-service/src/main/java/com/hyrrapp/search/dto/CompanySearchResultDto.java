package com.hyrrapp.search.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanySearchResultDto {
    private Long id;
    private String name;
    private String industry;
    private String location;
    private String description;
    private String website;
    private String sizeRange;
    private String logoUrl;
    private Integer activeJobsCount;
    private Boolean verified;
    @Builder.Default
    private String status = "ACTIVE";
    private Double score;
}
