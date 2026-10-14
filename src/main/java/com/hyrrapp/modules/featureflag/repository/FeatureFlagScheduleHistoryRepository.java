package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.entity.FeatureFlagScheduleHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FeatureFlagScheduleHistoryRepository extends JpaRepository<FeatureFlagScheduleHistory, Long> {

    List<FeatureFlagScheduleHistory> findByScheduleIdOrderByAttemptNumberDesc(Long scheduleId);

    void deleteAllByScheduleId(Long scheduleId);
}
