package com.hyrrapp.modules.hiringmanager.repository;

import com.hyrrapp.modules.hiringmanager.entity.JobRequisitionAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface JobRequisitionAuditRepository extends JpaRepository<JobRequisitionAudit, Long> {

    List<JobRequisitionAudit> findByRequisitionIdOrderByTimestampDesc(Long requisitionId);

    List<JobRequisitionAudit> findByCompanyIdOrderByTimestampDesc(Long companyId);
}
