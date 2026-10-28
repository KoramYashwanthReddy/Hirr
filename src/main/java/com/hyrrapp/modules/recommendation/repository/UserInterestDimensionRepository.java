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

    @org.springframework.data.jpa.repository.Modifying(clearAutomatically = true, flushAutomatically = true)
    @org.springframework.data.jpa.repository.Query("DELETE FROM UserInterestDimension d WHERE d.profile.id = :profileId")
    void deleteByProfileId(@org.springframework.data.repository.query.Param("profileId") Long profileId);
}
