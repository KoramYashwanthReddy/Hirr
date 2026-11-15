package com.hyrrapp.common.closure.repository;

import com.hyrrapp.common.closure.entity.SupportReleaseDecisionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportReleaseDecisionRepository extends JpaRepository<SupportReleaseDecisionEntity, String> {
    Optional<SupportReleaseDecisionEntity> findByReleaseVersion(String releaseVersion);
    List<SupportReleaseDecisionEntity> findByOutcome(String outcome);
    List<SupportReleaseDecisionEntity> findAllByOrderByAuthorizedAtDesc();
}

