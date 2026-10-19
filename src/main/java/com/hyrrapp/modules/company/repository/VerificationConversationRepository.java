package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationConversation;
import com.hyrrapp.modules.company.entity.VerificationStageType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VerificationConversationRepository extends JpaRepository<VerificationConversation, Long> {

    Optional<VerificationConversation> findByIdAndCompanyId(Long id, Long companyId);

    List<VerificationConversation> findByVerificationCaseIdOrderByLastMessageAtDesc(Long verificationCaseId);

    List<VerificationConversation> findByCompanyIdOrderByLastMessageAtDesc(Long companyId);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndStatus(Long companyId, String status);

    Optional<VerificationConversation> findFirstByVerificationCaseIdAndStageTypeAndCorrectionRequestIdAndStatus(
            Long caseId, VerificationStageType stageType, Long correctionRequestId, String status
    );

    Optional<VerificationConversation> findFirstByVerificationCaseIdAndTopicIgnoreCaseAndStatus(
            Long caseId, String topic, String status
    );

    @Query("SELECT c FROM VerificationConversation c " +
            "WHERE c.company.id = :companyId " +
            "AND (:status IS NULL OR c.status = :status) " +
            "AND (:stageType IS NULL OR c.stageType = :stageType) " +
            "AND (CAST(:search AS string) IS NULL OR LOWER(c.topic) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%'))) " +
            "ORDER BY c.lastMessageAt DESC")
    Page<VerificationConversation> searchConversations(
            @Param("companyId") Long companyId,
            @Param("status") String status,
            @Param("stageType") VerificationStageType stageType,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("SELECT COUNT(c) FROM VerificationConversation c " +
            "WHERE c.company.id = :companyId " +
            "AND c.status = 'ACTIVE' " +
            "AND EXISTS (" +
            "   SELECT m FROM VerificationMessage m " +
            "   WHERE m.conversation.id = c.id " +
            "   AND m.senderRole IN ('COMPLIANCE_REVIEWER', 'SYSTEM') " +
            "   AND m.isInternalOnly = false " +
            "   AND m.createdAt = (" +
            "       SELECT MAX(m2.createdAt) FROM VerificationMessage m2 " +
            "       WHERE m2.conversation.id = c.id AND m2.isInternalOnly = false" +
            "   )" +
            ")")
    long countAwaitingCompanyResponse(@Param("companyId") Long companyId);
}
