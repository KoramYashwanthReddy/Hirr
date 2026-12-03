package com.hyrrapp.common.iam.compliance;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComplianceAuditHistoryRepository extends JpaRepository<ComplianceAuditHistoryEntity, Long> {
    List<ComplianceAuditHistoryEntity> findByControlIdOrderByCreatedAtDescIdDesc(Long controlId);
}
