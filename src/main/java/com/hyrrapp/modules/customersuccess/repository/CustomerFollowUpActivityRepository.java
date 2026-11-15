package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.CustomerFollowUpActivityEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerFollowUpActivityRepository extends JpaRepository<CustomerFollowUpActivityEntity, Long> {

    Optional<CustomerFollowUpActivityEntity> findByActivityId(String activityId);

    List<CustomerFollowUpActivityEntity> findByRelationshipIdOrderByDueDateAsc(String relationshipId);

    List<CustomerFollowUpActivityEntity> findByCompanyIdOrderByDueDateAsc(Long companyId);

    List<CustomerFollowUpActivityEntity> findByAssignedOwnerIdOrderByDueDateAsc(Long assignedOwnerId);

    @Query("SELECT a FROM CustomerFollowUpActivityEntity a WHERE a.status = 'OPEN' AND a.dueDate < :now ORDER BY a.dueDate ASC")
    List<CustomerFollowUpActivityEntity> findOverdueActivities(@Param("now") LocalDateTime now);

    long countByStatus(String status);
}

