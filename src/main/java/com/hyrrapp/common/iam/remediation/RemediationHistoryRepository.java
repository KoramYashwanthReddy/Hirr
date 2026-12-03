package com.hyrrapp.common.iam.remediation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RemediationHistoryRepository extends JpaRepository<RemediationHistoryEntity, Long> {
    List<RemediationHistoryEntity> findByRemediationCaseIdOrderByCreatedAtDescIdDesc(Long remediationCaseId);
}
