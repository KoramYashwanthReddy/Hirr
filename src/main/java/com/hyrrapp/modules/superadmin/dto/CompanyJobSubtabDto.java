package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyJobSubtabDto {
    private Long id;
    private String title;
    private String department;
    private String location;
    private String type;
    private String status;
    private long applicationsCount;
    private String postedDate;
}
