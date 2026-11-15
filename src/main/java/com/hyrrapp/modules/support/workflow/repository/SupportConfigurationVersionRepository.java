package com.hyrrapp.modules.support.workflow.repository;

import com.hyrrapp.modules.support.workflow.entity.SupportConfigurationVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportConfigurationVersionRepository extends JpaRepository<SupportConfigurationVersionEntity, Long> {

    Optional<SupportConfigurationVersionEntity> findByVersionId(String versionId);

    List<SupportConfigurationVersionEntity> findByConfigIdOrderByVersionNumberDesc(String configId);

    Optional<SupportConfigurationVersionEntity> findByConfigIdAndVersionNumber(String configId, int versionNumber);

    Optional<SupportConfigurationVersionEntity> findFirstByConfigIdOrderByVersionNumberDesc(String configId);

    List<SupportConfigurationVersionEntity> findByConfigIdAndLifecycleState(String configId, String lifecycleState);
}

