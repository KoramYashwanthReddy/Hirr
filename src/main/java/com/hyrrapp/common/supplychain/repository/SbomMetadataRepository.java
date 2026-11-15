package com.hyrrapp.common.supplychain.repository;

import com.hyrrapp.common.supplychain.entity.SbomMetadataEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SbomMetadataRepository extends JpaRepository<SbomMetadataEntity, Long> {
    Optional<SbomMetadataEntity> findBySbomId(String sbomId);
    Optional<SbomMetadataEntity> findFirstByOrderByGeneratedAtDesc();
    List<SbomMetadataEntity> findTop10ByOrderByGeneratedAtDesc();
}

