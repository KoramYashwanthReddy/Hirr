package com.hyrrapp.modules.fraudring.repository;

import com.hyrrapp.modules.fraudring.entity.FraudRingAnalysisRunEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface FraudRingAnalysisRunRepository extends JpaRepository<FraudRingAnalysisRunEntity, Long> {

    Optional<FraudRingAnalysisRunEntity> findByRunReferenceAndCompanyId(String runReference, Long companyId);

    Page<FraudRingAnalysisRunEntity> findByCompanyIdOrderByStartedAtDesc(Long companyId, Pageable pageable);

    long countByCompanyId(Long companyId);
}

