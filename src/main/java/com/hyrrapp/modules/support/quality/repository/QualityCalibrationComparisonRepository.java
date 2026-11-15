package com.hyrrapp.modules.support.quality.repository;

import com.hyrrapp.modules.support.quality.entity.QualityCalibrationComparisonEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface QualityCalibrationComparisonRepository extends JpaRepository<QualityCalibrationComparisonEntity, Long> {

    List<QualityCalibrationComparisonEntity> findBySession_SessionId(String sessionId);

    void deleteBySession_SessionId(String sessionId);
}

