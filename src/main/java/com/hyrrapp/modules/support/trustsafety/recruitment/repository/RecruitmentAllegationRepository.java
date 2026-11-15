package com.hyrrapp.modules.support.trustsafety.recruitment.repository;

import com.hyrrapp.modules.support.trustsafety.recruitment.entity.RecruitmentAllegationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RecruitmentAllegationRepository extends JpaRepository<RecruitmentAllegationEntity, Long> {

    List<RecruitmentAllegationEntity> findByInvestigationId(Long investigationId);

    List<RecruitmentAllegationEntity> findByInvestigationReference(String investigationReference);

    List<RecruitmentAllegationEntity> findByTargetJobId(Long targetJobId);

    List<RecruitmentAllegationEntity> findByTargetCompanyId(Long targetCompanyId);

    long countByInvestigationId(Long investigationId);

    long countByInvestigationIdAndAllegationStatus(Long investigationId, String status);
}

