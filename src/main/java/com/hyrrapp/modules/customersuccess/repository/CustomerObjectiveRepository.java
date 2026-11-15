package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.CustomerObjectiveEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerObjectiveRepository extends JpaRepository<CustomerObjectiveEntity, Long> {

    Optional<CustomerObjectiveEntity> findByObjectiveId(String objectiveId);

    List<CustomerObjectiveEntity> findByRelationshipIdOrderByCreatedAtDesc(String relationshipId);

    List<CustomerObjectiveEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<CustomerObjectiveEntity> findByAssignedOwnerIdOrderByTargetDateAsc(Long assignedOwnerId);

    long countByStatus(String status);
}

