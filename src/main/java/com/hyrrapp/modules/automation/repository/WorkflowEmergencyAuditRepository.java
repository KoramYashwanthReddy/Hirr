package com.hyrrapp.modules.automation.repository;

import com.hyrrapp.modules.automation.entity.WorkflowEmergencyAuditEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface WorkflowEmergencyAuditRepository extends JpaRepository<WorkflowEmergencyAuditEntity, Long> {

    Page<WorkflowEmergencyAuditEntity> findAllByOrderByTimestampDesc(Pageable pageable);
}

