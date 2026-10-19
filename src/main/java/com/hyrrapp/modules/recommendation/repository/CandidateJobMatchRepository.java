package com.hyrrapp.modules.recommendation.repository;

import com.hyrrapp.modules.recommendation.entity.CandidateJobMatch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CandidateJobMatchRepository extends JpaRepository<CandidateJobMatch, Long> {

    Optional<CandidateJobMatch> findByCandidateIdAndJobId(Long candidateId, Long jobId);

    Page<CandidateJobMatch> findByCandidateIdOrderByCompatibilityScoreDesc(Long candidateId, Pageable pageable);

    Page<CandidateJobMatch> findByJobIdOrderByCompatibilityScoreDesc(Long jobId, Pageable pageable);

    void deleteByCandidateIdAndJobId(Long candidateId, Long jobId);

    void deleteByCandidateId(Long candidateId);

    void deleteByJobId(Long jobId);
}
