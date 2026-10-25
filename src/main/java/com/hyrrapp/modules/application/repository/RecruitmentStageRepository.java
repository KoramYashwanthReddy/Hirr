package com.hyrrapp.modules.application.repository;

import com.hyrrapp.modules.application.entity.RecruitmentStage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RecruitmentStageRepository extends JpaRepository<RecruitmentStage, Long> {

    List<RecruitmentStage> findByCompanyIdAndIsActiveTrueOrderByDisplayOrderAsc(Long companyId);

    List<RecruitmentStage> findByCompanyIdOrderByDisplayOrderAsc(Long companyId);

    List<RecruitmentStage> findByCompanyIdIsNullAndIsActiveTrueOrderByDisplayOrderAsc();

    List<RecruitmentStage> findByJobIdAndIsActiveTrueOrderByDisplayOrderAsc(Long jobId);

    Optional<RecruitmentStage> findByCompanyIdAndStageCode(Long companyId, String stageCode);

    Optional<RecruitmentStage> findByCompanyIdIsNullAndStageCode(String stageCode);

    @Query("SELECT s FROM RecruitmentStage s WHERE (s.companyId = :companyId OR (s.companyId IS NULL AND NOT EXISTS (SELECT 1 FROM RecruitmentStage cs WHERE cs.companyId = :companyId AND cs.stageCode = s.stageCode))) AND s.isActive = true ORDER BY s.displayOrder ASC")
    List<RecruitmentStage> resolveStagesForCompany(@Param("companyId") Long companyId);

    boolean existsByCompanyIdAndStageCode(Long companyId, String stageCode);
}
