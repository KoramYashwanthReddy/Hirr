package com.hyrrapp.modules.user.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TopCompanyResponse {
    private Long id;
    private String name;
    private String domain;
    private String description;
    private String location;
    private Long openRoles;
    private String logoText;
    private String companyClass;
    private String matchPercentage;
    private String spotlightTitle;
    private String spotlightDesc;
}
