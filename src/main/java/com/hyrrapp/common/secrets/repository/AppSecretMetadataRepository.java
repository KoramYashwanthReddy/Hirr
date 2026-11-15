package com.hyrrapp.common.secrets.repository;

import com.hyrrapp.common.secrets.entity.AppSecretMetadataEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AppSecretMetadataRepository extends JpaRepository<AppSecretMetadataEntity, Long> {
    Optional<AppSecretMetadataEntity> findBySecretKey(String secretKey);
    List<AppSecretMetadataEntity> findByCategory(String category);
    List<AppSecretMetadataEntity> findByStatus(String status);
}

