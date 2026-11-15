package com.hyrrapp.common.secrets.repository;

import com.hyrrapp.common.secrets.entity.AppSecretVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AppSecretVersionRepository extends JpaRepository<AppSecretVersionEntity, Long> {
    List<AppSecretVersionEntity> findBySecretKeyOrderByVersionNumberDesc(String secretKey);
    Optional<AppSecretVersionEntity> findBySecretKeyAndVersionNumber(String secretKey, Integer versionNumber);
    Optional<AppSecretVersionEntity> findBySecretKeyAndState(String secretKey, String state);
    List<AppSecretVersionEntity> findBySecretKeyAndStateIn(String secretKey, List<String> states);
    List<AppSecretVersionEntity> findByState(String state);
}

