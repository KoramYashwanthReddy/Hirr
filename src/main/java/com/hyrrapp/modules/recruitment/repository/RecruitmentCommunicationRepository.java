package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.RecruitmentCommunication;
import com.hyrrapp.modules.recruitment.enums.CommunicationDeliveryStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecruitmentCommunicationRepository extends JpaRepository<RecruitmentCommunication, Long> {

    List<RecruitmentCommunication> findByApplicationIdOrderByCreatedAtAsc(Long applicationId);

    List<RecruitmentCommunication> findByCompanyIdAndApplicationIdOrderByCreatedAtDesc(Long companyId, Long applicationId);

    Page<RecruitmentCommunication> findByCompanyIdAndApplicationIdOrderByCreatedAtDesc(Long companyId, Long applicationId, Pageable pageable);

    List<RecruitmentCommunication> findByCompanyIdAndCandidateIdOrderByCreatedAtDesc(Long companyId, Long candidateId);

    List<RecruitmentCommunication> findByCandidateIdAndIsCandidateFacingTrueOrderByCreatedAtDesc(Long candidateId);

    Page<RecruitmentCommunication> findByCandidateIdAndIsCandidateFacingTrueOrderByCreatedAtDesc(Long candidateId, Pageable pageable);

    Optional<RecruitmentCommunication> findByIdAndCompanyId(Long id, Long companyId);

    Optional<RecruitmentCommunication> findByIdAndCandidateId(Long id, Long candidateId);

    Optional<RecruitmentCommunication> findByIdempotencyKey(String idempotencyKey);

    List<RecruitmentCommunication> findByDeliveryStatusAndNextRetryAtBefore(CommunicationDeliveryStatus status, LocalDateTime threshold);

    long countByRecipientUserIdAndReadAtIsNull(Long recipientUserId);
}

