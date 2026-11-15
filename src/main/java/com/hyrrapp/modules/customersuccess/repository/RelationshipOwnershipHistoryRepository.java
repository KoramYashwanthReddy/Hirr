package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.RelationshipOwnershipHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RelationshipOwnershipHistoryRepository extends JpaRepository<RelationshipOwnershipHistoryEntity, Long> {

    List<RelationshipOwnershipHistoryEntity> findByRelationshipIdOrderByReassignedAtDesc(String relationshipId);
}

