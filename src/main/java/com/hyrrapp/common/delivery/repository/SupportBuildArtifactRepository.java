package com.hyrrapp.common.delivery.repository;

import com.hyrrapp.common.delivery.entity.SupportBuildArtifactEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportBuildArtifactRepository extends JpaRepository<SupportBuildArtifactEntity, Long> {
    Optional<SupportBuildArtifactEntity> findByArtifactId(String artifactId);
    Optional<SupportBuildArtifactEntity> findByVersionTag(String versionTag);
    List<SupportBuildArtifactEntity> findTop50ByOrderByCreatedAtDesc();
    List<SupportBuildArtifactEntity> findByStatusOrderByCreatedAtDesc(String status);
    boolean existsByArtifactId(String artifactId);
    boolean existsByVersionTag(String versionTag);
}

