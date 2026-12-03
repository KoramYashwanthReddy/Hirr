package com.hyrrapp.common.policy.enforcement.repository;

import com.hyrrapp.common.policy.enforcement.entity.DiscrepancyAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DiscrepancyAuditRepository extends JpaRepository<DiscrepancyAuditEntity, Long> {
    List<DiscrepancyAuditEntity> findByDiscrepancyIdOrderByCreatedAtDescIdDesc(String discrepancyId);
}
