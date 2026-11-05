package com.hyrrapp.modules.recommendation.governance.repository;

import com.hyrrapp.modules.recommendation.governance.entity.RecommendationGovernanceAuditEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RecommendationGovernanceAuditRepository extends JpaRepository<RecommendationGovernanceAuditEntity, Long> {

    Page<RecommendationGovernanceAuditEntity> findByTenantId(Long tenantId, Pageable pageable);
}

