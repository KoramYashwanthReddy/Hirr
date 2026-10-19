package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicCompanyCareersResponse {

    private CompanyProfileResponse company;
    private PublicCompanyJobDto featuredJob;
    private Long totalActiveJobs;
    private List<String> departments;
    private List<String> locations;
    private List<String> employmentTypes;
}
