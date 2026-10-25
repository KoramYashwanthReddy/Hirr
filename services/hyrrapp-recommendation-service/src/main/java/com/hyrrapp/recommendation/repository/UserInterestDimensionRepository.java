package com.hyrrapp.recommendation.repository;

import com.hyrrapp.recommendation.entity.UserInterestDimension;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserInterestDimensionRepository extends JpaRepository<UserInterestDimension, Long> {

    List<UserInterestDimension> findByUserIdOrderByAffinityScoreDesc(Long userId);

    Optional<UserInterestDimension> findByUserIdAndDimension(Long userId, String dimension);

    void deleteByUserId(Long userId);
}
