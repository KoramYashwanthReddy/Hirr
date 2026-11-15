package com.hyrrapp.modules.support.department.service;

import com.hyrrapp.modules.support.department.dto.*;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.team.dto.SupportTeamDto;

import java.util.List;
import java.util.Optional;

public interface SupportDepartmentService {

    List<SupportDepartmentDto> listDepartments(String status, String scopeType, String search);

    Optional<SupportDepartmentDto> getDepartmentById(String departmentId);

    Optional<SupportDepartmentDto> getDepartmentByCode(String code);

    SupportDepartmentDto createDepartment(CreateDepartmentRequest request, String actingAdmin);

    Optional<SupportDepartmentDto> updateDepartment(String departmentId, UpdateDepartmentRequest request, String actingAdmin);

    Optional<SupportDepartmentDto> updateDepartmentStatus(String departmentId, UpdateDepartmentStatusRequest request, String actingAdmin);

    DepartmentSummaryDto getSummary();

    List<SupportTeamDto> getDepartmentTeams(String departmentId);

    List<SupportQueueDto> getDepartmentQueues(String departmentId);
}

