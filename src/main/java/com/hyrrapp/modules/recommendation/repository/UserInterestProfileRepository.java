package com.hyrrapp.modules.recommendation.repository;

import com.hyrrapp.modules.recommendation.entity.UserInterestProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserInterestProfileRepository extends JpaRepository<UserInterestProfile, Long> {

    Optional<UserInterestProfile> findByUserId(Long userId);

    @Query("SELECT p FROM UserInterestProfile p LEFT JOIN FETCH p.dimensions WHERE p.userId = :userId")
    Optional<UserInterestProfile> findByUserIdWithDimensions(@Param("userId") Long userId);

    boolean existsByUserId(Long userId);

    void deleteByUserId(Long userId);
}
