package com.hyrrapp.common.release.repository;

import com.hyrrapp.common.release.entity.SupportReleaseDefinitionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportReleaseDefinitionRepository extends JpaRepository<SupportReleaseDefinitionEntity, Long> {

    Optional<SupportReleaseDefinitionEntity> findByReleaseId(String releaseId);

    List<SupportReleaseDefinitionEntity> findByTargetEnvironment(String targetEnvironment);

    List<SupportReleaseDefinitionEntity> findByStatus(String status);

    boolean existsByReleaseId(String releaseId);
}

