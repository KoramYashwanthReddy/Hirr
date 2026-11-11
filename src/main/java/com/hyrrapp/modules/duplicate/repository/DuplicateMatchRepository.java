package com.hyrrapp.modules.duplicate.repository;

import com.hyrrapp.modules.duplicate.entity.DuplicateMatchEntity;
import com.hyrrapp.modules.duplicate.model.DuplicateMatchCategory;
import com.hyrrapp.modules.duplicate.model.DuplicateSubjectType;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DuplicateMatchRepository extends JpaRepository<DuplicateMatchEntity, Long> {

    List<DuplicateMatchEntity> findByCaseId(Long caseId);

    List<DuplicateMatchEntity> findBySourceRecordTypeAndSourceRecordId(
            DuplicateSubjectType sourceRecordType, Long sourceRecordId);

    List<DuplicateMatchEntity> findByMatchedRecordTypeAndMatchedRecordId(
            DuplicateSubjectType matchedRecordType, Long matchedRecordId);

    List<DuplicateMatchEntity> findByMatchCategory(DuplicateMatchCategory matchCategory);

    Page<DuplicateMatchEntity> findByCompanyId(Long companyId, Pageable pageable);

    @Query("SELECT m FROM DuplicateMatchEntity m WHERE " +
            "(:companyId IS NULL OR m.companyId = :companyId) AND " +
            "(:status IS NULL OR m.matchStatus = :status) AND " +
            "(:category IS NULL OR m.matchCategory = :category) " +
            "ORDER BY m.createdAt DESC")
    Page<DuplicateMatchEntity> searchMatches(
            @Param("companyId") Long companyId,
            @Param("status") DuplicateReviewStatus status,
            @Param("category") DuplicateMatchCategory category,
            Pageable pageable);

    long countByCompanyIdAndMatchStatus(Long companyId, DuplicateReviewStatus status);

    long countByCompanyIdAndMatchCategory(Long companyId, DuplicateMatchCategory category);
}

