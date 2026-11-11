package com.hyrrapp.modules.resumeintelligence.duplicate.repository;

import com.hyrrapp.modules.resumeintelligence.duplicate.entity.DuplicateDetectionCaseEntity;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateCategory;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DuplicateDetectionCaseRepository extends JpaRepository<DuplicateDetectionCaseEntity, Long> {

    List<DuplicateDetectionCaseEntity> findBySourceCandidateId(Long sourceCandidateId);

    List<DuplicateDetectionCaseEntity> findByTargetCandidateId(Long targetCandidateId);

    Optional<DuplicateDetectionCaseEntity> findBySourceCandidateIdAndTargetCandidateIdAndReviewStatus(
            Long sourceCandidateId, Long targetCandidateId, DuplicateReviewStatus reviewStatus);

    Optional<DuplicateDetectionCaseEntity> findBySourceDocumentIdAndTargetDocumentId(
            Long sourceDocumentId, Long targetDocumentId);

    List<DuplicateDetectionCaseEntity> findByFileChecksum(String fileChecksum);

    Page<DuplicateDetectionCaseEntity> findByReviewStatus(DuplicateReviewStatus reviewStatus, Pageable pageable);

    Page<DuplicateDetectionCaseEntity> findByCategory(DuplicateCategory category, Pageable pageable);

    Page<DuplicateDetectionCaseEntity> findByCompanyId(Long companyId, Pageable pageable);

    Page<DuplicateDetectionCaseEntity> findBySourceCandidateId(Long sourceCandidateId, Pageable pageable);

    Optional<DuplicateDetectionCaseEntity> findByDetectionReference(String detectionReference);

    List<DuplicateDetectionCaseEntity> findBySubjectTypeAndSubjectId(String subjectType, Long subjectId);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndReviewStatus(Long companyId, DuplicateReviewStatus reviewStatus);

    @Query("SELECT c FROM DuplicateDetectionCaseEntity c WHERE " +
            "(:status IS NULL OR c.reviewStatus = :status) AND " +
            "(:category IS NULL OR c.category = :category) AND " +
            "(:search IS NULL OR LOWER(c.matchRationale) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(c.evidenceSummary) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<DuplicateDetectionCaseEntity> searchCases(
            @Param("status") DuplicateReviewStatus status,
            @Param("category") DuplicateCategory category,
            @Param("search") String search,
            Pageable pageable);

    long countByReviewStatus(DuplicateReviewStatus status);

    long countByCategory(DuplicateCategory category);
}

