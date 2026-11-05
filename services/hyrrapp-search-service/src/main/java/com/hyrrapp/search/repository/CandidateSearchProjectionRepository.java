package com.hyrrapp.search.repository;

import com.hyrrapp.search.model.CandidateSearchProjection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CandidateSearchProjectionRepository extends JpaRepository<CandidateSearchProjection, Long>, JpaSpecificationExecutor<CandidateSearchProjection> {

    Optional<CandidateSearchProjection> findByUserId(Long userId);

    List<CandidateSearchProjection> findByIdGreaterThanOrderByIdAsc(Long id, Pageable pageable);
}
