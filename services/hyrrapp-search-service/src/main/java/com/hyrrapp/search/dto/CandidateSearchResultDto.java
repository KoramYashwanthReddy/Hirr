package com.hyrrapp.search.dto;

import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateSearchResultDto {
    private Long id;
    private Long userId;
    private String fullName;
    private String headline;
    private String location;
    private List<String> skills;
    private Integer experienceYears;
    private String currentCompany;
    private String avatarUrl;
    private Double score;
}
