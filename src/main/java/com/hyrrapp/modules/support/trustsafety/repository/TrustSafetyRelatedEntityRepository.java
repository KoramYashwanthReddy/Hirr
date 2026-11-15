package com.hyrrapp.modules.support.trustsafety.repository;

import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyRelatedEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustSafetyRelatedEntityRepository extends JpaRepository<TrustSafetyRelatedEntity, Long> {

    List<TrustSafetyRelatedEntity> findByInvestigationId(Long investigationId);

    List<TrustSafetyRelatedEntity> findByInvestigationReference(String investigationReference);

    List<TrustSafetyRelatedEntity> findByEntityTypeAndEntityId(String entityType, String entityId);

    long countByInvestigationId(Long investigationId);
}

