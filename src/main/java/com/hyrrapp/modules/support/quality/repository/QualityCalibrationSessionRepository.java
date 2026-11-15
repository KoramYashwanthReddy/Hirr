package com.hyrrapp.modules.support.quality.repository;

import com.hyrrapp.modules.support.quality.entity.QualityCalibrationSessionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface QualityCalibrationSessionRepository extends JpaRepository<QualityCalibrationSessionEntity, Long> {

    Optional<QualityCalibrationSessionEntity> findBySessionId(String sessionId);

    Page<QualityCalibrationSessionEntity> findAllByOrderByScheduledAtDesc(Pageable pageable);

    long countByStatus(String status);
}

