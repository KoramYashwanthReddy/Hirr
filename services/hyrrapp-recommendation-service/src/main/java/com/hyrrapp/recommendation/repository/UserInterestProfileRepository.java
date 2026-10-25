package com.hyrrapp.recommendation.repository;

import com.hyrrapp.recommendation.entity.UserInterestProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserInterestProfileRepository extends JpaRepository<UserInterestProfile, Long> {

    Optional<UserInterestProfile> findByUserId(Long userId);

    void deleteByUserId(Long userId);
}
