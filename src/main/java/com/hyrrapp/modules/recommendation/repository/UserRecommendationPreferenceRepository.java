package com.hyrrapp.modules.recommendation.repository;

import com.hyrrapp.modules.recommendation.entity.UserRecommendationPreference;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA repository for user recommendation preferences.
 */
@Repository
public interface UserRecommendationPreferenceRepository extends JpaRepository<UserRecommendationPreference, Long> {

    Optional<UserRecommendationPreference> findByUserId(Long userId);

    boolean existsByUserId(Long userId);

    void deleteByUserId(Long userId);
}
