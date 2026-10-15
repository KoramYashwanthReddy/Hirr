package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationAuditEvent;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface VerificationAuditEventRepository extends JpaRepository<VerificationAuditEvent, Long> {

    @Query("select e from VerificationAuditEvent e where e.verificationCase.id = :caseId order by e.createdAt desc, e.id desc")
    List<VerificationAuditEvent> findByVerificationCaseIdOrderByCreatedAtDesc(@Param("caseId") Long verificationCaseId);

    @Query("select e from VerificationAuditEvent e where e.verificationCase.company.id = :companyId order by e.createdAt desc, e.id desc")
    List<VerificationAuditEvent> findByVerificationCaseCompanyIdOrderByCreatedAtDesc(@Param("companyId") Long companyId);

    @Query("select e from VerificationAuditEvent e where e.verificationStage.id = :stageId order by e.createdAt desc, e.id desc")
    List<VerificationAuditEvent> findByVerificationStageIdOrderByCreatedAtDesc(@Param("stageId") Long verificationStageId);

    @Query("select e from VerificationAuditEvent e where e.verificationCase.id = :caseId and e.action = :action order by e.createdAt desc, e.id desc")
    List<VerificationAuditEvent> findByVerificationCaseIdAndActionOrderByCreatedAtDesc(
            @Param("caseId") Long verificationCaseId, @Param("action") String action);

    org.springframework.data.domain.Page<VerificationAuditEvent> findByStage(String stage, org.springframework.data.domain.Pageable pageable);

    org.springframework.data.domain.Page<VerificationAuditEvent> findByVerificationCaseId(
            Long verificationCaseId, org.springframework.data.domain.Pageable pageable);

    org.springframework.data.domain.Page<VerificationAuditEvent> findByVerificationCaseIdAndIsCompanyFacingTrue(
            Long verificationCaseId, org.springframework.data.domain.Pageable pageable);

    org.springframework.data.domain.Page<VerificationAuditEvent> findByVerificationCaseCompanyIdAndIsCompanyFacingTrue(
            Long companyId, org.springframework.data.domain.Pageable pageable);

    org.springframework.data.domain.Page<VerificationAuditEvent> findByVerificationCaseIdAndEventCategory(
            Long verificationCaseId, String eventCategory, org.springframework.data.domain.Pageable pageable);

    @Query("select e from VerificationAuditEvent e where e.verificationCase.id = :caseId and e.evidenceSnapshot is not null order by e.createdAt desc, e.id desc")
    List<VerificationAuditEvent> findDecisionSnapshotsByCaseId(@Param("caseId") Long caseId);

    @Query("select e from VerificationAuditEvent e where e.documentId = :docId order by e.createdAt desc, e.id desc")
    List<VerificationAuditEvent> findByDocumentIdOrderByCreatedAtDesc(@Param("docId") Long docId);

    @Query("select e from VerificationAuditEvent e where e.verificationCase.id = :caseId and e.documentId is not null order by e.createdAt desc, e.id desc")
    List<VerificationAuditEvent> findEvidenceEventsByCaseId(@Param("caseId") Long caseId);

    @Query("select e from VerificationAuditEvent e where e.verificationCase.id = :caseId and e.fieldName is not null order by e.createdAt desc, e.id desc")
    List<VerificationAuditEvent> findFieldChangesByCaseId(@Param("caseId") Long caseId);

    @Query("select e from VerificationAuditEvent e where " +
            "(:caseId is null or e.verificationCase.id = :caseId) and " +
            "(:companyId is null or e.verificationCase.company.id = :companyId) and " +
            "(:category is null or e.eventCategory = :category) and " +
            "(:stage is null or e.stage = :stage) and " +
            "(:actorEmail is null or lower(e.actorEmail) like lower(concat('%', :actorEmail, '%'))) and " +
            "(:outcome is null or e.outcome = :outcome) and " +
            "(:onlyCompanyFacing is null or e.isCompanyFacing = :onlyCompanyFacing) and " +
            "(:fromDate is null or e.createdAt >= :fromDate) and " +
            "(:toDate is null or e.createdAt <= :toDate) " +
            "order by e.createdAt desc, e.id desc")
    org.springframework.data.domain.Page<VerificationAuditEvent> searchAuditEvents(
            @Param("caseId") Long caseId,
            @Param("companyId") Long companyId,
            @Param("category") String category,
            @Param("stage") String stage,
            @Param("actorEmail") String actorEmail,
            @Param("outcome") String outcome,
            @Param("onlyCompanyFacing") Boolean onlyCompanyFacing,
            @Param("fromDate") java.time.LocalDateTime fromDate,
            @Param("toDate") java.time.LocalDateTime toDate,
            org.springframework.data.domain.Pageable pageable);
}
