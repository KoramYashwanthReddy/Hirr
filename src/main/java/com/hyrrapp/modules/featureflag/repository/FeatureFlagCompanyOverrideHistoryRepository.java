package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.entity.FeatureFlagCompanyOverrideHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FeatureFlagCompanyOverrideHistoryRepository extends JpaRepository<FeatureFlagCompanyOverrideHistory, Long> {

    List<FeatureFlagCompanyOverrideHistory> findByOverrideIdOrderByCreatedAtDesc(Long overrideId);

    void deleteAllByOverrideId(Long overrideId);
}
