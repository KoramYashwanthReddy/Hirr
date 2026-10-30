package com.hyrrapp.modules.hiringmanager.repository;

import com.hyrrapp.modules.hiringmanager.entity.CompanyRequisitionWorkflowTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyRequisitionWorkflowTemplateRepository extends JpaRepository<CompanyRequisitionWorkflowTemplate, Long> {

    List<CompanyRequisitionWorkflowTemplate> findByCompanyId(Long companyId);

    Optional<CompanyRequisitionWorkflowTemplate> findByCompanyIdAndDepartmentIgnoreCase(Long companyId, String department);

    Optional<CompanyRequisitionWorkflowTemplate> findByCompanyIdAndIsDefaultTrue(Long companyId);
}

