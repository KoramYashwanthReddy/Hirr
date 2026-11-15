package com.hyrrapp.modules.support.quality.repository;

import com.hyrrapp.modules.support.quality.entity.QualityCalibrationParticipantEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface QualityCalibrationParticipantRepository extends JpaRepository<QualityCalibrationParticipantEntity, Long> {

    List<QualityCalibrationParticipantEntity> findBySession_SessionId(String sessionId);

    Optional<QualityCalibrationParticipantEntity> findBySession_SessionIdAndReviewerId(String sessionId, Long reviewerId);
}

