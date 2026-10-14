package com.hyrrapp.modules.integration.imports.repository;

import com.hyrrapp.modules.integration.imports.entity.ExternalResourceMapping;
import com.hyrrapp.modules.integration.imports.model.ImportResourceType;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ExternalResourceMappingRepository extends JpaRepository<ExternalResourceMapping, Long> {
    Optional<ExternalResourceMapping> findByInstanceIdAndResourceTypeAndExternalResourceId(Long instanceId, ImportResourceType type, String externalId);
}
