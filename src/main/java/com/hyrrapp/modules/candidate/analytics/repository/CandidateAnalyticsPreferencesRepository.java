package com.hyrrapp.modules.candidate.analytics.repository;

import com.hyrrapp.modules.candidate.analytics.entity.CandidateAnalyticsPreferences;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CandidateAnalyticsPreferencesRepository extends JpaRepository<CandidateAnalyticsPreferences, Long> {
    Optional<CandidateAnalyticsPreferences> findByUserId(Long userId);
    boolean existsByUserId(Long userId);
}

