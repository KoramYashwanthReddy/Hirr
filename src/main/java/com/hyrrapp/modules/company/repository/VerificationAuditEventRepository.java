package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface VerificationAuditEventRepository extends JpaRepository<VerificationAuditEvent, Long> {

    List<VerificationAuditEvent> findByVerificationCaseIdOrderByCreatedAtDesc(Long verificationCaseId);

    List<VerificationAuditEvent> findByVerificationCaseCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<VerificationAuditEvent> findByVerificationStageIdOrderByCreatedAtDesc(Long verificationStageId);

    List<VerificationAuditEvent> findByVerificationCaseIdAndActionOrderByCreatedAtDesc(Long verificationCaseId, String action);
}
