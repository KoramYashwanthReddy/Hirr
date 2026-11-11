package com.hyrrapp.modules.fraudring.repository;

import com.hyrrapp.modules.fraudring.entity.FraudRingClusterMemberEntity;
import com.hyrrapp.modules.fraudring.model.EntityType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FraudRingClusterMemberRepository extends JpaRepository<FraudRingClusterMemberEntity, Long> {

    List<FraudRingClusterMemberEntity> findByClusterId(Long clusterId);

    List<FraudRingClusterMemberEntity> findByCompanyIdAndEntityTypeAndEntityId(
            Long companyId, EntityType entityType, String entityId);

    boolean existsByCompanyIdAndEntityTypeAndEntityId(
            Long companyId, EntityType entityType, String entityId);
}

