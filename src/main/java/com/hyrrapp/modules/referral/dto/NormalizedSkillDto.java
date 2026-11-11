package com.hyrrapp.modules.referral.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class NormalizedSkillDto {

    private String canonicalId;
    private String name;
    private String category;
    private String originalTerm;
    private String matchMethod;
    private Double confidenceScore;
    private List<String> synonyms;
    private List<String> complementarySkills;
}

