package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.DepartmentStatus;

import java.util.List;

public interface DepartmentService {

    DepartmentResponse createDepartment(Long companyId, CreateDepartmentRequest request);

    DepartmentResponse updateDepartment(Long companyId, Long departmentId, UpdateDepartmentRequest request);

    DepartmentResponse getDepartmentById(Long companyId, Long departmentId);

    List<DepartmentResponse> getCompanyDepartments(Long companyId, DepartmentStatus status);

    void deleteDepartment(Long companyId, Long departmentId);

    boolean checkCodeAvailable(Long companyId, String code, Long excludeId);

    List<DepartmentHeadCandidateResponse> getLeadershipCandidates(Long companyId);

    DepartmentSummaryResponse getDepartmentSummary(Long companyId);
}
