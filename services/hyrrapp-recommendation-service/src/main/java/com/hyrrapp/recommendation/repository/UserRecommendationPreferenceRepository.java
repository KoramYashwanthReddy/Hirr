package com.hyrrapp.recommendation.repository;

import com.hyrrapp.recommendation.entity.UserRecommendationPreference;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRecommendationPreferenceRepository extends JpaRepository<UserRecommendationPreference, Long> {

    Optional<UserRecommendationPreference> findByUserId(Long userId);

    void deleteByUserId(Long userId);
}
