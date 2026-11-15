package com.hyrrapp.common.accessibility.repository;

import com.hyrrapp.common.accessibility.entity.AccessibilityRemediationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccessibilityRemediationRepository extends JpaRepository<AccessibilityRemediationEntity, Long> {
    Optional<AccessibilityRemediationEntity> findByRemediationId(String remediationId);
    List<AccessibilityRemediationEntity> findByIssueId(String issueId);
    List<AccessibilityRemediationEntity> findByRemediationStatus(String remediationStatus);
    List<AccessibilityRemediationEntity> findAllByOrderByCreatedAtDesc();
}

