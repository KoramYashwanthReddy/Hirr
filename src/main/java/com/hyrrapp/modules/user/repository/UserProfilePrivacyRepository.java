package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserProfilePrivacy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserProfilePrivacyRepository extends JpaRepository<UserProfilePrivacy, Long> {

    Optional<UserProfilePrivacy> findByUserId(Long userId);

    boolean existsByUserId(Long userId);

    void deleteByUserId(Long userId);
}
