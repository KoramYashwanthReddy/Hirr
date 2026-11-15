package com.hyrrapp.modules.support.analytics.repository;

import com.hyrrapp.modules.support.analytics.entity.SupportAnalyticsSavedFilterEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportAnalyticsSavedFilterRepository extends JpaRepository<SupportAnalyticsSavedFilterEntity, Long> {
    Optional<SupportAnalyticsSavedFilterEntity> findBySavedFilterId(String savedFilterId);
    List<SupportAnalyticsSavedFilterEntity> findByUserIdOrIsDefaultTrueOrderByCreatedAtDesc(Long userId);
    List<SupportAnalyticsSavedFilterEntity> findByCompanyId(String companyId);
}

