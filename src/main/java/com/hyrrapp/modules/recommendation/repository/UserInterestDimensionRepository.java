package com.hyrrapp.modules.recommendation.repository;

import com.hyrrapp.modules.recommendation.entity.UserInterestDimension;
import com.hyrrapp.modules.recommendation.enums.InterestDimension;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserInterestDimensionRepository extends JpaRepository<UserInterestDimension, Long> {

    List<UserInterestDimension> findByProfileId(Long profileId);

    List<UserInterestDimension> findByProfileIdAndDimension(Long profileId, InterestDimension dimension);

    Optional<UserInterestDimension> findByProfileIdAndDimensionAndDimensionKey(
            Long profileId, InterestDimension dimension, String dimensionKey);

    void deleteByProfileId(Long profileId);
}
