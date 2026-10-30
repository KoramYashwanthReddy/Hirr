package com.hyrrapp.modules.recruitment.calibration.repository;

import com.hyrrapp.modules.recruitment.calibration.entity.CalibrationConsensusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CalibrationConsensusHistoryRepository extends JpaRepository<CalibrationConsensusHistory, Long> {

    List<CalibrationConsensusHistory> findByWorkspaceIdOrderByCreatedAtDesc(Long workspaceId);
}
