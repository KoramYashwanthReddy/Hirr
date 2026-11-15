package com.hyrrapp.modules.support.trustsafety.recruitment.repository;

import com.hyrrapp.modules.support.trustsafety.recruitment.entity.RecruitmentInvestigationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RecruitmentInvestigationRepository extends JpaRepository<RecruitmentInvestigationEntity, Long> {

    Optional<RecruitmentInvestigationEntity> findByInvestigationId(Long investigationId);

    Optional<RecruitmentInvestigationEntity> findByInvestigationReference(String investigationReference);

    List<RecruitmentInvestigationEntity> findByTargetJobId(Long targetJobId);

    List<RecruitmentInvestigationEntity> findByTargetCompanyId(Long targetCompanyId);

    Page<RecruitmentInvestigationEntity> findByInvestigationSubType(String investigationSubType, Pageable pageable);

    @Query("SELECT r FROM RecruitmentInvestigationEntity r WHERE " +
           "(:subType IS NULL OR r.investigationSubType = :subType) AND " +
           "(:finalFinding IS NULL OR r.finalFinding = :finalFinding) AND " +
           "(:targetCompanyId IS NULL OR r.targetCompanyId = :targetCompanyId) AND " +
           "(:targetJobId IS NULL OR r.targetJobId = :targetJobId)")
    Page<RecruitmentInvestigationEntity> searchRecruitmentInvestigations(
            @Param("subType") String subType,
            @Param("finalFinding") String finalFinding,
            @Param("targetCompanyId") Long targetCompanyId,
            @Param("targetJobId") Long targetJobId,
            Pageable pageable
    );

    long countByInvestigationSubType(String investigationSubType);
}

