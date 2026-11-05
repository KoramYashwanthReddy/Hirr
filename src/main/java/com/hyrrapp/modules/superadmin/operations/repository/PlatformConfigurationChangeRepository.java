package com.hyrrapp.modules.superadmin.operations.repository;

import com.hyrrapp.modules.superadmin.operations.entity.PlatformConfigurationChangeEntity;
import com.hyrrapp.modules.superadmin.operations.enums.ConfigurationCategory;
import com.hyrrapp.modules.superadmin.operations.enums.ConfigurationChangeStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlatformConfigurationChangeRepository extends JpaRepository<PlatformConfigurationChangeEntity, Long> {

    Optional<PlatformConfigurationChangeEntity> findByChangeRef(String changeRef);

    List<PlatformConfigurationChangeEntity> findByConfigKeyOrderByVersionDesc(String configKey);

    Optional<PlatformConfigurationChangeEntity> findTopByConfigKeyAndStatusOrderByVersionDesc(String configKey, ConfigurationChangeStatus status);

    Page<PlatformConfigurationChangeEntity> findByStatusOrderByCreatedAtDesc(ConfigurationChangeStatus status, Pageable pageable);

    Page<PlatformConfigurationChangeEntity> findByCategoryOrderByCreatedAtDesc(ConfigurationCategory category, Pageable pageable);

    long countByStatus(ConfigurationChangeStatus status);
}

