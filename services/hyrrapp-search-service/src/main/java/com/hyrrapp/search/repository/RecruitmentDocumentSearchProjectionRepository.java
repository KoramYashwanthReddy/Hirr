package com.hyrrapp.search.repository;

import com.hyrrapp.search.model.RecruitmentDocumentSearchProjection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RecruitmentDocumentSearchProjectionRepository extends JpaRepository<RecruitmentDocumentSearchProjection, Long> {

    List<RecruitmentDocumentSearchProjection> findByCompanyId(Long companyId);

    List<RecruitmentDocumentSearchProjection> findByCandidateId(Long candidateId);

    List<RecruitmentDocumentSearchProjection> findByDocumentCategory(String documentCategory);

    List<RecruitmentDocumentSearchProjection> findByIsActiveTrue();

    List<RecruitmentDocumentSearchProjection> findByIdGreaterThanOrderByIdAsc(Long id, Pageable pageable);
}

