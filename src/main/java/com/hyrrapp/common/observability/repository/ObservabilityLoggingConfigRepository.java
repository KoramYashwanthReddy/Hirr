package com.hyrrapp.common.observability.repository;

import com.hyrrapp.common.observability.entity.ObservabilityLoggingConfigEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ObservabilityLoggingConfigRepository extends JpaRepository<ObservabilityLoggingConfigEntity, Long> {

    Optional<ObservabilityLoggingConfigEntity> findByLoggerName(String loggerName);
}

