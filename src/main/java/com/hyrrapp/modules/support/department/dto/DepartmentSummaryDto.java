package com.hyrrapp.modules.support.department.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DepartmentSummaryDto {
    private int totalDepartments;
    private int activeDepartments;
    private int inactiveDepartments;
    private int totalTeams;
    private int totalQueues;
    private Map<String, Integer> teamsByDepartment;
}

