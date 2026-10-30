package com.hyrrapp.modules.recruitment.compensation.repository;

import com.hyrrapp.modules.recruitment.compensation.entity.CandidateSavedComparison;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CandidateSavedComparisonRepository extends JpaRepository<CandidateSavedComparison, Long> {

    Page<CandidateSavedComparison> findByCandidateIdOrderByCreatedAtDesc(Long candidateId, Pageable pageable);

    Optional<CandidateSavedComparison> findByIdAndCandidateId(Long id, Long candidateId);

    long countByCandidateId(Long candidateId);
}

