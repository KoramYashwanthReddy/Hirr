package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserProfileRecommendationState;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserProfileRecommendationStateRepository extends JpaRepository<UserProfileRecommendationState, Long> {

    List<UserProfileRecommendationState> findByUserId(Long userId);

    Optional<UserProfileRecommendationState> findByUserIdAndRecommendationCode(Long userId, String recommendationCode);
}
