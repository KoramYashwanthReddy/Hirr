package com.hyrrapp.recommendation.repository;

import com.hyrrapp.recommendation.entity.CandidateJobMatch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CandidateJobMatchRepository extends JpaRepository<CandidateJobMatch, Long> {

    Optional<CandidateJobMatch> findByCandidateIdAndJobId(Long candidateId, Long jobId);

    Page<CandidateJobMatch> findByCandidateIdOrderByCompatibilityScoreDesc(Long candidateId, Pageable pageable);

    Page<CandidateJobMatch> findByJobIdOrderByCompatibilityScoreDesc(Long jobId, Pageable pageable);

    List<CandidateJobMatch> findByCandidateId(Long candidateId);

    List<CandidateJobMatch> findByJobId(Long jobId);

    void deleteByJobId(Long jobId);

    void deleteByCandidateId(Long candidateId);
}
