package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.DepartmentStatus;
import com.hyrrapp.modules.company.entity.WorkMode;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DepartmentResponse {

    private Long id;
    private Long companyId;
    private String companyName;

    private String name;
    private String code;
    private String description;
    private String division;
    private String costCenter;

    // Department Head details
    private Long departmentHeadId;
    private String departmentHeadName;
    private String departmentHeadEmail;
    private String departmentHeadAvatar;
    private String departmentHeadTitle;

    // Secondary Head details
    private Long secondaryHeadId;
    private String secondaryHeadName;
    private String secondaryHeadEmail;

    private DepartmentStatus status;
    private Integer hiringQuota;
    private Long currentHeadcount;
    private Long openJobsCount;
    private Long pipelineCandidatesCount;
    private String budgetCode;
    private String location;
    private WorkMode workMode;

    private Boolean visibleToTeamMembers;
    private Boolean restrictJobCreation;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
