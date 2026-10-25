package com.hyrrapp.recommendation.repository;

import com.hyrrapp.recommendation.entity.CareerReadinessSnapshot;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CareerReadinessSnapshotRepository extends JpaRepository<CareerReadinessSnapshot, Long> {

    List<CareerReadinessSnapshot> findByCandidateIdOrderByCalculatedAtDesc(Long candidateId);

    Page<CareerReadinessSnapshot> findByCandidateIdOrderByCalculatedAtDesc(Long candidateId, Pageable pageable);

    Optional<CareerReadinessSnapshot> findFirstByCandidateIdAndJobIdOrderByCalculatedAtDesc(Long candidateId, Long jobId);

    Optional<CareerReadinessSnapshot> findFirstByCandidateIdOrderByCalculatedAtDesc(Long candidateId);
}
