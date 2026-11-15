package com.hyrrapp.modules.support.triage.repository;

import com.hyrrapp.modules.support.triage.entity.TicketDuplicateCandidateEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TicketDuplicateCandidateRepository extends JpaRepository<TicketDuplicateCandidateEntity, Long> {
    List<TicketDuplicateCandidateEntity> findBySourceTicketReferenceOrderBySimilarityScoreDesc(String sourceTicketReference);
    List<TicketDuplicateCandidateEntity> findBySourceTicketIdOrderBySimilarityScoreDesc(Long sourceTicketId);
    Optional<TicketDuplicateCandidateEntity> findBySourceTicketIdAndCandidateTicketId(Long sourceTicketId, Long candidateTicketId);
    Page<TicketDuplicateCandidateEntity> findByStatus(String status, Pageable pageable);
    long countByStatus(String status);
}

