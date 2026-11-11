package com.hyrrapp.modules.screening.repository;

import com.hyrrapp.modules.screening.entity.ScreeningFindingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ScreeningFindingRepository extends JpaRepository<ScreeningFindingEntity, Long> {

    List<ScreeningFindingEntity> findByScreeningCaseId(Long caseId);

    Optional<ScreeningFindingEntity> findByIdAndCompanyId(Long id, Long companyId);

    List<ScreeningFindingEntity> findByCompanyIdAndReasonCode(Long companyId, String reasonCode);
}

